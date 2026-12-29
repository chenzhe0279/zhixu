package cn.zhixu;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rpg")
@Transactional
class LifeRpgController {
    private final RegistrarJdbc db;
    private final PlannerController planner;
    LifeRpgController(RegistrarJdbc db, PlannerController planner) {
        this.db = db;
        this.planner = planner;
    }

    enum Category {
        事业("意志"), 财富("财商"), 健康("体魄"), 关系("魅力"),
        娱乐("创造"), 创造("创造"), 学习("智识"), 生活("意志");
        final String attribute;
        Category(String attribute) { this.attribute = attribute; }
    }

    record Hero(long id, String name, String vision) {}
    record Profile(@NotBlank @Size(max=24) String name, @NotNull @Size(max=240) String vision, boolean starter) {}
    record Title(@NotBlank @Size(max=80) String title) {}
    record Boss(long id, String title) {}
    record Stage(long id, long bossId, String title) {}
    record Task(long id, long stageId, String title, LocalDate dueDate, int priority, boolean done, int version,
                Category category, boolean important, boolean urgent) {}
    record Habit(long id, String title, LocalDate startDate, LocalDate archivedOn, Category category,
                 boolean checked, int days) {}
    record Link(long id, String title) {}
    record TaskInput(@NotNull @Positive Long stageId, @NotNull Category category,
                     @NotNull Boolean important, @NotNull Boolean urgent, @Size(max=120) String title,
                     LocalDate dueDate, @Positive Long plannerId, @Min(0) Integer version) {}
    record HabitInput(@NotNull Category category, @Size(max=60) String title, @Positive Long plannerId) {}
    record Review(LocalDate weekStart, String keepText, String improveText, String stopText, String startText) {}
    record Notes(@NotNull @Size(max=1000) String keepText, @NotNull @Size(max=1000) String improveText,
                 @NotNull @Size(max=1000) String stopText, @NotNull @Size(max=1000) String startText) {}
    record Board(LocalDate today, List<Hero> characters, Hero character, List<Boss> bosses, List<Stage> stages,
                 List<Task> tasks, List<Habit> habits, List<Link> availableTasks, List<Link> availableHabits,
                 List<Review> reviews, int xp, Map<String,Integer> attributes) {}

    private LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Shanghai")); }

    private long owner(Principal principal) {
        return db.sql().queryForObject("SELECT id FROM accounts WHERE username=?", Long.class, principal.getName());
    }

    private <T> List<T> list(Class<T> type, String sql, Object... args) {
        return db.sql().query(sql, DataClassRowMapper.newInstance(type), args);
    }

    private BusinessException missing() { return new BusinessException(404,"找不到该记录"); }

    private void requireHero(Principal principal, long id) {
        if (db.count("SELECT COUNT(*) FROM rpg_characters WHERE id=? AND account_id=?",id,owner(principal))==0)
            throw missing();
    }

    @GetMapping("/characters")
    List<Hero> characters(Principal principal) {
        return list(Hero.class,"SELECT id,name,vision FROM rpg_characters WHERE account_id=? ORDER BY id",owner(principal));
    }

    @PostMapping("/characters")
    RegistrarJdbc.Id create(Principal principal, @Valid @RequestBody Profile profile) {
        var hero = db.insert("INSERT INTO rpg_characters(account_id,name,vision) VALUES (?,?,?)",
                owner(principal),profile.name().strip(),profile.vision().strip());
        if (profile.starter()) {
            long bossId = boss(principal,hero.id(),new Title("建立学习节奏")).id();
            long stageId = stage(principal,bossId,new Title("第一周")).id();
            task(principal,new TaskInput(stageId,Category.学习,true,false,"整理一页笔记",null,null,null));
            task(principal,new TaskInput(stageId,Category.生活,false,true,"清理书桌",today(),null,null));
            habit(principal,hero.id(),new HabitInput(Category.健康,"出门散步十分钟",null));
        }
        return hero;
    }

    @PutMapping("/characters/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void edit(Principal principal, @PathVariable long id, @Valid @RequestBody Profile profile) {
        requireHero(principal,id);
        db.sql().update("UPDATE rpg_characters SET name=?,vision=? WHERE id=?",
                profile.name().strip(),profile.vision().strip(),id);
    }

