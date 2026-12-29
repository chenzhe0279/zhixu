package cn.zhixu;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import cn.zhixu.EarthGame.*;

@RestController
@RequestMapping("/api/earth")
class EarthController {
    private final RegistrarJdbc db;
    EarthController(RegistrarJdbc db) { this.db = db; }

    record Save(long id, String name, String home, String talent, String choices) {
        Run run() {
            return new Run(name,Home.valueOf(home),Talent.valueOf(talent),choices.chars().map(c -> c-'0').boxed().toList());
        }
    }
    record Saved(long id, Result game) {}

    private long owner(Principal principal) {
        return db.sql().queryForObject("SELECT id FROM accounts WHERE username=?",Long.class,principal.getName());
    }

    @PostMapping("/play")
    Result play(@Valid @RequestBody Run run) {
        return EarthGame.play(run);
    }

    @GetMapping("/saves")
    List<Save> saves(Principal principal) {
        return db.sql().query("""
                SELECT id,name,home,talent,choices FROM earth_lives WHERE account_id=?
                ORDER BY updated_at DESC,id DESC
                """, DataClassRowMapper.newInstance(Save.class),owner(principal));
    }

    private Save find(long account,long id,boolean lock) {
        var rows = db.sql().query("""
                SELECT id,name,home,talent,choices FROM earth_lives WHERE account_id=? AND id=?
                """+(lock?" FOR UPDATE":""),DataClassRowMapper.newInstance(Save.class),account,id);
        if(rows.isEmpty()) throw new BusinessException(404,"找不到这个存档");
        return rows.getFirst();
    }

    @GetMapping("/saves/{id}")
    Saved resume(Principal principal,@PathVariable long id) {
        return new Saved(id,EarthGame.play(find(owner(principal),id,false).run()));
    }

    @PostMapping("/saves")
    Saved create(Principal principal,@Valid @RequestBody Run run) {
        var result = EarthGame.play(run);
        var id = db.insert("""
                INSERT INTO earth_lives(account_id,name,home,talent,choices) VALUES (?,?,?,?,?)
                """,owner(principal),run.name(),run.home().name(),run.talent().name(),encode(run));
        return new Saved(id.id(),result);
    }

    private String encode(Run run) {
        var text = new StringBuilder();
        for (var choice : run.choices()) text.append(choice);
        return text.toString();
    }

    @PutMapping("/saves/{id}")
    @Transactional
    Saved advance(Principal principal,@PathVariable long id,@Valid @RequestBody Run run) {
        long account = owner(principal);
        var previous = find(account,id,true);
        var next = encode(run);
        if (!previous.name().equals(run.name()) || !previous.home().equals(run.home().name()) ||
                !previous.talent().equals(run.talent().name()) || !next.startsWith(previous.choices()) ||
                next.length()>previous.choices().length()+1)
            throw new BusinessException(409,"存档已改变，请重新读取后继续");
        var result = EarthGame.play(run);
        if (!next.equals(previous.choices()))
            db.sql().update("UPDATE earth_lives SET choices=? WHERE id=? AND account_id=?",next,id,account);
        return new Saved(id,result);
    }
}
