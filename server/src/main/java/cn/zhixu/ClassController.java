package cn.zhixu;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.zhixu.ClassService.*;
import static cn.zhixu.RegistrarJdbc.*;
import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
@RequestMapping("/api/classes")
class ClassController {
    private final ClassService classes;

    ClassController(ClassService classes) {
        this.classes = classes;
    }

    @GetMapping
    Page<SchoolClass> list(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "15") int size,
                           @RequestParam(required = false) String q, @RequestParam(required = false) Integer grade) {
        return classes.list(page, size, q, grade);
    }

    @GetMapping("/grades")
    List<Integer> grades() {
        return classes.grades();
    }

    @GetMapping("/{id}")
    SchoolClass detail(@PathVariable long id) {
        return classes.detail(id);
    }

    @PostMapping
    Id create(@Valid @RequestBody Input input) {
        return classes.create(input);
    }

    @PutMapping("/{id}")
    Id update(@PathVariable long id, @Valid @RequestBody Input input) {
        return classes.update(id, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(NO_CONTENT)
    void delete(@PathVariable long id, @RequestParam int version) {
        classes.delete(id, version);
    }
}
