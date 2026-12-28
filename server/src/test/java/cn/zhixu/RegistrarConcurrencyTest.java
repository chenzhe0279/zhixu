package cn.zhixu;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static cn.zhixu.EnrollmentService.*;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "admin", roles = "ADMIN")
@EnabledIfEnvironmentVariable(named = "ZX_INTEGRATION", matches = "true")
// Other connections must see committed fixtures. Use independent transactions and clean up only our own rows.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class RegistrarConcurrencyTest {
    @Autowired RegistrarJdbc db;
    @Autowired EnrollmentService enrollments;
    @Autowired TransactionTemplate tx;

    private final String tag = "ZX" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    private long classId;
    private long first;
    private long second;
    private long courseId;

    private void prepare(int capacity) {
        tx.executeWithoutResult(status -> {
            classId = db.insert("INSERT INTO classes(name,major,grade,advisor) VALUES(?,'软件工程',2026,'李老师')",
                    tag).id();
            String student = "INSERT INTO students(student_no,name,gender,class_id,status) VALUES(?,?,'男',?,'在读')";
            first = db.insert(student, tag + "01", "测试甲", classId).id();
            second = db.insert(student, tag + "02", "测试乙", classId).id();
            courseId = db.insert("""
                    INSERT INTO courses(code,name,term,teacher,credits,capacity)
                    VALUES(?,?,'2026-2027-1','李老师',3,?)
                    """, tag, "测试课程" + tag, capacity).id();
        });
    }

    @AfterEach
    void cleanup() {
        tx.executeWithoutResult(status -> {
            db.sql().update("DELETE FROM enrollments WHERE course_id=?", courseId);
            db.sql().update("DELETE FROM courses WHERE id=? AND code=?", courseId, tag);
            db.sql().update("DELETE FROM students WHERE id IN (?,?) AND class_id=?", first, second, classId);
            db.sql().update("DELETE FROM classes WHERE id=? AND name=?", classId, tag);
            db.sql().update("DELETE FROM audit_log WHERE actor='admin' AND LOCATE(?,detail)>0", tag);
        });
    }

    private long actions(String action) {
        return db.count("SELECT COUNT(*) FROM audit_log WHERE actor='admin' AND action=? AND LOCATE(?,detail)>0",
                action, tag);
    }

    private long revision() {
        return db.count("SELECT revision FROM registry_state WHERE id=1");
    }

    private void register(long student) {
        enrollments.register(new Registration(courseId, List.of(student)));
    }

    private void score(long id, int version, BigDecimal value) {
        enrollments.updateScores(new Scores(courseId, List.of(new Score(id, value, version))));
    }

    private List<Enrollment> roster() {
        return enrollments.list(1, 10, null, courseId, null).items();
    }

    private Callable<Integer> contender(Runnable operation, CountDownLatch ready) {
        var admin = SecurityContextHolder.getContext().getAuthentication();
        return () -> {
            SecurityContextHolder.getContext().setAuthentication(admin);
            try {
                tx.executeWithoutResult(status -> {
                    // At this point each contender owns a distinct JDBC connection.
                    ready.countDown();
                    try {
                        assertTrue(ready.await(10, SECONDS), "第二个事务未能就绪");
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(e);
                    }
                    operation.run();
                });
                return 204;
            } catch (BusinessException e) {
                return e.status();
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
    }

    private void compete(Runnable left, Runnable right) throws Exception {
        var ready = new CountDownLatch(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(contender(left, ready));
            var b = pool.submit(contender(right, ready));
            var results = List.of(a.get(20, SECONDS), b.get(20, SECONDS));
            assertEquals(List.of(204, 409), results.stream().sorted().toList());
        }
    }

    @Test
    void lastSeatIsAwardedOnceAcrossTransactions() throws Exception {
        prepare(1);
        compete(() -> register(first), () -> register(second));
        assertEquals(1, roster().size());
        assertEquals(1, actions("批量选课"));
    }

    @Test
    void onlyOneConcurrentGradeForTheSameVersionCanCommit() throws Exception {
        prepare(1);
        register(first);
        long id = roster().getFirst().id();
        compete(() -> score(id, 0, new BigDecimal("81.5")), () -> score(id, 0, new BigDecimal("93.0")));
        var saved = roster().getFirst();
        assertEquals(1, saved.version());
        assertTrue(List.of("81.5", "93.0").contains(saved.score().toPlainString()));
        assertEquals(1, actions("更新成绩"));
    }

    @Test
    void duplicateInSecondPositionRollsBackTheWholeBatch() {
        prepare(3);
        register(second);
        long before = revision();
        var error = assertThrows(BusinessException.class, () ->
                enrollments.register(new Registration(courseId, List.of(first, second))));
        assertEquals(409, error.status());
        assertEquals(List.of(second), roster().stream().map(Enrollment::studentId).toList());
        assertEquals(1, actions("批量选课"));
        assertEquals(before, revision());
    }

    @Test
    void rollbackRestoresTheGradeAuditAndCacheRevisionTogether() {
        prepare(1);
        register(first);
        long id = roster().getFirst().id();
        score(id, 0, new BigDecimal("76.5"));
        long before = revision();
        tx.executeWithoutResult(status -> {
            score(id, 1, null);
            assertNull(roster().getFirst().score());
            assertEquals(1, actions("清空成绩"));
            assertEquals(before + 1, revision());
            status.setRollbackOnly();
        });
        var restored = roster().getFirst();
        assertEquals(1, restored.version());
        assertEquals(0, new BigDecimal("76.5").compareTo(restored.score()));
        assertEquals(0, actions("清空成绩"));
        assertEquals(1, actions("更新成绩"));
        assertEquals(before, revision());
    }
}
