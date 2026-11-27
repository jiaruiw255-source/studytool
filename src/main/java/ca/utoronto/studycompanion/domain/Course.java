package ca.utoronto.studycompanion.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "courses")
public class Course {
    @Id
    private UUID id;
    @Column(nullable = false, length = 180)
    private String title;
    @Column(length = 40)
    private String courseCode;
    @Column(length = 1200)
    private String description;
    @Column(nullable = false, length = 240)
    private String ownerId;
    @Column(nullable = false)
    private Instant createdAt;

    protected Course() { }

    public Course(String title, String courseCode, String description, String ownerId) {
        this.id = UUID.randomUUID();
        this.title = title;
        this.courseCode = courseCode;
        this.description = description;
        this.ownerId = ownerId;
    }

    @PrePersist
    void initialize() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public String getCourseCode() { return courseCode; }
    public String getDescription() { return description; }
    public String getOwnerId() { return ownerId; }
    public Instant getCreatedAt() { return createdAt; }

    public void updateDetails(String title, String courseCode, String description) {
        this.title = title;
        this.courseCode = courseCode;
        this.description = description;
    }
}
