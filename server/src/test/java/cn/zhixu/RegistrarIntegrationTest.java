package cn.zhixu;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static cn.zhixu.EnrollmentService.*;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "admin", roles = "ADMIN")
@EnabledIfEnvironmentVariable(named = "ZX_INTEGRATION", matches = "true")
class RegistrarIntegrationTest {
    @Autowired ClassService classes;
    @Autowired StudentService students;
    @Autowired CourseService courses;
    @Autowired EnrollmentService enrollments;
    @Autowired RegistrarJdbc db;
    @Autowired MockMvc mvc;

    private final String prefix = "ZX" + UUID.randomUUID().toString().substring(0, 8);

    private long schoolClass(String suffix) {
        return classes.create(new ClassService.Input(prefix + suffix, "信息管理", 2026, "陈老师", null)).id();
    }

    private StudentService.Input student(long classId, String suffix, String status, Integer version) {
        return new StudentService.Input(prefix + suffix, " 林晓 ", "女", classId, status, " ", null, version);
    }

    private CourseService.Input course(String code, String term, int capacity, Integer version) {
        return new CourseService.Input(prefix + code, "数据库原理", term, "王老师",
                new BigDecimal("2.5"), capacity, version);
    }

    private long course(int capacity) {
        return courses.create(course("A", "2026-2027-1", capacity, null)).id();
    }

    private static void reject(int expected, Executable action) {
        assertEquals(expected, assertThrows(BusinessException.class, action).status());
    }

    private long revision() {
        return db.count("SELECT revision FROM registry_state WHERE id = 1");
    }

    @Test
    void transferringAStudentKeepsTheRecordAndProtectsAgainstStaleEdits() {
        long source = schoolClass("一班");
        long target = schoolClass("二班");
        long id = students.create(student(source, "-01", "在读", null)).id();
        assertEquals("林晓", students.detail(id).name());
        assertNull(students.detail(id).phone());
        assertEquals(1, classes.detail(source).studentCount());

        students.update(id, student(target, "-01", "休学", 0));
        assertEquals(0, classes.detail(source).studentCount());
        assertEquals(1, classes.detail(target).studentCount());
        var result = students.list(1, 10, prefix, target, 2026, "休学");
        assertEquals(1, result.total());
        assertEquals(id, result.items().getFirst().id());
        assertEquals(prefix + "二班", result.items().getFirst().className());
        assertEquals(1, result.items().getFirst().version());

        long before = revision();
        reject(409, () -> students.update(id, student(source, "-01", "在读", 0)));
        reject(409, () -> students.delete(id, 0));
        reject(409, () -> classes.delete(target, 0));
        assertEquals("休学", students.detail(id).status());
        assertEquals(before, revision());
    }

    @Test
    void importIsAuditedOnceAndPaginationEscapesLikeWildcards() {
        long id = schoolClass("导入班");
        long before = revision();
        long logCount = db.count("SELECT COUNT(*) FROM audit_log WHERE actor='admin' AND action='批量导入学生'");
        students.importStudents(new StudentService.Import(List.of(
                student(id, "_01", "在读", null), student(id, "-01", "在读", null))));
        assertEquals(before + 1, revision());
        assertEquals(logCount + 1,
                db.count("SELECT COUNT(*) FROM audit_log WHERE actor='admin' AND action='批量导入学生'"));
        var page = students.list(2, 1, null, id, 2026, null);
        assertEquals(2, page.total());
        assertEquals(1, page.items().size());
        assertEquals(0, students.list(1, 10, "%", id, null, null).total());
        assertEquals(1, students.list(1, 10, "_", id, null, null).total());
        assertTrue(students.list(Integer.MAX_VALUE, 500, null, id, null, null).items().isEmpty());
        reject(400, () -> students.list(0, 20, null, id, null, null));
        reject(400, () -> students.list(1, 501, null, id, null, null));
    }

    @Test
    void importRejectsDuplicateNumbersAndMissingClassesAsAWhole() {
        long id = schoolClass("查重班");
        var existing = student(id, "A1", "在读", null);
        var fresh = student(id, "B2", "在读", null);
        students.create(existing);
        reject(409, () -> students.importStudents(new StudentService.Import(List.of(fresh, existing))));
        reject(409, () -> students.importStudents(new StudentService.Import(
                List.of(fresh, student(id, "b2", "在读", null)))));
        reject(400, () -> students.importStudents(new StudentService.Import(
                List.of(fresh, student(Long.MAX_VALUE, "C3", "在读", null)))));
        assertEquals(1, classes.detail(id).studentCount());
    }

