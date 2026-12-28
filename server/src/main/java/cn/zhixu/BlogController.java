package cn.zhixu;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

import static cn.zhixu.BlogService.*;
import static cn.zhixu.RegistrarJdbc.Page;

@RestController
@RequestMapping("/api/blog")
class BlogController {
    private final BlogReader reader;
    private final BlogService service;

    BlogController(BlogReader reader, BlogService service) {
        this.reader = reader;
        this.service = service;
    }

    @GetMapping("/profile")
    BlogProfile profile() {
        return reader.profile();
    }

    @GetMapping("/posts")
    Page<BlogPost> posts(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "9") int size,
                         @RequestParam(required = false) String q, @RequestParam(required = false) String category,
                         @RequestParam(required = false) String tag, @RequestParam(defaultValue = "false") boolean archive) {
        return reader.published(page, size, q, category, tag, archive);
    }

    @GetMapping("/posts/{id}")
    BlogPost post(@PathVariable long id) {
        return reader.post(id);
    }

    @GetMapping("/catalog")
    BlogReader.Catalog catalog() {
        return reader.catalog();
    }

    @GetMapping("/admin/posts")
    Page<BlogPost> drafts(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "12") int size,
                          @RequestParam(required = false) String q, @RequestParam(required = false) String status) {
        return reader.drafts(page, size, q, status);
    }

    @GetMapping("/admin/posts/{id}")
    BlogPost draft(@PathVariable long id) {
        return reader.draft(id);
    }

    @PostMapping("/admin/posts")
    BlogPost create(@RequestBody BlogForm form, @RequestParam(defaultValue = "false") boolean publish,
                    Principal actor) {
        return service.create(form, publish, actor.getName());
    }

    @PutMapping("/admin/posts/{id}")
    BlogPost update(@PathVariable long id, @RequestBody BlogForm form,
                    @RequestParam(defaultValue = "false") boolean publish, Principal actor) {
        return service.update(id, form, publish, actor.getName());
    }

    @PostMapping("/admin/posts/{id}/withdraw")
    BlogPost withdraw(@PathVariable long id, @RequestParam int version, Principal actor) {
        return service.withdraw(id, version, actor.getName());
    }

    @DeleteMapping("/admin/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id, @RequestParam int version, Principal actor) {
        service.delete(id, version, actor.getName());
    }

    @PutMapping("/admin/profile")
    BlogProfile updateProfile(@RequestBody BlogProfile profile, Principal actor) {
        return service.saveProfile(profile, actor.getName());
    }
}
