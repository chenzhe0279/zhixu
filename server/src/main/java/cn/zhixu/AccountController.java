package cn.zhixu;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import static cn.zhixu.RegistrarJdbc.*;

@RestController
@RequestMapping("/api")
class AccountController {
    private final RegistrarJdbc db;
    private final PasswordEncoder passwords;
    private final AuditService audit;
    private final BlogAccess blogAccess;

    AccountController(RegistrarJdbc db, PasswordEncoder passwords, AuditService audit, BlogAccess blogAccess) {
        this.blogAccess = blogAccess;
        this.db = db;
        this.passwords = passwords;
        this.audit = audit;
    }

    record Account(long id, String username, String displayName, String role, boolean enabled, int version) {}
    record Log(long id, String actor, String action, String detail, LocalDateTime createdAt) {}
    record AccountForm(
        @NotNull @Pattern(regexp="[a-zA-Z][a-zA-Z0-9_]{2,31}",message="用户名应以字母开头，长度 3–32 位") String username,
        @NotBlank @Size(max=40) String displayName,
        @NotNull @Pattern(regexp="ADMIN|STAFF|VIEWER") String role,
        @NotNull Boolean enabled, String password, Integer version) {}
    record PasswordForm(@NotBlank @Size(max=72) String current, String password) {}
    record Export(@Positive int count, @Positive Long courseId) {}

    private static final String FIELDS = "id,username,display_name,access_role AS role,enabled,version";

    static String checked(String password) {
        if (password == null || password.isBlank() || password.length()<12
                || password.getBytes(StandardCharsets.UTF_8).length>72)
            throw new BusinessException(400,"密码至少 12 个字符，最多 72 字节");
        return password;
    }

    @GetMapping("/csrf")
    Map<String,String> csrf(CsrfToken csrf) { return Map.of("token",csrf.getToken()); }

    @GetMapping("/me")
    Account me(Principal principal) {
        return db.sql().queryForObject("SELECT " + FIELDS + " FROM accounts WHERE username=?",
                DataClassRowMapper.newInstance(Account.class), principal.getName());
    }

    @GetMapping("/accounts")
    Page<Account> accounts(@RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="15") int size,
                           @RequestParam(required=false) String q) {
        return db.page(Account.class,FIELDS,"FROM accounts",new Filter().search(q,"username","display_name"),
                "id",page,size);
    }

    @PostMapping("/accounts")
    @Transactional
    Id create(@Valid @RequestBody AccountForm input, Principal actor) {
        Id id = db.insert("INSERT INTO accounts(username,display_name,access_role,enabled,password_hash) VALUES (?,?,?,?,?)",
                input.username, input.displayName.strip(), input.role, input.enabled, passwords.encode(checked(input.password)));
        audit.event(actor.getName(),"新增账号",input.username + " · " + input.role);
        return id;
    }

    @PutMapping("/accounts/{id}")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable long id, @Valid @RequestBody AccountForm input, Principal actor) {
        var current = db.find(Account.class,"SELECT " + FIELDS + " FROM accounts WHERE id=? FOR UPDATE",id);
        verifyVersion(input.version,current.version);
        if (!current.username.equals(input.username)) throw new BusinessException(400,"用户名不能修改");
        if (actor.getName().equals(current.username)) throw new BusinessException(400,"不能编辑自己的账号，请使用修改密码功能");
        if (blogAccess.isOwnerName(current.username))
            throw new BusinessException(403,"其他管理员不能更改博客站长账号");
        var hash = input.password==null || input.password.isEmpty() ? null : passwords.encode(checked(input.password));
        db.sql().update("""
            UPDATE accounts SET display_name=?,access_role=?,enabled=?,password_hash=COALESCE(?,password_hash),
            version=version+1 WHERE id=?
            """,input.displayName.strip(),input.role,input.enabled,hash,id);
        audit.event(actor.getName(),"更新账号",input.username + " · " + input.role
                + (input.enabled ? " · 启用" : " · 停用") + (hash!=null ? " · 已重设密码" : ""));
    }

    @PutMapping("/password")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void password(@Valid @RequestBody PasswordForm form, Principal actor) {
        var hash = db.sql().queryForObject("SELECT password_hash FROM accounts WHERE username=? FOR UPDATE",
                String.class,actor.getName());
        if (!passwords.matches(form.current, hash)) throw new BusinessException(400,"原密码不正确");
        if (form.current.equals(form.password)) throw new BusinessException(400,"新密码不能与原密码相同");
        db.sql().update("UPDATE accounts SET password_hash=?,version=version+1 WHERE username=?",
                passwords.encode(checked(form.password)),actor.getName());
        audit.event(actor.getName(),"修改密码","原有会话已失效");
    }

    @GetMapping("/audit")
    Page<Log> audit(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="15") int size,
                    @RequestParam(required=false) String q) {
        return db.page(Log.class,"id,actor,action,detail,created_at","FROM audit_log",
                new Filter().search(q,"actor","action","detail"),"id DESC",page,size);
    }

    @PostMapping("/students/export-log")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void exportStudents(@Valid @RequestBody Export input, Principal actor) {
        audit.event(actor.getName(),"申请导出学生","共 " + input.count + " 条");
    }

    @PostMapping("/enrollments/export-log")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void exportGrades(@Valid @RequestBody Export input, Principal actor) {
        if(input.courseId==null) throw new BusinessException(400,"请选择课程");
        audit.event(actor.getName(),"申请导出成绩","课程 ID " + input.courseId + " · 共 " + input.count + " 条");
    }
}
