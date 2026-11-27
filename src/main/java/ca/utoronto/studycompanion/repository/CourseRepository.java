package ca.utoronto.studycompanion.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ca.utoronto.studycompanion.domain.Course;

public interface CourseRepository extends JpaRepository<Course, UUID> {
    List<Course> findAllByOwnerIdOrderByCreatedAtDesc(String ownerId);
    Optional<Course> findByIdAndOwnerId(UUID id, String ownerId);
}
