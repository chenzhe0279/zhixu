package cn.zhixu;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Private learning records. The browser runs the exercises and reports its own results. */
@RestController
@RequestMapping("/api/practice")
class PracticeController {
    private final RegistrarJdbc db;
    PracticeController(RegistrarJdbc db) { this.db = db; }

    enum Language { JavaScript, TypeScript, Python, Java }
    enum Verdict { accepted, wrong, timeout, error }
    record Progress(String problemId, boolean favorite, String notes, boolean solved) {}
    record Settings(@NotNull Boolean favorite, @NotNull @Size(max=4000) String notes) {}
    record Submission(@NotNull Language language, @NotBlank @Size(max=12000) String source,
                      @NotNull Verdict verdict, @NotNull @Min(0) Integer passed, @NotNull @Min(1) @Max(100) Integer total) {}
    record History(long id, String language, String source, String verdict, int passed, int total, LocalDateTime submittedAt) {}

    private long owner(Principal principal) {
        return db.sql().queryForObject("SELECT id FROM accounts WHERE username=?",Long.class,principal.getName());
    }

    private void validateId(String id) {
        if (!id.matches("[a-z][a-z0-9-]{0,39}")) throw new BusinessException(400,"题目编号无效");
    }

    @GetMapping
    List<Progress> progress(Principal principal) {
        return db.sql().query("""
                SELECT problem_id,favorite,notes,solved FROM practice_progress WHERE account_id=?
                """,DataClassRowMapper.newInstance(Progress.class),owner(principal));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void settings(Principal principal,@PathVariable String id,@Valid @RequestBody Settings data) {
        validateId(id);
        db.sql().update("""
                INSERT INTO practice_progress(account_id,problem_id,favorite,notes) VALUES (?,?,?,?) AS incoming
                ON DUPLICATE KEY UPDATE favorite=incoming.favorite,notes=incoming.notes
                """,owner(principal),id,data.favorite(),data.notes());
    }

    @GetMapping("/{id}/submissions")
    List<History> history(Principal principal,@PathVariable String id) {
        validateId(id);
        return db.sql().query("""
                SELECT id,language,source,verdict,passed,total,submitted_at FROM practice_submissions
                WHERE account_id=? AND problem_id=? ORDER BY id DESC LIMIT 20
                """,DataClassRowMapper.newInstance(History.class),owner(principal),id);
    }

    @PostMapping("/{id}/submissions")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void submit(Principal principal,@PathVariable String id,@Valid @RequestBody Submission input) {
        validateId(id);
        if (input.passed()>input.total() || (input.verdict()==Verdict.accepted)!=(input.passed().equals(input.total())))
            throw new BusinessException(400,"通过数量与结果不一致");
        long owner=owner(principal);
        db.sql().update("""
                INSERT INTO practice_progress(account_id,problem_id,solved) VALUES (?,?,?) AS incoming
                ON DUPLICATE KEY UPDATE solved=practice_progress.solved OR incoming.solved
                """,owner,id,input.verdict()==Verdict.accepted);
        db.sql().update("""
                INSERT INTO practice_submissions(account_id,problem_id,language,source,verdict,passed,total)
                VALUES (?,?,?,?,?,?,?)
                """,owner,id,input.language().name(),input.source(),input.verdict().name(),input.passed(),input.total());
        db.sql().update("""
                DELETE FROM practice_submissions WHERE account_id=? AND problem_id=? AND id < (
                    SELECT oldest FROM (SELECT id AS oldest FROM practice_submissions
                    WHERE account_id=? AND problem_id=? ORDER BY id DESC LIMIT 1 OFFSET 19) AS retained
                )
                """,owner,id,owner,id);
    }
}
