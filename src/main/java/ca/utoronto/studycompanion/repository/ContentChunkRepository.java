package ca.utoronto.studycompanion.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ca.utoronto.studycompanion.domain.ContentChunk;

public interface ContentChunkRepository extends JpaRepository<ContentChunk, UUID> {
    List<ContentChunk> findAllByCourseIdAndOwnerId(UUID courseId, String ownerId);
    void deleteAllByMaterialIdAndOwnerId(UUID materialId, String ownerId);
    void deleteAllByCourseIdAndOwnerId(UUID courseId, String ownerId);
}
