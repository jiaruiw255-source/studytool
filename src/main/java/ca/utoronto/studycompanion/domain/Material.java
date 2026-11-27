package ca.utoronto.studycompanion.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "materials")
public class Material {
    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID courseId;
    @Column(nullable = false, length = 240)
    private String ownerId;
    @Column(nullable = false, length = 255)
    private String filename;
    @Column(nullable = false, length = 160)
    private String contentType;
    @Column(nullable = false)
    private long sizeBytes;
    @Column(nullable = false, length = 40)
    private String status;
    @Column(length = 1000)
    private String errorMessage;
    @Column(nullable = false, length = 80)
    private String storageKey;
    @Column(nullable = false)
    private Instant createdAt;

    protected Material() { }

    public Material(UUID courseId, String ownerId, String filename, String contentType, long sizeBytes,
                    String status, String storageKey) {
        this.id = UUID.randomUUID();
        this.courseId = courseId;
        this.ownerId = ownerId;
        this.filename = filename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.status = status;
        this.storageKey = storageKey;
    }

    @PrePersist
    void initialize() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public void setStatus(String status) { this.status = status; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public UUID getId() { return id; }
    public UUID getCourseId() { return courseId; }
    public String getOwnerId() { return ownerId; }
    public String getFilename() { return filename; }
    public String getContentType() { return contentType; }
    public long getSizeBytes() { return sizeBytes; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public String getStorageKey() { return storageKey; }
    public Instant getCreatedAt() { return createdAt; }
}
