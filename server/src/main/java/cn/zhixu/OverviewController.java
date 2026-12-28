package cn.zhixu;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.*;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
class OverviewController {
    private static final Logger log = LoggerFactory.getLogger(OverviewController.class);
    private final StringRedisTemplate redis;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final AtomicLong retryAt = new AtomicLong();

    OverviewController(StringRedisTemplate redis, JdbcTemplate jdbc, ObjectMapper json) {
        this.redis=redis;
        this.jdbc=jdbc;
        this.json=json;
    }

    record Segment(String label, long count) {}
    record Series(String term, long[] counts) {}
    record Summary(long students,long active,long classes,long majors,long courses,long graded,
                   long passed,long pending,List<Segment> byMajor,List<Segment> byGrade,List<Series> terms) {}

    @GetMapping("/api/overview")
    @Transactional(readOnly=true)
    Summary read() {
        // This read establishes the MySQL snapshot. A slow old reader can only fill the old revision.
        String key=jdbc.queryForObject(
                "SELECT CONCAT('zhixu:v1:',instance_key,':overview:',revision) FROM registry_state WHERE id=1",String.class);
        if (System.currentTimeMillis()<retryAt.get()) return aggregate();
        try {
            var cached=redis.opsForValue().get(key);
            if (cached!=null) return json.readValue(cached,Summary.class);
        } catch (DataAccessException | JsonProcessingException ex) {
            unavailable(ex);
            return aggregate();
        }
        var summary=aggregate();
        try {
            redis.opsForValue().set(key,json.writeValueAsString(summary),Duration.ofMinutes(5));
        } catch (DataAccessException | JsonProcessingException ex) { unavailable(ex); }
        return summary;
    }

    private void unavailable(Exception ex) {
        retryAt.set(System.currentTimeMillis()+15000);
        log.warn("Redis cache unavailable, using MySQL for 15s ({})",ex.getClass().getSimpleName());
    }

    private Summary aggregate() {
        var byMajor=jdbc.query("""
            SELECT c.major,COUNT(*) n FROM classes c JOIN students s ON s.class_id=c.id
            GROUP BY c.major ORDER BY n DESC,c.major
            """,(r,i)->new Segment(r.getString(1),r.getLong(2)));
        var byGrade=jdbc.query("""
            SELECT c.grade,COUNT(*) FROM classes c JOIN students s ON s.class_id=c.id
            GROUP BY c.grade ORDER BY c.grade DESC
            """,(r,i)->new Segment(r.getString(1)+" 级",r.getLong(2)));
        var counts=new LinkedHashMap<String,long[]>();
        jdbc.queryForList("SELECT DISTINCT term FROM courses ORDER BY term DESC LIMIT 12",String.class)
                .forEach(term->counts.put(term,new long[9]));
        if (!counts.isEmpty()) {
            jdbc.query("""
                SELECT c.term,LEAST(8,GREATEST(0,FLOOR((e.score-55)/5))) AS band,COUNT(*)
                FROM enrollments e JOIN courses c ON c.id=e.course_id
                WHERE e.score IS NOT NULL AND c.term>=? GROUP BY c.term,band
                """,r->{ counts.get(r.getString(1))[r.getInt(2)]=r.getLong(3); },counts.lastEntry().getKey());
        }
        var terms=counts.entrySet().stream().map(e->new Series(e.getKey(),e.getValue())).toList();
        return jdbc.queryForObject("""
            SELECT (SELECT COUNT(*) FROM students),(SELECT COUNT(*) FROM students WHERE status='在读'),
            (SELECT COUNT(*) FROM classes),(SELECT COUNT(DISTINCT major) FROM classes),
            (SELECT COUNT(*) FROM courses),COUNT(score),COUNT(IF(score>=60,1,NULL)),COUNT(*)-COUNT(score)
            FROM enrollments
            """,(r,i)->new Summary(r.getLong(1),r.getLong(2),r.getLong(3),r.getLong(4),
                r.getLong(5),r.getLong(6),r.getLong(7),r.getLong(8),byMajor,byGrade,terms));
    }
}