    @Test
    void courseCodeCanBeReusedOnlyInDifferentTerms() {
        course(5);
        courses.create(course("A", "2026-2027-2", 5, null));
        assertEquals(2, courses.list(1, 20, prefix, null).total());
        assertEquals(1, courses.list(1, 20, prefix, "2026-2027-2").total());
        reject(409, () -> course(5));
        reject(400, () -> courses.create(course("B", "2026-2028-1", 5, null)));
    }

    @Test
    void enrollmentValidatesTheEntireRosterBeforeWriting() {
        long classId = schoolClass("选课班");
        long courseId = course(2);
        long active = students.create(student(classId, "01", "在读", null)).id();
        long inactive = students.create(student(classId, "02", "休学", null)).id();
        reject(400, () -> enrollments.register(new Registration(courseId, List.of(active, active))));
        reject(409, () -> enrollments.register(new Registration(courseId, List.of(active, inactive))));
        reject(409, () -> enrollments.register(new Registration(courseId, List.of(active, Long.MAX_VALUE))));
        assertEquals(0, courses.detail(courseId).studentCount());
    }

    @Test
    void capacityAndForeignKeysPreventDestructiveEdits() {
        long classId = schoolClass("容量班");
        long courseId = course(2);
        long first = students.create(student(classId, "01", "在读", null)).id();
        long second = students.create(student(classId, "02", "在读", null)).id();
        enrollments.register(new Registration(courseId, List.of(first, second)));
        reject(409, () -> courses.update(courseId, course("A", "2026-2027-1", 1, 0)));
        reject(409, () -> courses.delete(courseId, 0));
        reject(409, () -> students.delete(first, 0));
        assertEquals(2, courses.detail(courseId).capacity());
        assertEquals(2, courses.detail(courseId).studentCount());
        assertEquals(0, courses.detail(courseId).version());
    }

    @Test
    void scoringKeepsZeroDistinctFromMissingAndRejectsStaleOrForeignRows() {
        long classId = schoolClass("成绩班");
        long courseId = course(2);
        long otherCourse = courses.create(course("B", "2026-2027-1", 8, null)).id();
        long first = students.create(student(classId, "01", "在读", null)).id();
        long second = students.create(student(classId, "02", "在读", null)).id();
        enrollments.register(new Registration(courseId, List.of(first, second)));
        var roster = enrollments.list(1, 10, null, courseId, null).items();
        long firstId = roster.getFirst().id();
        long secondId = roster.getLast().id();
        assertNull(courses.detail(courseId).averageScore());

        enrollments.updateScores(new Scores(courseId, List.of(new Score(firstId, BigDecimal.ZERO, 0),
                new Score(secondId, new BigDecimal("100.0"), 0))));
        assertEquals(2, courses.detail(courseId).gradedCount());
        assertEquals(0, new BigDecimal("50").compareTo(courses.detail(courseId).averageScore()));
        var edited = new Score(firstId, new BigDecimal("83.5"), 1);
        reject(409, () -> enrollments.updateScores(new Scores(otherCourse, List.of(edited))));
        reject(400, () -> enrollments.updateScores(new Scores(courseId, List.of(edited, edited))));
        reject(409, () -> enrollments.updateScores(new Scores(courseId,
                List.of(edited, new Score(secondId, null, 0)))));
        reject(409, () -> enrollments.delete(firstId, 1));
        var unchanged = enrollments.list(1, 10, null, courseId, first).items().getFirst();
        assertEquals(0, unchanged.score().signum());
        assertEquals(1, unchanged.version());
    }

