package cn.zhixu;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.zhixu.CourseService.*;
import static cn.zhixu.RegistrarJdbc.*;
import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
@RequestMapping("/api/courses")
class CourseController {
    private final CourseService courses;

    CourseController(CourseService courses) {
        this.courses = courses;
    }

    @GetMapping
    Page<Course> list(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "15") int size,
                           @RequestParam(required = false) String q, @RequestParam(required = false) String term) {
        return courses.list(page, size, q, term);
    }

    @GetMapping("/terms")
    List<String> terms() {
        return courses.terms();
    }

    @GetMapping("/{id}")
    Course detail(@PathVariable long id) {
        return courses.detail(id);
    }

    @PostMapping
    Id create(@Valid @RequestBody Input input) {
        return courses.create(input);
    }

    @PutMapping("/{id}")
    Id update(@PathVariable long id, @Valid @RequestBody Input input) {
        return courses.update(id, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(NO_CONTENT)
    void delete(@PathVariable long id, @RequestParam int version) {
        courses.delete(id, version);
    }
}
