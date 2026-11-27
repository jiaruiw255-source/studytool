package ca.utoronto.studycompanion.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ca.utoronto.studycompanion.domain.Material;

public interface MaterialRepository extends JpaRepository<Material, UUID> {
    List<Material> findAllByCourseIdAndOwnerIdOrderByCreatedAtDesc(UUID courseId, String ownerId);
    Optional<Material> findByIdAndOwnerId(UUID id, String ownerId);
    List<Material> findAllByCourseIdAndOwnerId(UUID courseId, String ownerId);
    void deleteAllByCourseIdAndOwnerId(UUID courseId, String ownerId);
}
