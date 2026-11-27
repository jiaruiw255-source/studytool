package ca.utoronto.studycompanion.service;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ca.utoronto.studycompanion.domain.Course;
import ca.utoronto.studycompanion.domain.Material;
import ca.utoronto.studycompanion.repository.ContentChunkRepository;
import ca.utoronto.studycompanion.repository.CourseRepository;
import ca.utoronto.studycompanion.repository.MaterialRepository;
import ca.utoronto.studycompanion.repository.StudyArtifactRepository;

@Service
public class CourseService {
    private final CourseRepository courses;
    private final MaterialRepository materials;
    private final ContentChunkRepository chunks;
    private final StudyArtifactRepository artifacts;
    private final FileStorageService storage;

    public CourseService(CourseRepository courses, MaterialRepository materials,
                         ContentChunkRepository chunks, StudyArtifactRepository artifacts,
                         FileStorageService storage) {
        this.courses = courses;
        this.materials = materials;
        this.chunks = chunks;
        this.artifacts = artifacts;
        this.storage = storage;
    }

    public List<Course> list(String ownerId) {
        return courses.findAllByOwnerIdOrderByCreatedAtDesc(ownerId);
    }

    public Course create(String ownerId, String title, String courseCode, String description) {
        return courses.save(new Course(title.trim(), clean(courseCode), clean(description), ownerId));
    }

    public Course getOwned(UUID courseId, String ownerId) {
        return courses.findByIdAndOwnerId(courseId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found."));
    }

    @Transactional
    public Course update(UUID courseId, String ownerId, String title, String courseCode, String description) {
        Course course = getOwned(courseId, ownerId);
        course.updateDetails(title.trim(), clean(courseCode), clean(description));
        return courses.save(course);
    }

    @Transactional
    public void delete(UUID courseId, String ownerId) {
        Course course = getOwned(courseId, ownerId);
        for (Material material : materials.findAllByCourseIdAndOwnerId(courseId, ownerId)) {
            try { storage.delete(material.getStorageKey()); }
            catch (IOException exception) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Could not remove all course files. The course was not deleted.");
            }
        }
        chunks.deleteAllByCourseIdAndOwnerId(courseId, ownerId);
        materials.deleteAllByCourseIdAndOwnerId(courseId, ownerId);
        artifacts.deleteAllByCourseIdAndOwnerId(courseId, ownerId);
        courses.delete(course);
    }

    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
