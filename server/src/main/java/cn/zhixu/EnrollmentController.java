package cn.zhixu;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import static cn.zhixu.EnrollmentService.*;
import static cn.zhixu.RegistrarJdbc.Page;
import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
@RequestMapping("/api/enrollments")
class EnrollmentController {
    private final EnrollmentService enrollments;

    EnrollmentController(EnrollmentService enrollments) {
        this.enrollments = enrollments;
    }

    @GetMapping
    Page<Enrollment> list(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "15") int size,
                          @RequestParam(required = false) String q, @RequestParam(required = false) Long courseId,
                          @RequestParam(required = false) Long studentId) {
        return enrollments.list(page, size, q, courseId, studentId);
    }

    @PostMapping
    @ResponseStatus(NO_CONTENT)
    void register(@Valid @RequestBody Registration registration) {
        enrollments.register(registration);
    }

    @PutMapping("/scores")
    @ResponseStatus(NO_CONTENT)
    void updateScores(@Valid @RequestBody Scores scores) {
        enrollments.updateScores(scores);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(NO_CONTENT)
    void delete(@PathVariable long id, @RequestParam int version) {
        enrollments.delete(id, version);
    }
}
