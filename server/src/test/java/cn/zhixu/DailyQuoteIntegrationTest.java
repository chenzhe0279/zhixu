package cn.zhixu;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named="ZX_INTEGRATION", matches="true")
class DailyQuoteIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired StringRedisTemplate redis;
    @Autowired DailyQuoteController quotes;
    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
    private static final String URL = "/api/quotes/daily";

    @Test
    void oneCycleHasFourThemesAndNoDuplicateText() {
        var text = new HashSet<String>();
        var themes = new HashSet<String>();
        for(int i=0;i<400;i++) {
            var quote = QuoteGenerator.forDay(today.plusDays(i));
            themes.add(quote.theme());
            assertTrue(text.add(quote.firstLine()+quote.secondLine()));
        }
        assertEquals(Set.of("dawn","desk","trail","sprout"), themes);
    }

    @Test
    void publicDailyQuoteSurvivesRedisEvictionAndRepeatedPublication() throws Exception {
        quotes.publishToday();
        var saved = quotes.daily(today);
        mvc.perform(get(URL)).andExpect(status().isOk())
                .andExpect(jsonPath("$.day").value(today.toString()))
                .andExpect(jsonPath("$.firstLine").value(saved.firstLine()))
                .andExpect(jsonPath("$.secondLine").value(saved.secondLine()));
        assertTrue(redis.delete("zhixu:quotes:v1:"+today));
        assertEquals(saved,quotes.daily(today));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM daily_quotes WHERE quote_day=?",Integer.class,today));
    }

    @Test
    void historyIsLimitedToThirtyDays() throws Exception {
        mvc.perform(get(URL).param("day",today.minusDays(30).toString())).andExpect(status().isOk());
        for(var date : new LocalDate[]{today.plusDays(1), today.minusDays(31)}) {
            mvc.perform(get(URL).param("day",date.toString())).andExpect(status().isBadRequest());
        }
        mvc.perform(get(URL).param("day","invalid")).andExpect(status().isBadRequest());
    }
}
