package ca.utoronto.studycompanion.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ca.utoronto.studycompanion.domain.StudyArtifact;

public interface StudyArtifactRepository extends JpaRepository<StudyArtifact, UUID> {
    List<StudyArtifact> findAllByCourseIdAndOwnerIdOrderByCreatedAtDesc(UUID courseId, String ownerId);
    void deleteAllByCourseIdAndOwnerId(UUID courseId, String ownerId);
}