    @GetMapping("/characters/{id}")
    @Transactional(readOnly=true)
    Board board(Principal principal, @PathVariable long id) {
        var characters = characters(principal);
        var hero = characters.stream().filter(c -> c.id()==id).findFirst().orElseThrow(this::missing);
        long account = owner(principal);
        var date = today();
        var bosses = list(Boss.class,"SELECT id,title FROM rpg_bosses WHERE character_id=? ORDER BY id",id);
        var stages = list(Stage.class,"""
                SELECT s.id,s.boss_id,s.title FROM rpg_stages s JOIN rpg_bosses b ON b.id=s.boss_id
                WHERE b.character_id=? ORDER BY s.id
                """,id);
        var tasks = list(Task.class,"""
                SELECT t.id,r.stage_id,t.title,t.due_date,t.priority,t.done,t.version,r.category,r.important,r.urgent
                FROM planner_tasks t JOIN rpg_tasks r ON r.task_id=t.id
                JOIN rpg_stages s ON s.id=r.stage_id JOIN rpg_bosses b ON s.boss_id=b.id
                WHERE b.character_id=? AND t.account_id=? ORDER BY t.done,t.due_date IS NULL,t.due_date,t.id DESC
                """,id,account);
        var habits = list(Habit.class,"""
                SELECT h.id,h.title,h.start_date,h.archived_on,r.category,
                       COUNT(CASE WHEN c.check_day=? THEN 1 END)>0 AS checked,COUNT(c.check_day) AS days
                FROM planner_habits h JOIN rpg_habits r ON h.id=r.habit_id
                LEFT JOIN planner_checks c ON c.habit_id=h.id
                WHERE r.character_id=? AND h.account_id=? GROUP BY h.id,r.category ORDER BY h.id
                """,date,id,account);
        var availableTasks = list(Link.class,"""
                SELECT t.id,t.title FROM planner_tasks t LEFT JOIN rpg_tasks r ON t.id=r.task_id
                WHERE t.account_id=? AND r.task_id IS NULL AND NOT t.done ORDER BY t.id DESC
                """,account);
        var availableHabits = list(Link.class,"""
                SELECT h.id,h.title FROM planner_habits h LEFT JOIN rpg_habits r ON h.id=r.habit_id
                WHERE h.account_id=? AND r.habit_id IS NULL AND h.archived_on IS NULL ORDER BY h.id DESC
                """,account);
        var reviews = list(Review.class,"""
                SELECT week_start,keep_text,improve_text,stop_text,start_text FROM rpg_reviews
                WHERE character_id=? ORDER BY week_start DESC
                """,id);
        var attributes = new LinkedHashMap<String,Integer>();
        for (String key : List.of("体魄","智识","魅力","创造","意志","财商")) attributes.put(key,0);
        int xp = 0;
        for (var task : tasks) {
            if (!task.done()) continue;
            xp += 20;
            attributes.merge(task.category().attribute,2,Integer::sum);
        }
        for (var habit : habits) {
            xp += habit.days()*5;
            attributes.merge(habit.category().attribute,habit.days(),Integer::sum);
        }
        return new Board(date,characters,hero,bosses,stages,tasks,habits,availableTasks,availableHabits,
                reviews,xp,attributes);
    }

    @PostMapping("/characters/{id}/bosses")
    RegistrarJdbc.Id boss(Principal principal, @PathVariable long id, @Valid @RequestBody Title input) {
        requireHero(principal,id);
        return db.insert("INSERT INTO rpg_bosses(character_id,title) VALUES (?,?)",id,input.title().strip());
    }

    @PostMapping("/bosses/{id}/stages")
    RegistrarJdbc.Id stage(Principal principal, @PathVariable long id, @Valid @RequestBody Title input) {
        if (db.count("""
                SELECT COUNT(*) FROM rpg_bosses b JOIN rpg_characters c ON b.character_id=c.id
                WHERE b.id=? AND c.account_id=?
                """,id,owner(principal))==0) throw missing();
        return db.insert("INSERT INTO rpg_stages(boss_id,title) VALUES (?,?)",id,input.title().strip());
    }

    private void requireStage(Principal principal,long id) {
        if (db.count("""
                SELECT COUNT(*) FROM rpg_stages s JOIN rpg_bosses b ON s.boss_id=b.id
                JOIN rpg_characters c ON b.character_id=c.id WHERE s.id=? AND c.account_id=?
                """,id,owner(principal))==0) throw missing();
    }

