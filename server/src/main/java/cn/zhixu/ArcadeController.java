package cn.zhixu;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.security.Principal;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/arcade/best")
class ArcadeController {
    private final JdbcTemplate jdbc;

    ArcadeController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    enum Game { orbit, memory, merge, snake, mines, stack, breakout, blocks }

    record Result(@NotNull Game game, @NotNull @Min(1) @Max(10000000) Integer score) {}

    @GetMapping
    Map<String, Integer> get(Principal player) {
        return jdbc.query("""
                SELECT game, score FROM arcade_best b JOIN accounts a ON a.id = b.account_id
                WHERE a.username = ?
                """, rs -> {
            var scores = new java.util.HashMap<String, Integer>();
            while (rs.next()) scores.put(rs.getString(1), rs.getInt(2));
            return scores;
        }, player.getName());
    }

    @PutMapping
    @Transactional
    Map<String, Integer> save(Principal player, @Valid @RequestBody Result result) {
        // A delayed submission from another tab must never lower the personal best.
        jdbc.update("""
                INSERT INTO arcade_best(account_id, game, score)
                VALUES ((SELECT id FROM accounts WHERE username = ?), ?, ?)
                ON DUPLICATE KEY UPDATE score = GREATEST(score, ?)
                """, player.getName(), result.game.name(), result.score, result.score);
        return get(player);
    }
}
