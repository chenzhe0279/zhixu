package cn.zhixu;

import jakarta.validation.constraints.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static cn.zhixu.RegistrarJdbc.*;

@Service
@Transactional(readOnly = true)
class CourseService {
    private static final String FIELDS = """
            c.id, c.code, c.name, c.term, c.teacher, c.credits, c.capacity, c.version,
            (SELECT COUNT(*) FROM enrollments e WHERE e.course_id = c.id) AS student_count,
            (SELECT COUNT(e.score) FROM enrollments e WHERE e.course_id = c.id) AS graded_count,
            (SELECT ROUND(AVG(e.score), 1) FROM enrollments e WHERE e.course_id = c.id) AS average_score
            """;
    private static final String FROM = "FROM courses c";
    private final RegistrarJdbc db;
    private final AuditService audit;

    CourseService(RegistrarJdbc db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    record Course(long id, String code, String name, String term, String teacher, BigDecimal credits, int capacity,
                  int version, long studentCount, long gradedCount, BigDecimal averageScore) {}

    record Input(
            @NotBlank(message = "请填写课程代码")
            @Pattern(regexp = "[a-zA-Z0-9][a-zA-Z0-9_-]{0,23}", message = "课程代码限 24 位字母、数字、短横线或下划线，以字母或数字开头")
            String code,
            @NotBlank(message = "请填写课程名称")
            @Pattern(regexp = "[^\\p{Cc}]{1,60}", message = "课程名称最多 60 个字符且不能含控制字符") String name,
            @NotBlank(message = "请选择学期")
            @Pattern(regexp = "[0-9]{4}-[0-9]{4}-[12]", message = "学期格式应为 2026-2027-1 或 2026-2027-2") String term,
            @NotBlank(message = "请填写授课教师")
            @Pattern(regexp = "[^\\p{Cc}]{1,40}", message = "教师姓名最多 40 个字符且不能含控制字符") String teacher,
            @NotNull(message = "请填写学分") @DecimalMin(value = "0.1", message = "学分不能低于 0.1")
            @Digits(integer = 2, fraction = 1, message = "学分最多 99.9，保留一位小数") BigDecimal credits,
            @NotNull(message = "请填写选课容量") @Min(value = 1, message = "选课容量不能小于 1")
            @Max(value = 500, message = "选课容量不能超过 500") Integer capacity,
            Integer version
    ) {
        Input {
            name = trim(name);
            code = trim(code);
            term = trim(term);
            teacher = trim(teacher);
        }

        void checkTerm() {
            if (Integer.parseInt(term.substring(0, 4)) + 1 != Integer.parseInt(term.substring(5, 9))) {
                throw new BusinessException(400, "学期的起止年份必须相邻");
            }
        }
    }

    Page<Course> list(int page, int size, String q, String term) {
        var filter = new Filter().equal("c.term", trim(term)).search(q, "c.code", "c.name", "c.teacher", "c.term");
        return db.page(Course.class, FIELDS, FROM, filter, "c.term DESC, c.id DESC", page, size);
    }

    List<String> terms() {
        return db.sql().queryForList("SELECT DISTINCT term FROM courses ORDER BY term DESC", String.class);
    }

    Course detail(long id) {
        return db.find(Course.class, "SELECT " + FIELDS + FROM + " WHERE c.id = ?", id);
    }

    @Transactional
    public Id create(Input input) {
        input.checkTerm();
        Id saved;
        try {
            saved = db.insert("INSERT INTO courses (code, name, term, teacher, credits, capacity) VALUES (?, ?, ?, ?, ?, ?)",
                    input.code, input.name, input.term, input.teacher, input.credits, input.capacity);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(409, "该学期已有同代码的课程");
        }
        audit.record("新增课程", input.name + "（" + input.code + "，" + input.term + "）");
        return saved;
    }

    record Locked(String name, String code, String term, int capacity, int version) {}

    // Registration and course updates must take this lock before counting existing seats.
    Locked lock(long id) {
        return db.find(Locked.class, "SELECT name, code, term, capacity, version FROM courses WHERE id = ? FOR UPDATE", id);
    }

    long occupied(long id) {
        return db.count("SELECT COUNT(*) FROM enrollments WHERE course_id = ?", id);
    }

    @Transactional
    public Id update(long id, Input input) {
        input.checkTerm();
        var current = lock(id);
        verifyVersion(input.version, current.version);
        if (input.capacity < occupied(id)) {
            throw new BusinessException(409, "课程容量不能低于已选课人数");
        }
        try {
            db.sql().update("""
                    UPDATE courses SET code = ?, name = ?, term = ?, teacher = ?, credits = ?, capacity = ?,
                        version = version + 1 WHERE id = ?
                    """, input.code, input.name, input.term, input.teacher, input.credits, input.capacity, id);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(409, "该学期已有同代码的课程");
        }
        audit.record("编辑课程", input.name + "（" + input.code + "，" + input.term + "）");
        return new Id(id);
    }

    @Transactional
    public void delete(long id, int version) {
        var current = lock(id);
        verifyVersion(version, current.version);
        if (occupied(id) != 0) throw new BusinessException(409, "课程已有选课或成绩记录，无法删除");
        db.sql().update("DELETE FROM courses WHERE id = ?", id);
        audit.record("删除课程", current.name + "（" + current.code + "，" + current.term + "）");
    }
}
