package cn.zhixu;

import jakarta.validation.constraints.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static cn.zhixu.RegistrarJdbc.*;

@Service
@Transactional(readOnly = true)
class ClassService {
    private static final String FIELDS = """
            c.id, c.name, c.major, c.grade, c.advisor, c.version,
            (SELECT COUNT(*) FROM students s WHERE s.class_id = c.id) AS student_count
            """;
    private static final String FROM = "FROM classes c";
    private final RegistrarJdbc db;
    private final AuditService audit;

    ClassService(RegistrarJdbc db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    record SchoolClass(long id, String name, String major, int grade, String advisor, int version, long studentCount) {}

    record Input(
            @NotBlank(message = "请填写班级名称")
            @Pattern(regexp = "[^\\p{Cc}]{1,60}", message = "班级名称最多 60 个字符且不能含控制字符") String name,
            @NotBlank(message = "请填写专业")
            @Pattern(regexp = "[^\\p{Cc}]{1,60}", message = "专业最多 60 个字符且不能含控制字符") String major,
            @NotNull(message = "请选择年级") @Min(value = 1900, message = "年级不能早于 1900 年")
            @Max(value = 2199, message = "年级不能晚于 2199 年") Integer grade,
            @NotBlank(message = "请填写辅导员姓名")
            @Pattern(regexp = "[^\\p{Cc}]{1,40}", message = "辅导员姓名最多 40 个字符且不能含控制字符") String advisor,
            Integer version
    ) {
        Input {
            name = trim(name);
            major = trim(major);
            advisor = trim(advisor);
        }
    }

    Page<SchoolClass> list(int page, int size, String q, Integer grade) {
        var filter = new Filter().equal("c.grade", grade).search(q, "c.name", "c.major", "c.advisor");
        return db.page(SchoolClass.class, FIELDS, FROM, filter, "c.grade DESC, c.id DESC", page, size);
    }

    List<Integer> grades() {
        return db.sql().queryForList("SELECT DISTINCT grade FROM classes ORDER BY grade DESC", Integer.class);
    }

    SchoolClass detail(long id) {
        return db.find(SchoolClass.class, "SELECT " + FIELDS + FROM + " WHERE c.id = ?", id);
    }

    @Transactional
    public Id create(Input input) {
        Id saved;
        try {
            saved = db.insert("INSERT INTO classes (name, major, grade, advisor) VALUES (?, ?, ?, ?)",
                    input.name, input.major, input.grade, input.advisor);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(409, "班级名称已存在");
        }
        audit.record("新增班级", input.name);
        return saved;
    }

    private record Locked(String name, int version) {}

    private Locked lock(long id, Integer version) {
        var current = db.find(Locked.class, "SELECT name, version FROM classes WHERE id = ? FOR UPDATE", id);
        verifyVersion(version, current.version);
        return current;
    }

    @Transactional
    public Id update(long id, Input input) {
        lock(id, input.version);
        try {
            db.sql().update("UPDATE classes SET name = ?, major = ?, grade = ?, advisor = ?, version = version + 1 WHERE id = ?",
                    input.name, input.major, input.grade, input.advisor, id);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(409, "班级名称已存在");
        }
        audit.record("编辑班级", input.name);
        return new Id(id);
    }

    @Transactional
    public void delete(long id, int version) {
        var current = lock(id, version);
        if (db.count("SELECT COUNT(*) FROM students WHERE class_id = ?", id) != 0) {
            throw new BusinessException(409, "该班级仍有学生，无法删除");
        }
        db.sql().update("DELETE FROM classes WHERE id = ?", id);
        audit.record("删除班级", current.name);
    }
}
