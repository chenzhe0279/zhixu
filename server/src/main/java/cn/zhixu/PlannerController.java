package cn.zhixu;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/planner")
@Transactional
class PlannerController {
    private final RegistrarJdbc db;
    PlannerController(RegistrarJdbc db) { this.db = db; }

    record Task(long id, String title, LocalDate dueDate, int priority, boolean done, int version) {}
    record TaskInput(@NotBlank @Size(max=120) String title, LocalDate dueDate,
                     @NotNull @Min(1) @Max(3) Integer priority, @NotNull Boolean done,
                     @Min(0) Integer version) {}
    record Habit(long id, String title, LocalDate startDate, LocalDate archivedOn, int streak) {}
    record HabitInput(@NotBlank @Size(max=60) String title, @NotNull LocalDate startDate) {}
    record CheckInput(@NotNull Boolean done) {}
    record Check(long habitId, LocalDate day) {}
    record Board(LocalDate today, int year, List<Task> tasks, List<Habit> habits,
                 List<Check> checks, List<Long> todayChecks) {}

    private LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Shanghai")); }

    private long owner(Principal principal) {
        return db.sql().queryForObject("SELECT id FROM accounts WHERE username=?", Long.class, principal.getName());
    }

    private void validateDate(LocalDate date) {
        if (date != null && (date.getYear() < 1900 || date.getYear() > 9999))
            throw new BusinessException(400, "日期超出可用范围");
    }

    @GetMapping
    @Transactional(readOnly = true)
    Board board(Principal principal, @RequestParam(required=false) Integer year) {
        var now = today();
        int selected = year == null ? now.getYear() : year;
        if (selected < 1900 || selected > now.getYear()) throw new BusinessException(400, "请选择有效年份");
        long account = owner(principal);
        var tasks = db.sql().query("""
                SELECT id,title,due_date,priority,done,version FROM planner_tasks WHERE account_id=?
                ORDER BY done, due_date IS NULL, due_date, priority DESC, id DESC
                """, DataClassRowMapper.newInstance(Task.class), account);
        // A streak can cross New Year. An unfinished day today does not end yesterday's streak.
        var habits = db.sql().query("""
                WITH ranked AS (
                    SELECT c.habit_id, c.check_day,
                           ROW_NUMBER() OVER (PARTITION BY c.habit_id ORDER BY c.check_day DESC) AS seq,
                           MAX(c.check_day) OVER (PARTITION BY c.habit_id) AS last_day
                    FROM planner_checks c JOIN planner_habits h ON h.id=c.habit_id
                    WHERE h.account_id=? AND h.archived_on IS NULL
                ), streaks AS (
                    SELECT habit_id, COUNT(*) AS streak FROM ranked
                    WHERE last_day>=? AND DATEDIFF(last_day,check_day)=seq-1 GROUP BY habit_id
                )
                SELECT h.id,h.title,h.start_date,h.archived_on,COALESCE(s.streak,0) AS streak
                FROM planner_habits h LEFT JOIN streaks s ON s.habit_id=h.id
                WHERE h.account_id=? ORDER BY h.id
                """, DataClassRowMapper.newInstance(Habit.class), account, now.minusDays(1), account);
        var checks = db.sql().query("""
                SELECT c.habit_id,c.check_day AS day FROM planner_checks c
                JOIN planner_habits h ON h.id=c.habit_id
                WHERE h.account_id=? AND c.check_day BETWEEN ? AND ? ORDER BY c.check_day
                """, DataClassRowMapper.newInstance(Check.class), account,
                LocalDate.of(selected,1,1), LocalDate.of(selected,12,31));
        var todayChecks = db.sql().queryForList("""
                SELECT c.habit_id FROM planner_checks c JOIN planner_habits h ON h.id=c.habit_id
                WHERE h.account_id=? AND c.check_day=?
                """,Long.class,account,now);
        return new Board(now,selected,tasks,habits,checks,todayChecks);
    }

