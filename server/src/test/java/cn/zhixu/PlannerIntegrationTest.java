package cn.zhixu;

import java.time.LocalDate;
import java.time.ZoneId;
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
class PlannerIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired RegistrarJdbc db;
    private static final String URL = "/api/planner";
    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
    private final String checked = "{\"done\":true}";

    @Test
    void personalDataAndWritesAreScopedToTheAuthenticatedAccount() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        db.sql().update("INSERT INTO accounts(username,display_name,access_role,password_hash) VALUES (?,?,?,?)",
                "planner_user", "测试", "VIEWER", "unused");
        var viewer = user("planner_user").roles("VIEWER");
        var admin = user("admin").roles("ADMIN");
        var body = "{\"title\":\"作业\",\"done\":false,\"priority\":2}";
        mvc.perform(post(URL+"/tasks").with(viewer).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post(URL+"/tasks").with(viewer).with(csrf()).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        long id = db.sql().queryForObject("""
                SELECT t.id FROM planner_tasks t JOIN accounts a ON t.account_id=a.id
                WHERE a.username='planner_user' AND t.title='作业'
                """,Long.class);
        mvc.perform(get(URL).with(admin)).andExpect(jsonPath("$.tasks[?(@.id == " + id + ")]").isEmpty());
        mvc.perform(delete(URL+"/tasks/"+id+"?version=0").with(admin).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get(URL).with(viewer)).andExpect(jsonPath("$.tasks[0].title").value("作业"));
        var path = URL+"/tasks/"+id;
        var update = "{\"title\":\"作业\",\"done\":true,\"priority\":2,\"version\":0}";
        for (int result : new int[]{204,409}) {
            mvc.perform(put(path).with(viewer).with(csrf()).contentType(APPLICATION_JSON).content(update))
                    .andExpect(status().is(result));
        }
    }

    @Test
    void checksAreIdempotentAndHistorySurvivesArchiving() throws Exception {
        var admin = user("admin").roles("ADMIN");
        var start = today.minusDays(2);
        mvc.perform(post(URL+"/habits").with(admin).with(csrf()).contentType(APPLICATION_JSON)
                .content("{\"title\":\"阅读\",\"startDate\":\""+start+"\"}")).andExpect(status().isOk());
        long id = db.sql().queryForObject("SELECT id FROM planner_habits WHERE title='阅读'",Long.class);
        String path = URL+"/habits/"+id;
        for (var date : new LocalDate[]{start,today.minusDays(1),today,today}) {
            mvc.perform(put(path+"/checks/"+date).with(admin).with(csrf()).contentType(APPLICATION_JSON)
                    .content(checked)).andExpect(status().isNoContent());
        }
        for (var date : new LocalDate[]{start.minusDays(1),today.plusDays(1)}) {
            mvc.perform(put(path+"/checks/"+date).with(admin).with(csrf()).contentType(APPLICATION_JSON)
                    .content(checked)).andExpect(status().isBadRequest());
        }
        mvc.perform(get(URL).with(admin)).andExpect(jsonPath("$.habits[?(@.id == " + id + ")].streak").value(3));
        mvc.perform(put(path+"/checks/"+today).with(admin).with(csrf()).contentType(APPLICATION_JSON)
                .content("{\"done\":false}")).andExpect(status().isNoContent());
        mvc.perform(put(path+"/archive").with(admin).with(csrf()).contentType(APPLICATION_JSON)
                .content(checked)).andExpect(status().isNoContent());
        mvc.perform(get(URL+"?year="+start.getYear()).with(admin))
                .andExpect(jsonPath("$.checks[?(@.habitId == " + id + ")].day").value(org.hamcrest.Matchers.hasItem(start.toString())))
                .andExpect(jsonPath("$.habits[?(@.id == " + id + ")].archivedOn").value(today.toString()));
    }
}
