package cn.zhixu;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named="ZX_INTEGRATION", matches="true")
class LifeRpgIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired RegistrarJdbc db;
    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
    private static final String URL = "/api/rpg";
    private static final String HERO = URL+"/characters";
    private final String profile = """
            {"name":"试炼者","vision":"学习新知识"}
            """;

    private MockHttpServletRequestBuilder request(MockHttpServletRequestBuilder req, String body) {
        return req.with(user("admin").roles("ADMIN")).with(csrf()).contentType(APPLICATION_JSON).content(body);
    }

    private long create(String path, String body) throws Exception {
        var response = mvc.perform(request(post(path),body)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.parse(response).read("$.id",Long.class);
    }

    @Test
    void plannerAndRpgShareProgressWithoutDuplicateExperience() throws Exception {
        long hero = create(HERO,profile);
        String board = HERO+"/"+hero;
        long boss = create(board+"/bosses","{\"title\":\"考级\"}");
        long stage = create(URL+"/bosses/"+boss+"/stages","{\"title\":\"基础\"}");
        long task = create(URL+"/tasks","""
                {"title":"练习","stageId":%d,"category":"学习","important":true,"urgent":false}
                """.formatted(stage));
        long habit = create(board+"/habits","{\"title\":\"散步\",\"category\":\"健康\"}");
        var check = "/api/planner/habits/"+habit+"/checks/"+today;
        for (int i=0;i<2;i++) {
            mvc.perform(request(put(check),"{\"done\":true}")).andExpect(status().isNoContent());
        }
        String update = """
                {"title":"练习","priority":3,"done":true,"version":0}
                """;
        mvc.perform(request(put("/api/planner/tasks/"+task),update)).andExpect(status().isNoContent());
        mvc.perform(get(board).with(user("admin").roles("ADMIN"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.xp").value(25)).andExpect(jsonPath("$.attributes.智识").value(2))
                .andExpect(jsonPath("$.attributes.体魄").value(1)).andExpect(jsonPath("$.tasks[0].done").value(true))
                .andExpect(jsonPath("$.habits[0].checked").value(true));
        mvc.perform(request(put(check),"{\"done\":false}")).andExpect(status().isNoContent());
        mvc.perform(request(put("/api/planner/tasks/"+task),update.replace("true","false").replace(":0",":1")))
                .andExpect(status().isNoContent());
        mvc.perform(get(board).with(user("admin").roles("ADMIN"))).andExpect(jsonPath("$.xp").value(0));
    }

    @Test
    void accountIsolationAndReviewWeekValidation() throws Exception {
        mvc.perform(get(HERO)).andExpect(status().isUnauthorized());
        long hero = create(HERO,profile);
        var board = HERO+"/"+hero;
        db.sql().update("INSERT INTO accounts(username,display_name,access_role,password_hash) VALUES (?,?,?,?)",
                "rpg_viewer","测试","VIEWER","unused");
        var viewer = user("rpg_viewer").roles("VIEWER");
        mvc.perform(get(board).with(viewer)).andExpect(status().isNotFound());
        mvc.perform(post(board+"/bosses").with(viewer).with(csrf()).contentType(APPLICATION_JSON)
                .content("{\"title\":\"越权\"}")).andExpect(status().isNotFound());
        mvc.perform(post(HERO).with(viewer).with(csrf()).contentType(APPLICATION_JSON).content(profile))
                .andExpect(status().isOk());
        var monday = today.with(DayOfWeek.MONDAY);
        var body = """
                {"keepText":"早读","improveText":"专注","stopText":"","startText":"散步"}
                """;
        for (int i=0;i<2;i++) {
            mvc.perform(request(put(board+"/reviews/"+monday),body)).andExpect(status().isNoContent());
        }
        mvc.perform(request(put(board+"/reviews/"+monday.plusDays(1)),body)).andExpect(status().isBadRequest());
        mvc.perform(get(board).with(user("admin").roles("ADMIN"))).andExpect(jsonPath("$.reviews.length()").value(1));
    }

    @Test
    void existingPlannerHabitCanOnlyBelongToOneCharacter() throws Exception {
        long hero = create(HERO,profile);
        long habit = create("/api/planner/habits","{\"title\":\"阅读\",\"startDate\":\""+today+"\"}");
        var body = "{\"plannerId\":"+habit+",\"category\":\"学习\"}";
        var path = HERO+"/"+hero+"/habits";
        mvc.perform(request(post(path),body)).andExpect(status().isOk());
        mvc.perform(request(post(path),body)).andExpect(status().isConflict());
    }
}
