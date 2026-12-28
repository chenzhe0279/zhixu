package cn.zhixu;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static cn.zhixu.BlogService.*;
import static cn.zhixu.RegistrarJdbc.*;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
class BlogReader {
    record Facet(String name, long count) {}
    record Catalog(List<Facet> categories, List<Facet> tags, long total) {}
    private record Row(long id, String title, String summary, String content, String category, String tags,
                       String cover, boolean pinned, int version, LocalDateTime publishedAt,
                       LocalDateTime updatedAt, String status) {}
    private record Snapshot(String cacheKey, int version) {}

    private static final String COLUMNS = "p.id,p.title,p.summary,p.category,p.tags,p.cover,p.pinned,p.version,p.updated_at,";
    private static final String PUBLIC_FIELDS = COLUMNS + "p.published_at,'PUBLISHED' AS status,";
    private static final String PUBLIC_SOURCE = "FROM blog_published p";
    private static final String DRAFT_STATUS = """
            CASE WHEN live.id IS NULL THEN 'DRAFT'
                 WHEN live.version=p.version THEN 'PUBLISHED' ELSE 'CHANGED' END
            """;
    private static final String DRAFT_FIELDS = COLUMNS + "live.published_at," + DRAFT_STATUS + " AS status,";
    private static final String DRAFT_SOURCE = "FROM blog_posts p LEFT JOIN blog_published live ON live.id=p.id";
    private static final String EXPAND_TAGS =
            " CROSS JOIN JSON_TABLE(p.tags, '$[*]' COLUMNS(tag VARCHAR(16) PATH '$')) AS jt";
    private static final String TAG = "CAST(jt.tag AS CHAR CHARACTER SET utf8mb4) COLLATE utf8mb4_bin";

    private final RegistrarJdbc db;
    private final BlogCache cache;
    private final ObjectMapper json;

    BlogReader(RegistrarJdbc db, BlogCache cache, ObjectMapper json) {
        this.db = db;
        this.cache = cache;
        this.json = json;
    }

    BlogProfile profile() {
        return db.find(BlogProfile.class, "SELECT title,author,bio,about,version FROM blog_profile WHERE id=?", 1);
    }

    Catalog catalog() {
        var categories = db.sql().query("""
                SELECT category,COUNT(*) n FROM blog_published GROUP BY category ORDER BY n DESC,category
                """, (rs, i) -> new Facet(rs.getString(1), rs.getLong(2)));
        var tags = db.sql().query("SELECT " + TAG + " AS label,COUNT(*) n " + PUBLIC_SOURCE + EXPAND_TAGS
                + " GROUP BY label ORDER BY n DESC,label", (rs, i) -> new Facet(rs.getString(1), rs.getLong(2)));
        return new Catalog(categories, tags, categories.stream().mapToLong(Facet::count).sum());
    }

    Page<BlogPost> published(int page, int size, String q, String category, String tag, boolean archive) {
        String selectedTag = trim(tag);
        String selectedCategory = trim(category);
        if (selectedTag != null && selectedTag.codePointCount(0, selectedTag.length()) > 16
                || selectedCategory != null && selectedCategory.codePointCount(0, selectedCategory.length()) > 24) {
            throw new BusinessException(400, "分类或标签过长");
        }
        var filter = search(q).equal("p.category", selectedCategory).equal(TAG, selectedTag);
        String source = selectedTag == null ? PUBLIC_SOURCE : PUBLIC_SOURCE + EXPAND_TAGS;
        String order = (archive ? "" : "p.pinned DESC,") + "p.published_at DESC,p.id DESC";
        return page(PUBLIC_FIELDS, source, filter, order, page, size);
    }

    Page<BlogPost> drafts(int page, int size, String q, String status) {
        String selected = trim(status);
        if (selected != null && !Set.of("DRAFT", "PUBLISHED", "CHANGED").contains(selected)) {
            throw new BusinessException(400, "文章状态无效");
        }
        var filter = search(q).equal("(" + DRAFT_STATUS + ")", selected);
        return page(DRAFT_FIELDS, DRAFT_SOURCE, filter, "p.updated_at DESC,p.id DESC", page, size);
    }

    private Filter search(String q) {
        return new Filter().search(q, "p.title", "p.summary", "p.category",
                "CAST(p.tags AS CHAR CHARACTER SET utf8mb4)", "p.content");
    }

    private Page<BlogPost> page(String fields, String source, Filter filter, String order, int page, int size) {
        if (size > 100 || size < 1) throw new BusinessException(400, "文章每页 1 至 100 条");
        var rows = db.page(Row.class, fields + "NULL AS content", source, filter, order, page, size);
        return new Page<>(rows.items().stream().map(this::post).toList(), rows.total(), page, size);
    }

    BlogPost draft(long id) {
        return post(db.find(Row.class, "SELECT " + DRAFT_FIELDS + "p.content " + DRAFT_SOURCE + " WHERE p.id=?", id));
    }

    BlogPost post(long id) {
        // A missing live row is a 404 even when the previous public copy remains in Redis.
        var snapshot = db.find(Snapshot.class, "SELECT cache_key,version FROM blog_published WHERE id=?", id);
        String key = "zhixu:blog:v1:" + snapshot.cacheKey + ":" + id + ":" + snapshot.version;
        BlogPost cached = cache.read(key, id, snapshot.version);
        if (cached != null) return cached;
        var loaded = post(db.find(Row.class, "SELECT " + PUBLIC_FIELDS + "p.content " + PUBLIC_SOURCE + " WHERE p.id=?", id));
        cache.write(key, loaded);
        return loaded;
    }

    private BlogPost post(Row row) {
        try {
            var tags = List.of(json.readValue(row.tags, String[].class));
            return new BlogPost(row.id, row.title, row.summary, row.content, row.category, tags, row.cover,
                    row.pinned, row.version, row.publishedAt, row.updatedAt, row.status);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("无法读取文章标签", ex);
        }
    }
}
