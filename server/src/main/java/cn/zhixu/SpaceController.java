package cn.zhixu;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/** Browser entry points share the packaged frontend, each API has its own authorization rules. */
@Controller
class SpaceController {
    private final BlogAccess access;
    private final AccountController accounts;

    SpaceController(BlogAccess access, AccountController accounts) {
        this.access = access;
        this.accounts = accounts;
    }

    @GetMapping({"/campus", "/campus/", "/blog", "/blog/", "/blog/archive", "/blog/about",
            "/blog/studio", "/blog/post/{id:[0-9]+}", "/apps/{name}", "/apps/{name}/**"})
    String entry() {
        return "forward:/index.html";
    }

    record Session(AccountController.Account user, boolean owner) {}

    @GetMapping("/api/session")
    @ResponseBody
    Session session(Authentication authentication) {
        if (authentication == null) return new Session(null, false);
        return new Session(accounts.me(authentication), access.isOwner(authentication));
    }
}

@Component
class BlogAccess {
    private final String owner;

    BlogAccess(@Value("${BLOG_OWNER:admin}") String owner) {
        this.owner = owner;
    }

    boolean isOwnerName(String name) {
        return owner.equals(name);
    }

    boolean isOwner(Authentication auth) {
        return auth != null && auth.isAuthenticated() && isOwnerName(auth.getName())
                && auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
