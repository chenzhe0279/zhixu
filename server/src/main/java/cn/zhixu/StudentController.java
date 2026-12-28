package cn.zhixu;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import static cn.zhixu.RegistrarJdbc.*;
import static cn.zhixu.StudentService.*;
import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
@RequestMapping("/api/students")
class StudentController {
    private final StudentService students;

    StudentController(StudentService students) {
        this.students = students;
    }

    @GetMapping
    Page<Student> list(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "15") int size,
                       @RequestParam(required = false) String q, @RequestParam(required = false) Long classId,
                       @RequestParam(required = false) Integer grade, @RequestParam(required = false) String status,
                       HttpServletRequest request) {
        var result = students.list(page, size, q, classId, grade, status);
        if (request.isUserInRole("ADMIN")) return result;
        return new Page<>(result.items().stream().map(StudentController::withoutContact).toList(),
                result.total(), result.page(), result.size());
    }

    @GetMapping("/{id}")
    Student detail(@PathVariable long id, HttpServletRequest request) {
        var result = students.detail(id);
        return request.isUserInRole("ADMIN") ? result : withoutContact(result);
    }

    private static Student withoutContact(Student s) {
        return new Student(s.id(), s.studentNo(), s.name(), s.gender(), s.classId(), s.status(),
                null, null, s.version(), s.className(), s.major(), s.grade());
    }

    @PostMapping
    Id create(@Valid @RequestBody Input input) {
        return students.create(input);
    }

    @PostMapping("/import")
    @ResponseStatus(NO_CONTENT)
    void importStudents(@Valid @RequestBody Import batch) {
        students.importStudents(batch);
    }

    @PutMapping("/{id}")
    Id update(@PathVariable long id, @Valid @RequestBody Input input) {
        return students.update(id, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(NO_CONTENT)
    void delete(@PathVariable long id, @RequestParam int version) {
        students.delete(id, version);
    }
}
