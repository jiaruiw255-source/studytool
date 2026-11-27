package ca.utoronto.studycompanion.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ca.utoronto.studycompanion.domain.Course;
import ca.utoronto.studycompanion.security.UserContext;
import ca.utoronto.studycompanion.service.CourseService;

@RestController
@RequestMapping("/api/courses")
public class CourseController {
    public record CreateCourseRequest(@NotBlank @Size(max = 180) String title,
                                      @Size(max = 40) String courseCode,
                                      @Size(max = 1200) String description) { }
    public record CourseResponse(UUID id, String title, String courseCode, String description, Instant createdAt) {
        static CourseResponse from(Course course) {
            return new CourseResponse(course.getId(), course.getTitle(), course.getCourseCode(),
                    course.getDescription(), course.getCreatedAt());
        }
    }

    private final CourseService courses;
    private final UserContext userContext;

    public CourseController(CourseService courses, UserContext userContext) {
        this.courses = courses;
        this.userContext = userContext;
    }

    @GetMapping
    public List<CourseResponse> list() {
        return courses.list(userContext.currentUserId()).stream().map(CourseResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse create(@Valid @RequestBody CreateCourseRequest request) {
        return CourseResponse.from(courses.create(userContext.currentUserId(), request.title(),
                request.courseCode(), request.description()));
    }

    @PutMapping("/{courseId}")
    public CourseResponse update(@PathVariable UUID courseId, @Valid @RequestBody CreateCourseRequest request) {
        return CourseResponse.from(courses.update(courseId, userContext.currentUserId(), request.title(),
                request.courseCode(), request.description()));
    }

    @DeleteMapping("/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID courseId) {
        courses.delete(courseId, userContext.currentUserId());
    }
}