    @Test
    void invalidScoresAndOmittedFieldNeverClearARecordedGrade() throws Exception {
        long classId = schoolClass("校验班");
        long courseId = course(1);
        long id = students.create(student(classId, "01", "在读", null)).id();
        enrollments.register(new Registration(courseId, List.of(id)));
        long enrollmentId = enrollments.list(1, 10, null, courseId, id).items().getFirst().id();
        enrollments.updateScores(new Scores(courseId, List.of(new Score(enrollmentId, new BigDecimal("82.5"), 0))));
        String payload = """
                {"courseId":%d,"items":[{"id":%d,"version":1%s}]}
                """;
        for (String field : List.of("", ",\"score\":-0.1", ",\"score\":100.1", ",\"score\":73.55")) {
            mvc.perform(put("/api/enrollments/scores").with(csrf()).contentType(APPLICATION_JSON)
                    .content(payload.formatted(courseId, enrollmentId, field)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isNotEmpty());
        }
        assertEquals(0, new BigDecimal("82.5").compareTo(courses.detail(courseId).averageScore()));
        mvc.perform(put("/api/enrollments/scores").with(csrf()).contentType(APPLICATION_JSON)
                .content(payload.formatted(courseId, enrollmentId, ",\"score\":null")))
                .andExpect(status().isNoContent());
        assertEquals(0, courses.detail(courseId).gradedCount());
        mvc.perform(delete("/api/enrollments/{id}", enrollmentId).param("version", "2").with(csrf()))
                .andExpect(status().isNoContent());
        assertEquals(0, courses.detail(courseId).studentCount());
    }

    @Test
    void onlyAdminsCanReadContactDetailsInBothStudentEndpoints() throws Exception {
        long classId = schoolClass("隐私班");
        long id = students.create(new StudentService.Input(prefix + "01", "林安", "女", classId, "在读",
                "10086", "test@example.invalid", null)).id();
        for (String role : List.of("ADMIN", "STAFF", "VIEWER")) {
            for (boolean list : List.of(true, false)) {
                String path = list ? "/api/students?classId=" + classId : "/api/students/" + id;
                String json = list ? "$.items[0]" : "$";
                var result = mvc.perform(get(path).with(user("reader").roles(role)))
                        .andExpect(status().isOk()).andExpect(jsonPath(json + ".name").value("林安"));
                if ("ADMIN".equals(role)) {
                    result.andExpect(jsonPath(json + ".phone").value("10086"))
                            .andExpect(jsonPath(json + ".email").value("test@example.invalid"));
                } else {
                    result.andExpect(jsonPath(json + ".phone").value(nullValue()))
                            .andExpect(jsonPath(json + ".email").value(nullValue()));
                }
            }
        }
    }

    @Test
    void clearingGradesAuditsOnlyNonNullValuesAndAdvancesTheCacheRevisionOnce() {
        long classId = schoolClass("审计班");
        long courseId = course(3);
        long a = students.create(student(classId, "01", "在读", null)).id();
        long b = students.create(student(classId, "02", "在读", null)).id();
        long c = students.create(student(classId, "03", "在读", null)).id();
        enrollments.register(new Registration(courseId, List.of(a, b, c)));
        var roster = enrollments.list(1, 3, null, courseId, null).items();
        enrollments.updateScores(new Scores(courseId, List.of(
                new Score(roster.get(0).id(), BigDecimal.ZERO, 0),
                new Score(roster.get(1).id(), new BigDecimal("63.5"), 0))));
        long before = revision();
        enrollments.updateScores(new Scores(courseId, List.of(
                new Score(roster.get(0).id(), null, 1), new Score(roster.get(1).id(), null, 1),
                new Score(roster.get(2).id(), null, 0))));
        assertEquals(before + 1, revision());
        var details = db.sql().queryForList(
                "SELECT detail FROM audit_log WHERE actor='admin' AND action='清空成绩' AND detail LIKE ?",
                String.class, "%" + prefix + "A%");
        assertEquals(2, details.size());
        assertTrue(details.stream().allMatch(row -> row.contains("数据库原理") && row.contains("2026-2027-1")));
        assertTrue(details.stream().anyMatch(row -> row.contains(prefix + "01") && row.contains("原成绩 0.0")));
        assertTrue(details.stream().anyMatch(row -> row.contains(prefix + "02") && row.contains("原成绩 63.5")));
    }

    @Test
    void nestedImportValidationAndIntegerCoercionProtectTheBatch() throws Exception {
        long id = schoolClass("请求班");
        String payload = """
                {"items":[
                    {"studentNo":"%s01","name":"张清","classId":%d,"gender":"女","status":"在读"},
                    {"studentNo":"%s02","name":"周华","classId":%s,"gender":"男","status":"%s"}
                ]}
                """;
        for (String body : List.of(payload.formatted(prefix, id, prefix, id, "未注册"),
                payload.formatted(prefix, id, prefix, id + ".1", "在读"))) {
            mvc.perform(post("/api/students/import").with(csrf()).contentType(APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isNotEmpty());
        }
        assertEquals(0, classes.detail(id).studentCount());
    }
}
