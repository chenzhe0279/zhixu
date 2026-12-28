package cn.zhixu;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
class BlogIntegrationTest {
    private static final String POSTS = "/api/blog/posts";
    private static final String EDITOR = "/api/blog/admin/posts";
    private static final String SETTINGS = "/api/blog/admin/profile";
    private static final String PROFILE = "/api/blog/profile";
    private static final String CATALOG = "/api/blog/catalog";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired RegistrarJdbc db;
    @Autowired StringRedisTemplate redis;

    private final String key = "ZX" + UUID.randomUUID().toString().substring(0, 8);
    private final Set<String> cacheKeys = new HashSet<>();

    @AfterEach
    void clearOwnSnapshots() {
        if (!cacheKeys.isEmpty()) redis.delete(cacheKeys);
    }

    private ObjectNode form(String mark) {
        var body = json.createObjectNode().put("title", mark + " 随笔")
                .put("summary", mark + " 摘要").put("content", "## " + mark + " 正文\n\n一段正文。")
                .put("category", mark + "分类").put("cover", "ridge").put("pinned", false);
        body.putArray("tags").add(mark + "甲").add(mark + "乙");
        return body;
    }

    private MockHttpServletRequestBuilder owner(MockHttpServletRequestBuilder request) {
        return request.with(user("admin").roles("ADMIN")).with(csrf());
    }

