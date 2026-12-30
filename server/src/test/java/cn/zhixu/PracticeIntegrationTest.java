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
@EnabledIfEnvironmentVariable(named="ZX_INTEGRATION", matches="true")
class PracticeIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired RegistrarJdbc db;
    private static final String URL="/api/practice";
    private static final String ITEM=URL+"/pair";
    private static final String SUBMIT=ITEM+"/submissions";
    private static final String PASS="""
            {"source":"function solve(){}","language":"JavaScript","verdict":"accepted","passed":8,"total":8}
            """;

    @Test
    void progressIsPrivateAndPassingSurvivesLaterFailures() throws Exception {
        db.sql().update("INSERT INTO accounts(username,display_name,access_role,password_hash) VALUES (?,?,?,?)",
                "practice_user","测试","VIEWER","unused");
        var viewer=user("practice_user").roles("VIEWER");
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(put(ITEM).with(viewer).with(csrf()).contentType(APPLICATION_JSON)
                .content("{\"favorite\":true,\"notes\":\"哈希表\"}")).andExpect(status().isNoContent());
        var python = PASS.replace("JavaScript","Python");
        var java = PASS.replace("JavaScript","Java").replace("accepted","wrong").replace("passed\":8","passed\":2");
        for (String body: new String[]{python,java}) {
            mvc.perform(post(SUBMIT).with(viewer).with(csrf()).contentType(APPLICATION_JSON).content(body))
                    .andExpect(status().isNoContent());
        }
        mvc.perform(get(URL).with(viewer)).andExpect(jsonPath("$[0].solved").value(true))
                .andExpect(jsonPath("$[0].notes").value("哈希表")).andExpect(jsonPath("$[0].favorite").value(true));
        mvc.perform(get(SUBMIT).with(viewer)).andExpect(jsonPath("$[0].verdict").value("wrong"))
                .andExpect(jsonPath("$[0].language").value("Java"))
                .andExpect(jsonPath("$[1].language").value("Python"))
                .andExpect(jsonPath("$[1].source").value("function solve(){}"));
        mvc.perform(get(SUBMIT).with(user("admin").roles("ADMIN")))
                .andExpect(jsonPath("$[?(@.source == 'function solve(){}')]").isEmpty());
    }

    @Test
    void rejectInvalidAndInconsistentResults() throws Exception {
        var admin=user("admin").roles("ADMIN");
        mvc.perform(post(SUBMIT).with(admin).contentType(APPLICATION_JSON).content(PASS)).andExpect(status().isForbidden());
        mvc.perform(post(SUBMIT).with(admin).with(csrf()).contentType(APPLICATION_JSON)
                .content(PASS.replace("passed\":8","passed\":9"))).andExpect(status().isBadRequest());
    }
}
