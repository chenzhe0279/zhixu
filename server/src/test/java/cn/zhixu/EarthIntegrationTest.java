package cn.zhixu;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named="ZX_INTEGRATION", matches="true")
class EarthIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired RegistrarJdbc db;
    private static final String SAVE="/api/earth/saves";
    private String body(String choices) {
        return """
                {"name":"旅行者","home":"海边小镇","talent":"好奇心","choices":[%s]}
                """.formatted(choices);
    }

    @Test
    void guestSimulationEnforcesLockedChoicesAndKeepsBranchHistory() throws Exception {
        var url="/api/earth/play";
        mvc.perform(post(url).with(csrf()).contentType(APPLICATION_JSON).content(body("0,0")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.event.story").value(org.hamcrest.Matchers.containsString("小满")))
                .andExpect(jsonPath("$.memories.length()").value(2));
        mvc.perform(post(url).with(csrf()).contentType(APPLICATION_JSON).content(body("0,0,0,0,0,0,0")))
                .andExpect(status().isBadRequest());
        mvc.perform(post(url).with(csrf()).contentType(APPLICATION_JSON).content(body("3")))
                .andExpect(status().isBadRequest());
        mvc.perform(get(SAVE)).andExpect(status().isUnauthorized());
    }

    @Test
    void savesArePrivateAndRejectDivergentUpdates() throws Exception {
        var admin=user("admin").roles("ADMIN");
        db.sql().update("INSERT INTO accounts(username,display_name,access_role,password_hash) VALUES (?,?,?,?)",
                "earth_viewer","测试","VIEWER","unused");
        var viewer=user("earth_viewer").roles("VIEWER");
        var response=mvc.perform(post(SAVE).with(viewer).with(csrf()).contentType(APPLICATION_JSON).content(body("")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String path=SAVE+"/"+com.jayway.jsonpath.JsonPath.parse(response).read("$.id",Long.class);
        mvc.perform(get(path).with(admin)).andExpect(status().isNotFound());
        mvc.perform(put(path).with(admin).with(csrf()).contentType(APPLICATION_JSON).content(body("1")))
                .andExpect(status().isNotFound());
        for (int i=0;i<2;i++) {
            mvc.perform(put(path).with(viewer).with(csrf()).contentType(APPLICATION_JSON).content(body("1")))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.game.event.age").value(5));
        }
        mvc.perform(put(path).with(viewer).with(csrf()).contentType(APPLICATION_JSON).content(body("2")))
                .andExpect(status().isConflict());
        mvc.perform(get(path).with(viewer)).andExpect(jsonPath("$.game.run.choices[0]").value(1));
    }

    @Test
    void everyOriginAndTalentCanReachAnEnding() {
        for(var home:EarthGame.Home.values()) for(var talent:EarthGame.Talent.values()) {
            var choices=new java.util.ArrayList<Integer>();
            for(int step=0;step<21;step++){
                var game=EarthGame.play(new EarthGame.Run("旅行者",home,talent,choices));
                var options=game.event().options();
                int index=step%3;
                while(options.get(index).locked()!=null) index=(index+1)%3;
                choices.add(index);
            }
            var finished=EarthGame.play(new EarthGame.Run("旅行者",home,talent,List.copyOf(choices)));
            assertNotNull(finished.ending());
            assertEquals(21,finished.memories().size());
            assertTrue(finished.stats().funds()>=0);
            assertEquals(finished,EarthGame.play(finished.run()));
        }
    }
}
