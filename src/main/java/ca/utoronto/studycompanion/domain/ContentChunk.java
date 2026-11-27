package ca.utoronto.studycompanion.domain;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "content_chunks")
public class ContentChunk {
    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID courseId;
    @Column(nullable = false)
    private UUID materialId;
    @Column(nullable = false, length = 240)
    private String ownerId;
    @Column(nullable = false, length = 400)
    private String sourceLocation;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String text;

    protected ContentChunk() { }

    public ContentChunk(UUID courseId, UUID materialId, String ownerId, String sourceLocation, String text) {
        this.id = UUID.randomUUID();
        this.courseId = courseId;
        this.materialId = materialId;
        this.ownerId = ownerId;
        this.sourceLocation = sourceLocation;
        this.text = text;
    }

    public UUID getId() { return id; }
    public UUID getCourseId() { return courseId; }
    public UUID getMaterialId() { return materialId; }
    public String getOwnerId() { return ownerId; }
    public String getSourceLocation() { return sourceLocation; }
    public String getText() { return text; }
}
