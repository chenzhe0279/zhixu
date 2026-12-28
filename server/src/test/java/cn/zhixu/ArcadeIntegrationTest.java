package cn.zhixu;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "ZX_INTEGRATION", matches = "true")
class ArcadeIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired RegistrarJdbc db;
    private static final String URL = "/api/arcade/best";

    @Test
    void scoreIsPrivateAndCannotDecrease() throws Exception {
        db.sql().update("INSERT INTO accounts(username,display_name,access_role,password_hash) VALUES (?,?,?,?)",
                "arcade_tester", "测试", "VIEWER", "unused");
        var player = user("arcade_tester").roles("VIEWER");
        for (int score : new int[]{130, 20}) {
            mvc.perform(put(URL).with(player).with(csrf()).contentType(APPLICATION_JSON)
                    .content("{\"game\":\"orbit\",\"score\":" + score + "}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.orbit").value(130));
        }
        mvc.perform(get(URL).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.orbit").doesNotExist());
    }

    @Test
    void allGamesStoreIndependentScores() throws Exception {
        var player = user("admin").roles("ADMIN");
        int score = 10;
        for (String game : new String[]{"orbit", "memory", "merge", "snake", "mines", "stack", "breakout", "blocks"}) {
            mvc.perform(put(URL).with(player).with(csrf()).contentType(APPLICATION_JSON)
                    .content("{\"game\":\"" + game + "\",\"score\":" + score + "}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$." + game).value(score++));
        }
        mvc.perform(get(URL).with(player)).andExpect(status().isOk())
                .andExpect(jsonPath("$.orbit").value(10)).andExpect(jsonPath("$.blocks").value(17));
    }

    @Test
    void requireLoginCsrfAndValidScore() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(put(URL).with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        for (String body : new String[]{"{\"game\":\"unknown\",\"score\":12}",
                "{\"game\":\"memory\",\"score\":-1}", "{\"game\":\"merge\",\"score\":1.2}"}) {
            mvc.perform(put(URL).with(user("admin").roles("ADMIN")).with(csrf())
                    .contentType(APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
    }
}
