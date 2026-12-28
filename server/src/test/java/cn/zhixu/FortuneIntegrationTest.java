package cn.zhixu;

import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named="ZX_INTEGRATION", matches="true")
class FortuneIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired FortuneController fortune;
    @Autowired StringRedisTemplate redis;
    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));

    @Test
    void publicForecastHasThreeDistinctCardsAndStableDailyScores() throws Exception {
        mvc.perform(get("/api/fortune/aries")).andExpect(status().isOk())
                .andExpect(jsonPath("$.cards.length()").value(3))
                .andExpect(jsonPath("$.actions.length()").value(2))
                .andExpect(jsonPath("$.cautions.length()").value(2));
        for (var sign : FortuneController.Sign.values()) {
            var forecast = fortune.daily(sign,today);
            assertEquals(3,forecast.cards().stream().map(FortuneController.Draw::id).distinct().count());
            for (var card : forecast.cards()) {
                assertEquals(4,card.scores().size());
                assertTrue(card.scores().stream().allMatch(n -> n>=0 && n<=100));
                assertFalse(card.reading().isBlank());
            }
            assertEquals(forecast,fortune.daily(sign,today));
        }
    }

    @Test
    void invalidDatesAndUnknownSignsAreRejected() throws Exception {
        mvc.perform(get("/api/fortune/unknown")).andExpect(status().isBadRequest());
        for (var day : new LocalDate[]{today.plusDays(1),today.minusDays(31)}) {
            mvc.perform(get("/api/fortune/leo").param("day",day.toString())).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/fortune/leo").param("day",today.minusDays(30).toString()))
                .andExpect(status().isOk());
    }

    @Test
    void dailyReadingCanBeRebuiltAfterCacheEviction() {
        var result = fortune.daily(FortuneController.Sign.pisces,today);
        String key = "zhixu:fortune:v1:" + today + ":pisces";
        assertTrue(redis.delete(key));
        assertEquals(result,fortune.daily(FortuneController.Sign.pisces,today));
    }
}
