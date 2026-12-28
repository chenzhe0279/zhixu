package cn.zhixu;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

import static cn.zhixu.BlogService.BlogPost;

@Component
class BlogCache {
    private static final Logger LOG = LoggerFactory.getLogger(BlogCache.class);
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private volatile long retryAt;

    BlogCache(StringRedisTemplate redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    BlogPost read(String key, long id, int version) {
        if (System.currentTimeMillis() < retryAt) return null;
        try {
            var value = redis.opsForValue().get(key);
            if (value == null) return null;
            var post = json.readValue(value, BlogPost.class);
            if (post != null && post.id() == id && post.version() == version
                    && "PUBLISHED".equals(post.status()) && post.content() != null && post.publishedAt() != null) {
                return post;
            }
        } catch (JsonProcessingException ex) {
            LOG.warn("Discarding invalid cached blog post {}", id);
        } catch (DataAccessException ex) {
            unavailable(ex);
        }
        return null;
    }

    void write(String key, BlogPost post) {
        if (System.currentTimeMillis() < retryAt) return;
        try {
            redis.opsForValue().set(key, json.writeValueAsString(post), Duration.ofMinutes(10));
        } catch (JsonProcessingException ex) {
            LOG.warn("Unable to cache blog post {}", post.id());
        } catch (DataAccessException ex) {
            unavailable(ex);
        }
    }

    private void unavailable(DataAccessException ex) {
        retryAt = System.currentTimeMillis() + 15_000;
        LOG.warn("Blog cache unavailable, reading MySQL for 15s ({})", ex.getClass().getSimpleName());
    }
}
