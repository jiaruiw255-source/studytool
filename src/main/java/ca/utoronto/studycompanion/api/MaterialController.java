package ca.utoronto.studycompanion.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ca.utoronto.studycompanion.domain.Material;
import ca.utoronto.studycompanion.security.UserContext;
import ca.utoronto.studycompanion.service.MaterialService;

@RestController
@RequestMapping("/api")
public class MaterialController {
    public record MaterialResponse(UUID id, UUID courseId, String filename, String contentType,
                                   long sizeBytes, String status, String errorMessage, Instant createdAt) {
        static MaterialResponse from(Material material) {
            return new MaterialResponse(material.getId(), material.getCourseId(), material.getFilename(),
                    material.getContentType(), material.getSizeBytes(), material.getStatus(),
                    material.getErrorMessage(), material.getCreatedAt());
        }
    }

    private final MaterialService materials;
    private final UserContext userContext;

    public MaterialController(MaterialService materials, UserContext userContext) {
        this.materials = materials;
        this.userContext = userContext;
    }

    @GetMapping("/courses/{courseId}/materials")
    public List<MaterialResponse> list(@PathVariable UUID courseId) {
        return materials.list(courseId, userContext.currentUserId()).stream().map(MaterialResponse::from).toList();
    }

    @PostMapping(value = "/courses/{courseId}/materials", consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MaterialResponse upload(@PathVariable UUID courseId, @RequestParam("file") MultipartFile file) {
        return MaterialResponse.from(materials.upload(courseId, userContext.currentUserId(), file));
    }

    @DeleteMapping("/materials/{materialId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID materialId) {
        materials.delete(materialId, userContext.currentUserId());
    }

    @PostMapping("/materials/{materialId}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MaterialResponse retry(@PathVariable UUID materialId) {
        return MaterialResponse.from(materials.retry(materialId, userContext.currentUserId()));
    }
}
