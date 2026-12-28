package cn.zhixu;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;

import cn.zhixu.QuoteGenerator.Quote;

@RestController
@RequestMapping("/api/quotes")
class DailyQuoteController {
    private final JdbcTemplate db;
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    DailyQuoteController(JdbcTemplate db, StringRedisTemplate redis, ObjectMapper json) {
        this.db = db;
        this.redis = redis;
        this.json = json;
    }

    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Shanghai")
    void publishToday() {
        getOrCreate(LocalDate.now(ZONE));
    }

    @GetMapping("/daily")
    Quote daily(@RequestParam(required=false) LocalDate day) {
        LocalDate today = LocalDate.now(ZONE);
        if (day != null && (day.isAfter(today) || day.isBefore(today.minusDays(30))))
            throw new BusinessException(400, "仅可查看今天和过去 30 天的语录");
        return getOrCreate(day == null ? today : day);
    }

    private Quote getOrCreate(LocalDate day) {
        String key = "zhixu:quotes:v1:" + day;
        try {
            String value = redis.opsForValue().get(key);
            if (value != null) {
                var quote = json.readValue(value, Quote.class);
                if (quote != null && day.equals(quote.day()) && quote.firstLine()!=null &&
                        quote.secondLine()!=null && quote.theme()!=null) return quote;
            }
        } catch (DataAccessException | JsonProcessingException ignored) {
            // Redis is optional for reads. MySQL retains the first published version.
        }
        var candidate = QuoteGenerator.forDay(day);
        db.update("""
                INSERT INTO daily_quotes(quote_day,theme,first_line,second_line) VALUES (?,?,?,?)
                ON DUPLICATE KEY UPDATE quote_day=quote_day
                """, day,candidate.theme(),candidate.firstLine(),candidate.secondLine());
        var quote = db.queryForObject("""
                SELECT quote_day AS day,theme,first_line,second_line FROM daily_quotes WHERE quote_day=?
                """, DataClassRowMapper.newInstance(Quote.class),day);
        try {
            redis.opsForValue().set(key,json.writeValueAsString(quote), Duration.ofHours(24));
        } catch (DataAccessException | JsonProcessingException ignored) {
            // A cache write failure must not prevent publication.
        }
        return quote;
    }
}