    private JsonNode ok(MockHttpServletRequestBuilder request) throws Exception {
        return json.readTree(mvc.perform(request).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
    }

    private JsonNode create(ObjectNode body, boolean publish) throws Exception {
        return ok(owner(post(EDITOR)).param("publish", String.valueOf(publish))
                .contentType(APPLICATION_JSON).content(body.toString()));
    }

    private JsonNode save(long id, ObjectNode body, boolean publish) throws Exception {
        return ok(owner(put(EDITOR + "/" + id)).param("publish", String.valueOf(publish))
                .contentType(APPLICATION_JSON).content(body.toString()));
    }

    // Snapshot UUIDs are generated on publish. Only register keys belonging to our own test posts.
    private String snapshotKey(long id) {
        String result = db.sql().queryForObject("""
                SELECT CONCAT('zhixu:blog:v1:',cache_key,':',id,':',version)
                FROM blog_published WHERE id=?
                """, String.class, id);
        assertNotNull(result);
        cacheKeys.add(result);
        return result;
    }

    private JsonNode read(long id) throws Exception {
        snapshotKey(id);
        return ok(get(POSTS + "/" + id));
    }

    private JsonNode query(String term) throws Exception {
        return ok(get(POSTS).param("q", term));
    }

    private int count(JsonNode catalog, String group, String name) {
        for (var item : catalog.path(group)) {
            if (item.path("name").asText().equals(name)) return item.path("count").asInt();
        }
        return 0;
    }

    private void assertOnly(JsonNode page, long id) {
        assertEquals(1, page.path("total").asInt());
        assertEquals(1, page.path("items").size());
        assertEquals(id, page.at("/items/0/id").asLong());
        assertTrue(page.at("/items/0/content").isMissingNode() || page.at("/items/0/content").isNull());
    }

    @Test
    void directBrowserEntryPointsForwardToTheSharedFrontend() throws Exception {
        for (String path : List.of("/campus", "/blog", "/blog/post/42", "/blog/about", "/blog/archive", "/blog/studio")) {
            mvc.perform(get(path)).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        }
        // The standalone server test build may not include the packaged Vite output.
        if (getClass().getResource("/static/index.html") != null) {
            mvc.perform(get("/")).andExpect(status().isOk());
        }
    }

    @Test
    void anonymousReadersSeeThePublicBlogButCannotReadEducationDataOrManageContent() throws Exception {
        for (String url : List.of(POSTS, CATALOG, PROFILE)) mvc.perform(get(url)).andExpect(status().isOk());
        var session = ok(get("/api/session"));
        assertTrue(session.path("user").isNull());
        assertFalse(session.path("owner").asBoolean(true));
        for (String url : List.of("/api/me", "/api/students", "/api/classes", "/api/courses",
                "/api/enrollments", "/api/overview", "/api/accounts", "/api/audit", EDITOR, EDITOR + "/1")) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
        }
        mvc.perform(post(EDITOR).with(csrf()).contentType(APPLICATION_JSON).content(form(key).toString()))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(EDITOR).with(user("admin").roles("ADMIN")).contentType(APPLICATION_JSON)
                .content(form(key).toString())).andExpect(status().isForbidden());
        assertTrue(ok(get("/api/session").with(user("admin").roles("ADMIN"))).path("owner").asBoolean());
    }

    @ParameterizedTest
    @CsvSource({"otherAdmin,ADMIN", "admin,STAFF", "admin,VIEWER", "reader,VIEWER"})
    void nameAndRoleMustBothMatchToManageThePersonalBlog(String name, String role) throws Exception {
        if (!name.equals("admin")) {
            name = key + name;
            db.insert("""
                    INSERT INTO accounts(username, display_name, access_role, password_hash)
                    VALUES (?, '访客测试', ?, 'disabled-for-authentication')
                    """, name, role);
        }
        assertFalse(ok(get("/api/session").with(user(name).roles(role))).path("owner").asBoolean(true));
        long id = create(form(key), false).path("id").asLong();
        String path = EDITOR + "/" + id;
        for (var request : List.of(get(EDITOR), get(path), post(EDITOR), put(path),
                post(path + "/withdraw"), delete(path), put(SETTINGS))) {
            mvc.perform(request.with(user(name).roles(role)).with(csrf())
                            .param("version", "0").contentType(APPLICATION_JSON).content(form(key).toString()))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get(POSTS + "/" + id).with(user(name).roles(role))).andExpect(status().isNotFound());
        assertEquals("DRAFT", ok(owner(get(path))).path("status").asText());
    }

    @Test
    void anotherAdministratorCannotDisableDemoteOrResetTheBlogOwner() throws Exception {
        db.insert("""
                INSERT INTO accounts(username,display_name,access_role,password_hash)
                VALUES (?, '其他管理员', 'ADMIN', 'disabled-for-authentication')
                """, key);
        long id = db.count("SELECT id FROM accounts WHERE username='admin'");
        long version = db.count("SELECT version FROM accounts WHERE id=?", id);
        var original = json.createObjectNode().put("username", "admin").put("displayName", "站长")
                .put("role", "ADMIN").put("enabled", true).put("version", version);
        for (var body : List.of(original.deepCopy().put("enabled", false),
                original.deepCopy().put("role", "VIEWER"),
                original.deepCopy().put("password", UUID.randomUUID().toString()))) {
            mvc.perform(put("/api/accounts/{id}", id).with(user(key).roles("ADMIN")).with(csrf())
                            .contentType(APPLICATION_JSON).content(body.toString()))
                    .andExpect(status().isForbidden());
        }
        assertEquals(1, db.count("""
                SELECT COUNT(*) FROM accounts WHERE id=? AND version=? AND enabled AND access_role='ADMIN'
                """, id, version));
        assertEquals(0, db.count("SELECT COUNT(*) FROM audit_log WHERE actor=? AND action='更新账号'", key));
    }

    @Test
    void draftsArePrivateEvenInSearchCatalogAndArchive() throws Exception {
        var before = ok(get(CATALOG));
        var draft = create(form(key).put("content", ""), false);
        long id = draft.path("id").asLong();
        assertEquals("DRAFT", draft.path("status").asText());
        assertTrue(draft.path("publishedAt").isNull());
        mvc.perform(get(POSTS + "/" + id)).andExpect(status().isNotFound());
        assertEquals(before, ok(get(CATALOG)));
        assertEquals(0, query(key).path("total").asInt());
        assertEquals(0, ok(get(POSTS).param("q", key).param("archive", "true")).path("total").asInt());
        assertOnly(ok(owner(get(EDITOR)).param("q", key).param("status", "DRAFT")), id);
        mvc.perform(owner(put(EDITOR + "/" + id)).param("publish", "true").contentType(APPLICATION_JSON)
                        .content(form(key).put("content", "   ").put("version", 0).toString()))
                .andExpect(status().isBadRequest());
        assertEquals("DRAFT", ok(owner(get(EDITOR + "/" + id))).path("status").asText());
    }

    @Test
    void editingAPublishedPostDoesNotExposeUnpublishedChanges() throws Exception {
        String secret = key + "私";
        var original = create(form(key), true);
        long id = original.path("id").asLong();
        assertEquals("PUBLISHED", original.path("status").asText());
        JsonNode publicCopy = read(id);
        String firstKey = snapshotKey(id);
        assertNotNull(redis.opsForValue().get(firstKey));
        assertTrue(redis.getExpire(firstKey) > 0);
        var changed = save(id, form(secret).put("version", 0).put("pinned", true), false);
        assertEquals("CHANGED", changed.path("status").asText());
        assertEquals(1, changed.path("version").asInt());
        assertOnly(ok(owner(get(EDITOR)).param("q", secret).param("status", "CHANGED")), id);
        assertEquals(changed.path("content"), ok(owner(get(EDITOR + "/" + id))).path("content"));
        assertEquals(publicCopy, read(id));
        var page = query(key);
        assertOnly(page, id);
        assertFalse(page.toString().contains(secret));
        assertEquals(0, query(secret).path("total").asInt());
        assertFalse(ok(get(CATALOG)).toString().contains(secret));
        assertEquals(0, db.count("SELECT COUNT(*) FROM audit_log WHERE LOCATE(?,detail)>0", secret),
                "其他教务管理员也能查看审计日志，未发布标题必须保密");
        var published = save(id, form(secret).put("version", 1).put("pinned", true), true);
        assertEquals("PUBLISHED", published.path("status").asText());
        assertEquals(2, published.path("version").asInt());
        assertNotEquals(firstKey, snapshotKey(id));
        assertEquals(published.path("content"), read(id).path("content"));
        assertOnly(query(secret), id);
        var catalog = ok(get(CATALOG));
        assertEquals(0, count(catalog, "categories", key + "分类"));
        assertEquals(1, count(catalog, "categories", secret + "分类"));
        assertEquals(1, count(catalog, "tags", secret + "甲"));
    }

    @Test
    void pinnedOrderArchivePaginationAndExactTagFiltersStayConsistent() throws Exception {
        int initial = ok(get(CATALOG)).path("total").asInt();
        long pinned = create(form(key + "一").put("pinned", true), true).path("id").asLong();
        long newer = create(form(key + "二"), true).path("id").asLong();
        var first = ok(get(POSTS).param("size", "1").param("q", key));
        assertEquals(2, first.path("total").asInt());
        assertEquals(1, first.path("items").size());
        assertEquals(pinned, first.at("/items/0/id").asLong());
        var second = ok(get(POSTS).param("size", "1").param("q", key).param("page", "2"));
        assertEquals(newer, second.at("/items/0/id").asLong());
        var archive = ok(get(POSTS).param("q", key).param("archive", "true").param("size", "50"));
        assertEquals(newer, archive.at("/items/0/id").asLong());
        assertEquals(pinned, archive.at("/items/1/id").asLong());
        assertOnly(ok(get(POSTS).param("category", key + "一分类")), pinned);
        assertOnly(ok(get(POSTS).param("tag", key + "二乙")), newer);
        assertEquals(0, ok(get(POSTS).param("tag", key + "二")).path("total").asInt());
        assertEquals(0, ok(get(POSTS).param("category", key + "一分类")
                .param("tag", key + "二乙")).path("total").asInt());
        var catalog = ok(get(CATALOG));
        assertEquals(initial + 2, catalog.path("total").asInt());
        assertEquals(1, count(catalog, "categories", key + "一分类"));
        assertEquals(1, count(catalog, "tags", key + "二甲"));
        assertEquals(1, count(catalog, "tags", key + "二乙"));
    }

    @Test
    void staleEditorsCannotOverwriteWithdrawOrDeleteNewerWork() throws Exception {
        long id = create(form(key), false).path("id").asLong();
        String path = EDITOR + "/" + id;
        var published = save(id, form(key).put("version", 0), true);
        assertEquals("PUBLISHED", published.path("status").asText());
        assertEquals(1, published.path("version").asInt());
        assertTrue(published.path("publishedAt").isTextual());
        read(id);
        mvc.perform(owner(put(path)).param("publish", "true").contentType(APPLICATION_JSON)
                        .content(form(key + "旧").put("version", 0).toString()))
                .andExpect(status().isConflict());
        mvc.perform(owner(post(path + "/withdraw")).param("version", "0")).andExpect(status().isConflict());
        mvc.perform(owner(delete(path)).param("version", "1")).andExpect(status().isConflict());
        assertEquals(published.path("title"), read(id).path("title"));
        var withdrawn = ok(owner(post(path + "/withdraw")).param("version", "1"));
        assertEquals("DRAFT", withdrawn.path("status").asText());
        assertEquals(2, withdrawn.path("version").asInt());
        mvc.perform(get(POSTS + "/" + id)).andExpect(status().isNotFound());
        assertEquals(0, query(key).path("total").asInt());
        assertEquals(0, count(ok(get(CATALOG)), "tags", key + "甲"));
        mvc.perform(owner(delete(path)).param("version", "1")).andExpect(status().isConflict());
        assertEquals("DRAFT", ok(owner(get(path))).path("status").asText());
        mvc.perform(owner(delete(path)).param("version", "2")).andExpect(status().isNoContent());
        mvc.perform(owner(get(path))).andExpect(status().isNotFound());
        mvc.perform(get(POSTS + "/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void invalidPostDataIsRejectedWithoutSavingAnyDraft() throws Exception {
        ObjectNode tooMany = form(key);
        tooMany.putArray("tags").add("一").add("二").add("三").add("四").add("五").add("六").add("七");
        ObjectNode tooLong = form(key);
        tooLong.putArray("tags").add("甲".repeat(17));
        for (var body : List.of(form(key).put("title", " "), form(key).put("title", "甲".repeat(101)),
                form(key).put("summary", "摘".repeat(241)), form(key).put("category", "类".repeat(25)),
                form(key).put("content", "a".repeat(60001)), form(key).put("cover", "custom"), tooMany, tooLong)) {
            mvc.perform(owner(post(EDITOR)).param("publish", "false")
                            .contentType(APPLICATION_JSON).content(body.toString()))
                    .andExpect(status().isBadRequest());
        }
        assertEquals(0, ok(owner(get(EDITOR)).param("q", key)).path("total").asInt());
    }

    @Test
    void profileUpdatesRequireTheCurrentVersionAndRollBackWithPublication() throws Exception {
        var original = ok(get(PROFILE));
        int version = original.path("version").asInt();
        var profile = json.createObjectNode().put("title", key).put("author", "作者")
                .put("bio", "一段简介").put("about", "## 关于\n\n测试内容。").put("version", version);
        mvc.perform(owner(put(SETTINGS)).contentType(APPLICATION_JSON)
                .content(profile.deepCopy().put("author", " ").toString())).andExpect(status().isBadRequest());
        assertEquals(original, ok(get(PROFILE)));
        var result = ok(owner(put(SETTINGS)).contentType(APPLICATION_JSON).content(profile.toString()));
        assertEquals(version + 1, result.path("version").asInt());
        assertEquals(result, ok(get(PROFILE)));
        mvc.perform(owner(put(SETTINGS)).contentType(APPLICATION_JSON)
                .content(profile.put("author", "失效版本").toString())).andExpect(status().isConflict());
        assertEquals(result, ok(get(PROFILE)));
        long id = create(form(key), true).path("id").asLong();
        assertEquals(form(key).path("content"), read(id).path("content"));
        assertEquals(2, db.count("SELECT COUNT(*) FROM audit_log WHERE actor='admin' AND LOCATE(?,detail)>0", key));
        TestTransaction.flagForRollback();
        TestTransaction.end();
        assertEquals(original, ok(get(PROFILE)));
        assertEquals(0, db.count("SELECT COUNT(*) FROM audit_log WHERE actor='admin' AND LOCATE(?,detail)>0", key));
        mvc.perform(get(POSTS + "/" + id)).andExpect(status().isNotFound());
        mvc.perform(owner(get(EDITOR + "/" + id))).andExpect(status().isNotFound());
        assertEquals(0, query(key).path("total").asInt());
    }
}
