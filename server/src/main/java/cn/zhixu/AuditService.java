package cn.zhixu;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AuditService {
    private final JdbcTemplate jdbc;

    AuditService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional
    public void record(String action, String detail) {
        event(SecurityContextHolder.getContext().getAuthentication().getName(), action, detail);
        jdbc.update("UPDATE registry_state SET revision=revision+1 WHERE id=1");
    }

    public void event(String actor, String action, String detail) {
        jdbc.update("INSERT INTO audit_log(actor,action,detail) VALUES(?,?,?)", actor, action, detail);
    }
}
