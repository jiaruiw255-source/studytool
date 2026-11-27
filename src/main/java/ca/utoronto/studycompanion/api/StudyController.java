package ca.utoronto.studycompanion.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ca.utoronto.studycompanion.domain.StudyArtifact;
import ca.utoronto.studycompanion.security.UserContext;
import ca.utoronto.studycompanion.service.StudyAssistantService;
import ca.utoronto.studycompanion.service.StudyAssistantService.Answer;

@RestController
@RequestMapping("/api/courses/{courseId}")
public class StudyController {
    public record AskRequest(@NotBlank @Size(max = 2000) String question) { }
    public record ArtifactRequest(@NotBlank String type) { }
    public record ArtifactResponse(UUID id, UUID courseId, String type, String title,
                                   String content, Instant createdAt) {
        static ArtifactResponse from(StudyArtifact artifact) {
            return new ArtifactResponse(artifact.getId(), artifact.getCourseId(), artifact.getType(),
                    artifact.getTitle(), artifact.getContent(), artifact.getCreatedAt());
        }
    }

    private final StudyAssistantService assistant;
    private final UserContext userContext;

    public StudyController(StudyAssistantService assistant, UserContext userContext) {
        this.assistant = assistant;
        this.userContext = userContext;
    }

    @PostMapping("/questions")
    public Answer ask(@PathVariable UUID courseId, @Valid @RequestBody AskRequest request) {
        return assistant.ask(courseId, userContext.currentUserId(), request.question().trim());
    }

    @GetMapping("/artifacts")
    public List<ArtifactResponse> listArtifacts(@PathVariable UUID courseId) {
        return assistant.listArtifacts(courseId, userContext.currentUserId()).stream()
                .map(ArtifactResponse::from).toList();
    }

    @PostMapping("/artifacts")
    @ResponseStatus(HttpStatus.CREATED)
    public ArtifactResponse createArtifact(@PathVariable UUID courseId, @Valid @RequestBody ArtifactRequest request) {
        return ArtifactResponse.from(assistant.createArtifact(courseId, userContext.currentUserId(), request.type()));
    }
}
