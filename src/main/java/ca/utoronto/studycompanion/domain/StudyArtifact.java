package ca.utoronto.studycompanion.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "study_artifacts")
public class StudyArtifact {
    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID courseId;
    @Column(nullable = false, length = 240)
    private String ownerId;
    @Column(nullable = false, length = 32)
    private String type;
    @Column(nullable = false, length = 180)
    private String title;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;
    @Column(nullable = false)
    private Instant createdAt;

    protected StudyArtifact() { }

    public StudyArtifact(UUID courseId, String ownerId, String type, String title, String content) {
        this.id = UUID.randomUUID();
        this.courseId = courseId;
        this.ownerId = ownerId;
        this.type = type;
        this.title = title;
        this.content = content;
    }

    @PrePersist
    void initialize() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getCourseId() { return courseId; }
    public String getOwnerId() { return ownerId; }
    public String getType() { return type; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; }
}
