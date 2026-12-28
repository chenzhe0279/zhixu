package cn.zhixu;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import static cn.zhixu.RegistrarJdbc.*;

@Service
@Transactional(readOnly = true)
class StudentService {
    private static final String FIELDS = """
            s.id, s.student_no, s.name, s.gender, s.class_id, s.status, s.phone, s.email, s.version,
            c.name AS class_name, c.major, c.grade
            """;
    private static final String FROM = "FROM students s JOIN classes c ON c.id = s.class_id";
    private static final String INSERT = """
            INSERT INTO students (student_no, name, gender, class_id, status, phone, email)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;
    private final RegistrarJdbc db;
    private final AuditService audit;

    StudentService(RegistrarJdbc db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    record Student(long id, String studentNo, String name, String gender, long classId, String status,
                   String phone, String email, int version, String className, String major, int grade) {}

    record Input(
            @NotBlank(message = "请填写学号")
            @Pattern(regexp = "[a-zA-Z0-9][a-zA-Z0-9_-]{1,23}", message = "学号须为 2 至 24 位字母、数字、短横线或下划线，以字母或数字开头")
            String studentNo,
            @NotBlank(message = "请填写姓名") @Size(max = 40, message = "姓名最多 40 个字符")
            @Pattern(regexp = "[^\\p{Cc}]*", message = "姓名不能含控制字符") String name,
            @NotBlank(message = "请选择性别") @Pattern(regexp = "男|女", message = "性别须为男或女") String gender,
            @NotNull(message = "请选择班级") @Positive(message = "班级无效") Long classId,
            @NotBlank(message = "请选择学籍状态")
            @Pattern(regexp = "在读|休学|毕业|退学", message = "学籍状态无效") String status,
            @Pattern(regexp = "(?=(?:[^0-9]*[0-9]){5})[0-9+ ()-]{5,20}", message = "电话至少含 5 位数字，最多 20 个字符")
            String phone,
            @Email(message = "电子邮箱格式无效") @Size(max = 100, message = "邮箱最多 100 个字符") String email,
            Integer version
    ) {
        Input {
            studentNo = trim(studentNo);
            name = trim(name);
            phone = trim(phone);
            email = trim(email);
        }

        Object[] parameters() {
            return new Object[]{studentNo, name, gender, classId, status, phone, email};
        }
    }

    record Import(@NotNull(message = "请选择导入数据") @Size(min = 1, max = 500, message = "每次可导入 1 至 500 名学生")
                  List<@NotNull(message = "导入数据存在空行") @Valid Input> items) {}

    Page<Student> list(int page, int size, String q, Long classId, Integer grade, String status) {
        var filter = new Filter()
                .equal("s.class_id", classId).equal("c.grade", grade).equal("s.status", trim(status))
                .search(q, "s.student_no", "s.name", "c.name", "c.major");
        return db.page(Student.class, FIELDS, FROM, filter, "s.id DESC", page, size);
    }

    Student detail(long id) {
        return db.find(Student.class, "SELECT " + FIELDS + FROM + " WHERE s.id = ?", id);
    }

    // Lock referenced classes before inserting or transferring students to serialize against class deletion.
    private void requireClasses(List<Long> ids) {
        var found = db.sql().queryForList("SELECT id FROM classes WHERE id IN (" + placeholders(ids.size())
                + ") ORDER BY id FOR SHARE", Long.class, ids.toArray());
        if (found.size() != ids.size()) throw new BusinessException(400, "所选班级不存在，请刷新后重试");
    }

    @Transactional
    public Id create(Input input) {
        requireClasses(List.of(input.classId));
        Id saved;
        try {
            saved = db.insert(INSERT, input.parameters());
        } catch (DuplicateKeyException e) {
            throw new BusinessException(409, "学号已存在，请核对后重试");
        }
        audit.record("新增学生", input.name + "（" + input.studentNo + "）");
        return saved;
    }

    @Transactional
    public void importStudents(Import batch) {
        var numbers = new HashSet<String>();
        for (Input row : batch.items) {
            if (!numbers.add(row.studentNo.toUpperCase(Locale.ROOT))) {
                throw new BusinessException(409, "导入数据里有重复学号 " + row.studentNo);
            }
        }
        requireClasses(batch.items.stream().map(Input::classId).distinct().sorted().toList());
        String query = "SELECT student_no FROM students WHERE student_no IN (" + placeholders(numbers.size()) + ") LIMIT 3";
        var conflicts = db.sql().queryForList(query, String.class, batch.items.stream().map(Input::studentNo).toArray());
        if (!conflicts.isEmpty()) {
            throw new BusinessException(409, "学号已存在，未导入任何数据。请检查 " + String.join("、", conflicts));
        }
        try {
            db.sql().batchUpdate(INSERT, batch.items.stream().map(Input::parameters).toList());
        } catch (DuplicateKeyException e) {
            throw new BusinessException(409, "学号冲突，未导入任何数据，请核对后重试");
        }
        audit.record("批量导入学生", "导入 " + batch.items.size() + " 名学生");
    }

    private record Locked(String name, String studentNo, String status, int version) {}

    private Locked lock(long id, Integer version) {
        var current = db.find(Locked.class, "SELECT name, student_no, status, version FROM students WHERE id = ? FOR UPDATE", id);
        verifyVersion(version, current.version);
        return current;
    }

    @Transactional
    public Id update(long id, Input input) {
        requireClasses(List.of(input.classId));
        var current = lock(id, input.version);
        try {
            db.sql().update("""
                    UPDATE students SET student_no = ?, name = ?, gender = ?, class_id = ?, status = ?,
                        phone = ?, email = ?, version = version + 1 WHERE id = ?
                    """, input.studentNo, input.name, input.gender, input.classId, input.status, input.phone, input.email, id);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(409, "学号已存在，请核对后重试");
        }
        String change = current.status.equals(input.status) ? "" : "，" + current.status + " → " + input.status;
        audit.record("编辑学生", input.name + "（" + input.studentNo + "）" + change);
        return new Id(id);
    }

    @Transactional
    public void delete(long id, int version) {
        var current = lock(id, version);
        if (db.count("SELECT COUNT(*) FROM enrollments WHERE student_id = ?", id) != 0) {
            throw new BusinessException(409, "该学生有选课或成绩记录，无法删除");
        }
        db.sql().update("DELETE FROM students WHERE id = ?", id);
        audit.record("删除学生", current.name + "（" + current.studentNo + "）");
    }
}
