package cn.zhixu;

import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

@Repository
class RegistrarJdbc {
    private final JdbcTemplate sql;

    RegistrarJdbc(JdbcTemplate sql) {
        this.sql = sql;
    }

    JdbcTemplate sql() {
        return sql;
    }

    record Id(long id) {}
    record Page<T>(List<T> items, long total, int page, int size) {}

    Id insert(String statement, Object... args) {
        var keys = new GeneratedKeyHolder();
        sql.update(connection -> {
            var ps = connection.prepareStatement(statement, new String[]{"id"});
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        }, keys);
        return new Id(Objects.requireNonNull(keys.getKey()).longValue());
    }

    <T> T find(Class<T> type, String query, long id) {
        List<T> rows = sql.query(query, DataClassRowMapper.newInstance(type), id);
        if (rows.isEmpty()) throw new BusinessException(404, "记录不存在或已被删除");
        return rows.getFirst();
    }

    long count(String query, Object... args) {
        return Objects.requireNonNull(sql.queryForObject(query, Long.class, args));
    }

    static void verifyVersion(Integer expected, int actual) {
        if (expected == null || expected < 0) throw new BusinessException(400, "请提供有效的版本号");
        if (expected != actual) throw new BusinessException(409, "记录已被修改，请刷新后重试");
    }

    static String trim(String input) {
        return input == null || input.isBlank() ? null : input.strip();
    }

    static String placeholders(int n) {
        return String.join(",", Collections.nCopies(n, "?"));
    }

    // Column names and SQL fragments are constants from the calling service, never request values.
    static final class Filter {
        private final List<Object> args = new ArrayList<>();
        private final StringJoiner conditions = new StringJoiner(" AND ", " WHERE ", "").setEmptyValue("");

        Filter equal(String column, Object value) {
            if (value != null) {
                conditions.add(column + " = ?");
                args.add(value);
            }
            return this;
        }

        Filter search(String text, String... columns) {
            String value = trim(text);
            if (value == null) return this;
            if (value.length() > 100) throw new BusinessException(400, "搜索关键词最多 100 个字符");
            String term = "%" + value.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            var alternatives = new StringJoiner(" OR ", "(", ")");
            for (String column : columns) {
                alternatives.add(column + " LIKE ? ESCAPE '!'");
                args.add(term);
            }
            conditions.add(alternatives.toString());
            return this;
        }
    }

    <T> Page<T> page(Class<T> type, String fields, String from, Filter filter, String order, int page, int size) {
        if (page < 1 || size < 1 || size > 500) throw new BusinessException(400, "页码从 1 开始，每页 1 至 500 条");
        String source = from + filter.conditions;
        long total = count("SELECT COUNT(*) " + source, filter.args.toArray());
        long offset = (long) (page - 1) * size;
        if (offset >= total) return new Page<>(List.of(), total, page, size);
        var args = new ArrayList<>(filter.args);
        args.add(size);
        args.add(offset);
        var rows = sql.query("SELECT " + fields + " " + source + " ORDER BY " + order + " LIMIT ? OFFSET ?",
                DataClassRowMapper.newInstance(type), args.toArray());
        return new Page<>(rows, total, page, size);
    }
}
