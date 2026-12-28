package cn.zhixu;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "ZX_INTEGRATION", matches = "true")
class AccessIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired RegistrarJdbc db;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper json;
    @Autowired StringRedisTemplate redis;

    private final String actor = "ZX" + UUID.randomUUID().toString().substring(0, 8);
    private final String password = UUID.randomUUID().toString();

    private long createAccount(String role) {
        return db.insert("""
                INSERT INTO accounts(username,display_name,access_role,password_hash)
                VALUES (?, '测试人员', ?, ?)
                """, actor, role, passwords.encode(password)).id();
    }

    private long revision() {
        return db.count("SELECT revision FROM registry_state WHERE id=1");
    }

    private long events(String action) {
        return db.count("SELECT COUNT(*) FROM audit_log WHERE actor=? AND action=?", actor, action);
    }

    // Get a real session-bound CSRF token, just as the browser does before login or after a session change.
    private String token(MockHttpSession session) throws Exception {
        var response = mvc.perform(get("/api/csrf").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty()).andReturn().getResponse();
        return json.readTree(response.getContentAsByteArray()).get("token").asText();
    }

    private MockHttpSession login(String secret) throws Exception {
        var session = new MockHttpSession();
        var result = mvc.perform(post("/api/login").servletPath("/api/login").session(session)
                        .header("X-CSRF-TOKEN", token(session)).param("username", actor).param("password", secret))
                .andExpect(status().isNoContent()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    // MockMvc's default empty servlet path skips filters that inspect the actual servlet path.
    private void assertRevoked(MockHttpSession session) throws Exception {
        mvc.perform(get("/api/me").servletPath("/api/me").session(session))
                .andExpect(status().isUnauthorized());
        assertTrue(session.isInvalid(), "应销毁已撤销的会话");
    }

    private String accountForm(String role, boolean enabled) {
        return """
                {"username":"%s","role":"%s","displayName":"测试人员","enabled":%s,"version":0}
                """.formatted(actor, role, enabled);
    }

    @Test
    void anonymousAndMissingCsrfRequestsAreRejectedBeforeAnyWrite() throws Exception {
        long before = revision();
        mvc.perform(get("/api/students")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/audit")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/login").param("username", actor).param("password", password))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/classes").with(user(actor).roles("ADMIN")).contentType(APPLICATION_JSON)
                        .content(classForm()))
                .andExpect(status().isForbidden());
        assertEquals(0, db.count("SELECT COUNT(*) FROM classes WHERE name=?", actor));
        assertEquals(0, events("新增班级"));
        assertEquals(before, revision());
    }

    @ParameterizedTest
    @ValueSource(strings = {"STAFF", "VIEWER"})
    void nonAdminsCannotManageAccountsReadAuditOrChangeStudentRecords(String role) throws Exception {
        mvc.perform(get("/api/students").with(user(actor).roles(role))).andExpect(status().isOk());
        for (String url : List.of("/api/accounts", "/api/audit")) {
            mvc.perform(get(url).with(user(actor).roles(role))).andExpect(status().isForbidden());
        }
        for (String url : List.of("/api/accounts", "/api/students", "/api/students/import",
                "/api/students/export-log", "/api/classes", "/api/courses")) {
            mvc.perform(post(url).with(user(actor).roles(role)).with(csrf())
                            .contentType(APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(delete("/api/students/1").with(user(actor).roles(role)).with(csrf())
                        .param("version", "0")).andExpect(status().isForbidden());
    }

    @Test
    void viewerCannotWriteOrExportGradesWhileStaffCanRecordAnExport() throws Exception {
        long before = revision();
        mvc.perform(put("/api/enrollments/scores").with(user(actor).roles("VIEWER")).with(csrf())
                        .contentType(APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/enrollments").with(user(actor).roles("VIEWER")).with(csrf())
                        .contentType(APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        String export = "{\"courseId\":1,\"count\":2}";
        mvc.perform(post("/api/enrollments/export-log").with(user(actor).roles("VIEWER")).with(csrf())
                        .contentType(APPLICATION_JSON).content(export)).andExpect(status().isForbidden());
        assertEquals(0, events("申请导出成绩"));
        mvc.perform(post("/api/enrollments/export-log").with(user(actor).roles("STAFF")).with(csrf())
                        .contentType(APPLICATION_JSON).content(export)).andExpect(status().isNoContent());
        assertEquals(1, events("申请导出成绩"));
        assertEquals(before, revision(), "只记录导出申请不应使看板缓存失效");
    }

    @ParameterizedTest
    @CsvSource({"VIEWER,true", "STAFF,false"})
    void changingRoleOrDisablingAnAccountInvalidatesPreviousSession(String role, boolean enabled) throws Exception {
        long id = createAccount("STAFF");
        MockHttpSession session = login(password);
        mvc.perform(get("/api/me").servletPath("/api/me").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("STAFF"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(put("/api/accounts/{id}", id).with(user("admin").roles("ADMIN")).with(csrf())
                        .contentType(APPLICATION_JSON).content(accountForm(role, enabled)))
                .andExpect(status().isNoContent());
        assertEquals(1, db.count("SELECT version FROM accounts WHERE id=?", id));
        assertRevoked(session);
        if (enabled) {
            mvc.perform(get("/api/me").servletPath("/api/me").session(login(password)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.role").value(role));
        } else {
            mvc.perform(post("/api/login").with(csrf()).param("username", actor).param("password", password))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void passwordChangeRevokesEveryActiveSessionAndReplacesTheStoredCredential() throws Exception {
        long id = createAccount("VIEWER");
        MockHttpSession first = login(password);
        MockHttpSession second = login(password);
        String replacement = UUID.randomUUID().toString();
        mvc.perform(put("/api/password").servletPath("/api/password").session(first)
                        .header("X-CSRF-TOKEN", token(first)).contentType(APPLICATION_JSON)
                        .content(json.writeValueAsBytes(new AccountController.PasswordForm(password, replacement))))
                .andExpect(status().isNoContent());
        assertRevoked(first);
        assertRevoked(second);
        var stored = db.sql().queryForObject("SELECT password_hash FROM accounts WHERE id=?", String.class, id);
        assertNotEquals(replacement, stored);
        assertFalse(passwords.matches(password, stored));
        assertTrue(passwords.matches(replacement, stored));
        assertEquals(1, events("修改密码"));
        assertEquals(0, db.count("SELECT COUNT(*) FROM audit_log WHERE actor=? AND (LOCATE(?,detail)>0 OR LOCATE(?,detail)>0)",
                actor, password, replacement));
    }

    @Test
    void anAdministratorCannotDisableOrDemoteTheirOwnAccount() throws Exception {
        long id = createAccount("ADMIN");
        for (String body : List.of(accountForm("ADMIN", false), accountForm("VIEWER", true))) {
            mvc.perform(put("/api/accounts/{id}", id).with(user(actor).roles("ADMIN")).with(csrf())
                            .contentType(APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        assertEquals(1, db.count("SELECT COUNT(*) FROM accounts WHERE id=? AND enabled AND access_role='ADMIN' AND version=0", id));
        assertEquals(0, events("更新账号"));
    }

    private String classForm() {
        return """
                {"name":"%s","major":"软件工程","grade":2026,"advisor":"测试教师"}
                """.formatted(actor);
    }

    private void assertOverview(String key, long count) throws Exception {
        mvc.perform(get("/api/overview").with(user(actor).roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.classes").value((int) count));
        String cached = redis.opsForValue().get(key);
        assertNotNull(cached);
        assertEquals(count, json.readTree(cached).get("classes").asLong());
        Long ttl = redis.getExpire(key);
        assertTrue(ttl != null && ttl > 0 && ttl <= 300, "看板缓存应在五分钟内失效");
    }

    @Test
    void registryWriteUsesANewCacheKeyAndRollbackRestoresDataAuditAndRevision() throws Exception {
        // Redis does not participate in the database transaction. Never populate the application's real
        // cache namespace with this test's uncommitted snapshot, even if the test aborts midway.
        String namespace = UUID.randomUUID().toString();
        db.sql().update("UPDATE registry_state SET instance_key=? WHERE id=1", namespace);
        long before = revision();
        long count = db.count("SELECT COUNT(*) FROM classes");
        String prefix = "zhixu:v1:" + namespace + ":overview:";
        String initial = prefix + before;
        String updated = prefix + (before + 1);
        try {
            assertOverview(initial, count);
            mvc.perform(post("/api/classes").with(user(actor).roles("ADMIN")).with(csrf())
                            .contentType(APPLICATION_JSON).content(classForm())).andExpect(status().isOk());
            assertEquals(before + 1, revision());
            assertEquals(1, events("新增班级"));
            assertOverview(updated, count + 1);
            assertEquals(count, json.readTree(redis.opsForValue().get(initial)).get("classes").asLong());
            TestTransaction.flagForRollback();
            TestTransaction.end();
            assertEquals(before, revision());
            assertEquals(0, db.count("SELECT COUNT(*) FROM classes WHERE name=?", actor));
            assertEquals(0, events("新增班级"));
            assertEquals(0, db.count("SELECT COUNT(*) FROM registry_state WHERE instance_key=?", namespace));
        } finally {
            redis.delete(List.of(initial, updated));
        }
    }
}