    private String title(String value) {
        if (value==null || value.isBlank()) throw new BusinessException(400,"请填写名称");
        return value.strip();
    }

    private PlannerController.TaskInput plannerTask(TaskInput input, boolean done) {
        return new PlannerController.TaskInput(title(input.title()),input.dueDate(),
                input.important()?3:input.urgent()?2:1,done,input.version());
    }

    @PostMapping("/tasks")
    RegistrarJdbc.Id task(Principal principal, @Valid @RequestBody TaskInput input) {
        requireStage(principal,input.stageId());
        long id;
        if (input.plannerId()==null) {
            id = planner.addTask(principal,plannerTask(input,false)).id();
        } else {
            id = input.plannerId();
            if (db.count("SELECT COUNT(*) FROM planner_tasks WHERE id=? AND account_id=? AND NOT done",
                    id,owner(principal))==0) throw missing();
        }
        db.sql().update("INSERT INTO rpg_tasks(task_id,stage_id,category,important,urgent) VALUES (?,?,?,?,?)",
                id,input.stageId(),input.category().name(),input.important(),input.urgent());
        return new RegistrarJdbc.Id(id);
    }

    @PutMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void editTask(Principal principal, @PathVariable long id, @Valid @RequestBody TaskInput input) {
        requireStage(principal,input.stageId());
        var rows = db.sql().queryForList("""
                SELECT t.done FROM planner_tasks t JOIN rpg_tasks r ON r.task_id=t.id
                JOIN rpg_stages s ON s.id=r.stage_id JOIN rpg_stages target ON target.id=?
                JOIN rpg_bosses b ON b.id=s.boss_id JOIN rpg_bosses dest ON dest.id=target.boss_id
                WHERE t.id=? AND t.account_id=? AND b.character_id=dest.character_id
                """,Boolean.class,input.stageId(),id,owner(principal));
        if (rows.isEmpty()) throw missing();
        planner.editTask(principal,id,plannerTask(input,rows.getFirst()));
        db.sql().update("UPDATE rpg_tasks SET stage_id=?,category=?,important=?,urgent=? WHERE task_id=?",
                input.stageId(),input.category().name(),input.important(),input.urgent(),id);
    }

    @PostMapping("/characters/{id}/habits")
    RegistrarJdbc.Id habit(Principal principal, @PathVariable long id, @Valid @RequestBody HabitInput input) {
        requireHero(principal,id);
        long habitId;
        if (input.plannerId()==null) {
            habitId = planner.addHabit(principal,new PlannerController.HabitInput(title(input.title()),today())).id();
        } else {
            habitId = input.plannerId();
            if (db.count("SELECT COUNT(*) FROM planner_habits WHERE id=? AND account_id=? AND archived_on IS NULL",
                    habitId,owner(principal))==0) throw missing();
        }
        db.sql().update("INSERT INTO rpg_habits(habit_id,character_id,category) VALUES (?,?,?)",
                habitId,id,input.category().name());
        return new RegistrarJdbc.Id(habitId);
    }

    @PutMapping("/characters/{id}/reviews/{week}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void review(Principal principal, @PathVariable long id, @PathVariable LocalDate week,
                @Valid @RequestBody Notes notes) {
        requireHero(principal,id);
        if (week.getDayOfWeek()!=DayOfWeek.MONDAY || week.isAfter(today()) || week.getYear()<1900)
            throw new BusinessException(400,"请选择本周或更早的周一");
        if (List.of(notes.keepText(),notes.improveText(),notes.stopText(),notes.startText())
                .stream().allMatch(String::isBlank)) throw new BusinessException(400,"请至少填写一项复盘");
        db.sql().update("""
                INSERT INTO rpg_reviews(character_id,week_start,keep_text,improve_text,stop_text,start_text)
                VALUES (?,?,?,?,?,?) AS incoming
                ON DUPLICATE KEY UPDATE keep_text=incoming.keep_text,improve_text=incoming.improve_text,
                    stop_text=incoming.stop_text,start_text=incoming.start_text
                """,id,week,notes.keepText().strip(),notes.improveText().strip(),notes.stopText().strip(),notes.startText().strip());
    }
}