    @PostMapping("/tasks")
    RegistrarJdbc.Id addTask(Principal principal, @Valid @RequestBody TaskInput input) {
        validateDate(input.dueDate());
        return db.insert("""
                INSERT INTO planner_tasks(account_id,title,due_date,priority,done) VALUES (?,?,?,?,?)
                """, owner(principal),input.title().strip(),input.dueDate(),input.priority(),input.done());
    }

    @PutMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void editTask(Principal principal, @PathVariable long id, @Valid @RequestBody TaskInput input) {
        validateDate(input.dueDate());
        long account = owner(principal);
        if (db.sql().update("""
                UPDATE planner_tasks SET title=?,due_date=?,priority=?,done=?,version=version+1
                WHERE id=? AND account_id=? AND version=?
                """, input.title().strip(),input.dueDate(),input.priority(),input.done(),id,account,input.version()) == 0) {
            if (db.count("SELECT COUNT(*) FROM planner_tasks WHERE id=? AND account_id=?",id,account)==0)
                throw missing();
            throw new BusinessException(409,"待办已更新，请刷新后重试");
        }
    }

    @DeleteMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeTask(Principal principal, @PathVariable long id, @RequestParam int version) {
        if (db.sql().update("DELETE FROM planner_tasks WHERE id=? AND account_id=? AND version=?",
                id,owner(principal),version)==0) throw missing();
    }

    private BusinessException missing() { return new BusinessException(404,"事项不存在或已变更"); }

    @PostMapping("/habits")
    RegistrarJdbc.Id addHabit(Principal principal, @Valid @RequestBody HabitInput input) {
        validateDate(input.startDate());
        if (input.startDate().isAfter(today())) throw new BusinessException(400,"开始日期不能晚于今天");
        return db.insert("INSERT INTO planner_habits(account_id,title,start_date) VALUES (?,?,?)",
                owner(principal),input.title().strip(),input.startDate());
    }

    private Habit lockHabit(Principal principal, long id) {
        return db.sql().query("""
                SELECT id,title,start_date,archived_on,0 AS streak FROM planner_habits
                WHERE id=? AND account_id=? FOR UPDATE
                """, DataClassRowMapper.newInstance(Habit.class), id,owner(principal))
                .stream().findFirst().orElseThrow(this::missing);
    }

    @PutMapping("/habits/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void rename(Principal principal, @PathVariable long id, @Valid @RequestBody HabitInput input) {
        var habit = lockHabit(principal,id);
        if (habit.archivedOn()!=null || !habit.startDate().equals(input.startDate())) throw missing();
        db.sql().update("UPDATE planner_habits SET title=? WHERE id=?",input.title().strip(),id);
    }

    @PutMapping("/habits/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void archive(Principal principal, @PathVariable long id, @Valid @RequestBody CheckInput input) {
        var habit = lockHabit(principal,id);
        if (input.done() == (habit.archivedOn()!=null)) return;
        db.sql().update("UPDATE planner_habits SET archived_on=? WHERE id=?",input.done()?today():null,id);
    }

    @PutMapping("/habits/{id}/checks/{day}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void check(Principal principal, @PathVariable long id, @PathVariable LocalDate day,
               @Valid @RequestBody CheckInput input) {
        var habit = lockHabit(principal,id);
        if (day.isBefore(habit.startDate()) || day.isAfter(today()) ||
                (habit.archivedOn()!=null && !day.isBefore(habit.archivedOn())))
            throw new BusinessException(400,"该日期不在打卡范围内");
        if (input.done()) {
            db.sql().update("""
                    INSERT INTO planner_checks(habit_id,check_day) VALUES (?,?)
                    ON DUPLICATE KEY UPDATE check_day=check_day
                    """, id,day);
        } else {
            db.sql().update("DELETE FROM planner_checks WHERE habit_id=? AND check_day=?",id,day);
        }
    }
}
