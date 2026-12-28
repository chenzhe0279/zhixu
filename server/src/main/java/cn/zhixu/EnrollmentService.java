package cn.zhixu;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

import static cn.zhixu.RegistrarJdbc.*;

@Service
@Transactional(readOnly = true)
class EnrollmentService {
    private static final String FIELDS = """
            e.id, e.course_id, e.student_id, e.score, e.version, s.student_no, s.name AS student_name,
            cl.name AS class_name, c.name AS course_name, c.code AS course_code, c.credits, c.term
            """;
    private static final String FROM = """
            FROM enrollments e
            JOIN students s ON s.id = e.student_id
            JOIN classes cl ON cl.id = s.class_id
            JOIN courses c ON c.id = e.course_id
            """;
    private final RegistrarJdbc db;
    private final CourseService courses;
    private final AuditService audit;

    EnrollmentService(RegistrarJdbc db, CourseService courses, AuditService audit) {
        this.db = db;
        this.courses = courses;
        this.audit = audit;
    }

    record Enrollment(long id, long courseId, long studentId, BigDecimal score, int version, String studentNo,
                      String studentName, String className, String courseName, String courseCode, BigDecimal credits,
                      String term) {}

    record Registration(
            @NotNull(message = "请选择课程") @Positive(message = "课程无效") Long courseId,
            @NotNull(message = "请选择学生") @Size(min = 1, max = 500, message = "每次请选择 1 至 500 名学生")
            List<@NotNull(message = "学生编号不能为空") @Positive(message = "学生编号无效") Long> studentIds
    ) {}

    record Score(
            @NotNull(message = "请指定选课记录") @Positive(message = "选课记录无效") Long id,
            @JsonProperty(required = true)
            @DecimalMin(value = "0", message = "成绩不能低于 0 分")
            @DecimalMax(value = "100", message = "成绩不能高于 100 分")
            @Digits(integer = 3, fraction = 1, message = "成绩最多保留一位小数") BigDecimal score,
            @NotNull(message = "请选择最新版本") @PositiveOrZero(message = "版本号无效") Integer version
    ) {}

    record Scores(
            @NotNull(message = "请选择课程") @Positive(message = "课程无效") Long courseId,
            @NotNull(message = "请选择成绩") @Size(min = 1, max = 500, message = "每次可修改 1 至 500 条成绩")
            List<@NotNull(message = "成绩列表中存在空行") @Valid Score> items
    ) {}

    Page<Enrollment> list(int page, int size, String q, Long courseId, Long studentId) {
        var filter = new Filter().equal("e.course_id", courseId).equal("e.student_id", studentId)
                .search(q, "s.student_no", "s.name", "cl.name", "c.code", "c.name");
        String order = courseId == null ? "c.term DESC, e.id DESC" : "s.student_no, e.id";
        return db.page(Enrollment.class, FIELDS, FROM, filter, order, page, size);
    }

    @Transactional
    public void register(Registration registration) {
        long courseId = registration.courseId;
        var ids = registration.studentIds.stream().distinct().sorted().toList();
        if (ids.size() != registration.studentIds.size()) throw new BusinessException(400, "选课名单中存在重复学生");

        // This must precede any consistent read so a waiting request sees the latest occupancy in InnoDB.
        var course = courses.lock(courseId);
        if (courses.occupied(courseId) + ids.size() > course.capacity()) {
            throw new BusinessException(409, "课程剩余名额不足，请刷新后重试");
        }
        String query = "SELECT id FROM students WHERE id IN (" + placeholders(ids.size())
                + ") AND status = '在读' ORDER BY id FOR SHARE";
        if (db.sql().queryForList(query, Long.class, ids.toArray()).size() != ids.size()) {
            throw new BusinessException(409, "学生不存在或已不在读，整批选课已取消");
        }
        try {
            db.sql().batchUpdate("INSERT INTO enrollments (course_id, student_id) VALUES (?, ?)",
                    ids.stream().map(id -> new Object[]{courseId, id}).toList());
        } catch (DuplicateKeyException e) {
            throw new BusinessException(409, "名单包含已选课的学生，整批选课已取消");
        }
        audit.record("批量选课", course.name() + "（" + course.code() + "）新增 " + ids.size() + " 名学生");
    }

    private record Revision(long id, int version, BigDecimal score) {}

    @Transactional
    public void updateScores(Scores request) {
        var course = courses.lock(request.courseId);
        // Limit the lock set to the course roster (at most 500 rows). Validate the entire set before any write.
        var versions = db.sql().query("SELECT id, version, score FROM enrollments WHERE course_id = ? ORDER BY id FOR UPDATE",
                        (rs, i) -> new Revision(rs.getLong(1), rs.getInt(2), rs.getBigDecimal(3)), request.courseId)
                .stream().collect(Collectors.toMap(Revision::id, row -> row));
        var seen = new HashSet<Long>();
        var cleared = new HashMap<Long, BigDecimal>();
        for (Score item : request.items) {
            if (!seen.add(item.id)) throw new BusinessException(400, "同一条成绩不能重复提交");
            Revision actual = versions.get(item.id);
            if (actual == null) throw new BusinessException(409, "选课记录不存在或不属于当前课程");
            verifyVersion(item.version, actual.version);
            if (item.score == null && actual.score != null) cleared.put(item.id, actual.score);
        }
        db.sql().batchUpdate("UPDATE enrollments SET score = ?, version = version + 1 WHERE id = ? AND course_id = ?",
                request.items.stream().map(row -> new Object[]{row.score, row.id, request.courseId}).toList());
        if (!cleared.isEmpty()) {
            String actor = SecurityContextHolder.getContext().getAuthentication().getName();
            String source = course.name() + "（" + course.code() + "，" + course.term() + "）";
            // Only read student numbers for changes that actually removed a score.
            String query = "SELECT e.id, s.student_no FROM enrollments e JOIN students s ON s.id=e.student_id "
                    + "WHERE e.id IN (" + placeholders(cleared.size()) + ") ORDER BY e.id FOR SHARE";
            var numbers = db.sql().query(query, (rs, i) -> new StudentNumber(rs.getLong(1), rs.getString(2)),
                    cleared.keySet().toArray());
            for (var row : numbers) {
                audit.event(actor, "清空成绩", source + "，学号 " + row.number
                        + "，原成绩 " + cleared.get(row.id).toPlainString() + " 分");
            }
        }
        audit.record("更新成绩", course.name() + "（" + course.code() + "）更新 " + request.items.size() + " 条成绩");
    }

    private record StudentNumber(long id, String number) {}

    private record Locked(long courseId, long studentId, BigDecimal score, int version) {}

    @Transactional
    public void delete(long id, int version) {
        var row = db.find(Locked.class,
                "SELECT course_id, student_id, score, version FROM enrollments WHERE id = ? FOR UPDATE", id);
        verifyVersion(version, row.version);
        if (row.score != null) throw new BusinessException(409, "该选课记录已有成绩，无法退课");
        db.sql().update("DELETE FROM enrollments WHERE id = ?", id);
        audit.record("退课", "学生 #" + row.studentId + "，课程 #" + row.courseId);
    }
}
