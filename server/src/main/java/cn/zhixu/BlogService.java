package cn.zhixu;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static cn.zhixu.RegistrarJdbc.verifyVersion;

@Service
@Transactional
class BlogService {
    record BlogForm(String title, String summary, String content, String category, List<String> tags,
                    String cover, boolean pinned, Integer version) {}

    record BlogPost(long id, String title, String summary, @JsonInclude(JsonInclude.Include.NON_NULL) String content,
                    String category, List<String> tags, String cover, boolean pinned, int version,
                    LocalDateTime publishedAt, LocalDateTime updatedAt, String status) {}

    record BlogProfile(String title, String author, String bio, String about, Integer version) {}

    private static final Set<String> COVERS = Set.of("ridge", "coast", "forest", "night", "campus", "city");
    private final RegistrarJdbc db;
    private final BlogReader reader;
    private final AuditService audit;
    private final ObjectMapper json;

    BlogService(RegistrarJdbc db, BlogReader reader, AuditService audit, ObjectMapper json) {
        this.db = db;
        this.reader = reader;
        this.audit = audit;
        this.json = json;
    }

    private static String text(String raw, String field, int max) {
        String value = raw == null ? "" : raw;
        if (value.codePointCount(0, value.length()) > max) {
            throw new BusinessException(400, field + "最多 " + max + " 个字符");
        }
        return value;
    }

    private static String label(String raw, String field, int max) {
        String value = text(raw, field, max).strip();
        if (value.isEmpty()) throw new BusinessException(400, field + "不能为空");
        if (value.codePoints().anyMatch(Character::isISOControl)) {
            throw new BusinessException(400, field + "不能含控制字符");
        }
        return value;
    }

    private static BlogForm normalize(BlogForm form, boolean publish) {
        String content = text(form.content, "正文", 60000);
        if (publish && content.isBlank()) throw new BusinessException(400, "发布前请填写正文");
        if (form.cover == null || !COVERS.contains(form.cover)) throw new BusinessException(400, "请使用可选封面");
        var tags = new LinkedHashSet<String>();
        if (form.tags != null) {
            if (form.tags.size() > 6) throw new BusinessException(400, "每篇文章最多 6 个标签");
            for (String tag : form.tags) tags.add(label(tag, "标签", 16));
        }
        return new BlogForm(label(form.title, "标题", 100), text(form.summary, "摘要", 240), content,
                label(form.category, "分类", 24), List.copyOf(tags), form.cover, form.pinned, form.version);
    }

    private String serialize(List<String> tags) {
        try {
            return json.writeValueAsString(tags);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("标签无法序列化", ex);
        }
    }

    public BlogPost create(BlogForm input, boolean publish, String actor) {
        var form = normalize(input, publish);
        long id = db.insert("""
                INSERT INTO blog_posts(title,summary,content,category,tags,cover,pinned,first_published_at)
                VALUES(?,?,?,?,?,?,?,IF(?,CURRENT_TIMESTAMP(6),NULL))
                """, form.title, form.summary, form.content, form.category, serialize(form.tags), form.cover,
                form.pinned, publish).id();
        return finish(id, form.title, publish, actor);
    }

    private record Current(int version) {}

    // All mutations lock the same working copy before touching its public snapshot.
    private void lock(long id, Integer version) {
        var current = db.find(Current.class, "SELECT version FROM blog_posts WHERE id=? FOR UPDATE", id);
        verifyVersion(version, current.version);
    }

    public BlogPost update(long id, BlogForm input, boolean publish, String actor) {
        var form = normalize(input, publish);
        lock(id, form.version);
        db.sql().update("""
                UPDATE blog_posts SET title=?,summary=?,content=?,category=?,tags=?,cover=?,pinned=?,
                   first_published_at=IF(?,COALESCE(first_published_at,CURRENT_TIMESTAMP(6)),first_published_at),
                   version=version+1 WHERE id=?
                """, form.title, form.summary, form.content, form.category, serialize(form.tags), form.cover,
                form.pinned, publish, id);
        return finish(id, form.title, publish, actor);
    }

    private BlogPost finish(long id, String title, boolean publish, String actor) {
        if (publish) {
            // Transactional replacement keeps existing readers on the old snapshot until commit.
            db.sql().update("DELETE FROM blog_published WHERE id=?", id);
            db.sql().update("""
                    INSERT INTO blog_published(id,title,summary,content,category,tags,cover,pinned,
                                               version,published_at,updated_at,cache_key)
                    SELECT id,title,summary,content,category,tags,cover,pinned,version,
                           first_published_at,updated_at,UUID() FROM blog_posts WHERE id=?
                    """, id);
        }
        // Education administrators may see the shared audit log. Never copy a draft title into it.
        audit.event(actor, publish ? "发布文章" : "保存草稿", "文章 #" + id + (publish ? " · " + title : ""));
        return reader.draft(id);
    }

    public BlogPost withdraw(long id, int version, String actor) {
        lock(id, version);
        if (db.sql().update("DELETE FROM blog_published WHERE id=?", id) == 0) {
            throw new BusinessException(409, "文章尚未发布或已撤回");
        }
        db.sql().update("UPDATE blog_posts SET version=version+1 WHERE id=?", id);
        audit.event(actor, "撤回文章", "文章 #" + id);
        return reader.draft(id);
    }

    public void delete(long id, int version, String actor) {
        lock(id, version);
        if (db.count("SELECT COUNT(*) FROM blog_published WHERE id=?", id) != 0) {
            throw new BusinessException(409, "已发布的文章需先撤回再删除");
        }
        db.sql().update("DELETE FROM blog_posts WHERE id=?", id);
        audit.event(actor, "删除草稿", "文章 #" + id);
    }

    public BlogProfile saveProfile(BlogProfile profile, String actor) {
        String title = label(profile.title, "博客名称", 30);
        String author = label(profile.author, "作者", 30);
        String bio = text(profile.bio, "简介", 100);
        String about = text(profile.about, "关于", 8000);
        int version = db.sql().queryForObject("SELECT version FROM blog_profile WHERE id=1 FOR UPDATE", Integer.class);
        verifyVersion(profile.version, version);
        db.sql().update("UPDATE blog_profile SET title=?,author=?,bio=?,about=?,version=version+1 WHERE id=1",
                title, author, bio, about);
        audit.event(actor, "修改博客设置", title + " · " + author);
        return reader.profile();
    }
}
