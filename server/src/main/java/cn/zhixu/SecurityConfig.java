package cn.zhixu;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
class SecurityConfig {
    @Bean
    PasswordEncoder passwords() { return new BCryptPasswordEncoder(12); }

    static final class Principal extends User {
        final int version;
        Principal(String name, String hash, String role, boolean active, int version) {
            super(name, hash, active, true, true, true,
                    List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + role)));
            this.version = version;
        }
    }

    @Bean
    UserDetailsService accounts(JdbcTemplate jdbc) {
        return name -> jdbc.query("SELECT * FROM accounts WHERE username=?", (r,i) ->
                new Principal(r.getString("username"), r.getString("password_hash"), r.getString("access_role"),
                        r.getBoolean("enabled"), r.getInt("version")), name)
                .stream().findFirst().orElseThrow(() -> new UsernameNotFoundException("账号不存在"));
    }

    private static void error(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, JdbcTemplate jdbc, AuditService audit, BlogAccess blogAccess) throws Exception {
        return http
            .requestCache(cache -> cache.disable())
            .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives(
                "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'"))
                .addHeaderWriter((request, response) -> {
                    if (request.getServletPath().matches("/assets/java-judge-[A-Za-z0-9_-]+\\.js"))
                        response.setHeader("Content-Security-Policy", "default-src 'none'; script-src 'self' 'unsafe-eval'; connect-src 'self'");
                    if (request.getServletPath().matches("/assets/judge-[A-Za-z0-9_-]+\\.js"))
                        response.setHeader("Content-Security-Policy", "default-src 'self'; script-src 'self' 'wasm-unsafe-eval'");
                }))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/index.html", "/assets/**", "/favicon.svg", "/campus.svg", "/error",
                        "/actuator/health", "/api/csrf", "/api/login").permitAll()
                .requestMatchers(HttpMethod.GET, "/space.svg", "/covers/**", "/quotes/*.webp", "/practice-runtime/**", "/campus", "/campus/", "/blog", "/blog/**", "/apps/**",
                        "/api/session", "/api/quotes/daily", "/api/fortune/*", "/api/blog/posts", "/api/blog/posts/{id}", "/api/blog/profile", "/api/blog/catalog").permitAll()
                .requestMatchers("/api/blog/admin/**").access((principal, req) ->
                        new AuthorizationDecision(blogAccess.isOwner(principal.get())))
                .requestMatchers("/api/blog/**").denyAll()
                .requestMatchers("/api/accounts/**", "/api/audit/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/earth/play").permitAll()
                .requestMatchers("/api/planner/**", "/api/rpg/**", "/api/earth/**", "/api/practice/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/password", "/api/arcade/best").authenticated()
                .requestMatchers("/api/enrollments/**").hasAnyRole("ADMIN","STAFF")
                .requestMatchers("/api/**").hasRole("ADMIN")
                .anyRequest().denyAll())
            .exceptionHandling(h -> h
                .authenticationEntryPoint((q,r,e) -> error(r,401,"请重新登录"))
                .accessDeniedHandler((q,r,e) -> error(r,403,"操作未授权或会话已过期，请刷新后重试")))
            .formLogin(f -> f.loginProcessingUrl("/api/login")
                .successHandler((q,r,a) -> {
                    audit.event(a.getName(), "登录系统", "账号验证通过");
                    r.setStatus(204);
                })
                .failureHandler((q,r,e) -> error(r,401,"账号或密码有误，或账号已停用")))
            .logout(l -> l.logoutUrl("/api/logout").logoutSuccessHandler((q,r,a) -> r.setStatus(204)))
            .addFilterBefore(new SessionGuard(jdbc), UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    static final class SessionGuard extends OncePerRequestFilter {
        private final JdbcTemplate jdbc;
        private final LinkedHashMap<String,Window> attempts = new LinkedHashMap<>();
        private record Window(long until, int count) {}
        SessionGuard(JdbcTemplate jdbc) { this.jdbc = jdbc; }

        synchronized boolean limited(String key, long now) {
            var item = attempts.get(key);
            if (item == null || item.until <= now) {
                if (attempts.size() >= 10000) attempts.pollFirstEntry();
                item = new Window(now + 60000, 0);
            }
            attempts.put(key, new Window(item.until, item.count + 1));
            return item.count >= 12;
        }

        @Override protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws IOException, ServletException {
            if (req.getServletPath().equals("/api/login") && req.getMethod().equals("POST")
                    && limited(req.getRemoteAddr(), System.currentTimeMillis())) {
                error(res,429,"尝试次数过多，请一分钟后重试");
                return;
            }
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (req.getServletPath().startsWith("/api/") && auth != null && auth.getPrincipal() instanceof Principal p
                    && jdbc.queryForObject("SELECT COUNT(*) FROM accounts WHERE username=? AND enabled AND version=?",
                            Integer.class,p.getUsername(),p.version) == 0) {
                SecurityContextHolder.clearContext();
                if (req.getSession(false) != null) req.getSession(false).invalidate();
                error(res,401,"账号信息已变更，请重新登录");
                return;
            }
            chain.doFilter(req,res);
        }
    }
}
