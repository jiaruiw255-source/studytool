package ca.utoronto.studycompanion.service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ca.utoronto.studycompanion.domain.ContentChunk;
import ca.utoronto.studycompanion.domain.Material;
import ca.utoronto.studycompanion.repository.ContentChunkRepository;
import ca.utoronto.studycompanion.repository.MaterialRepository;

@Service
public class MaterialProcessingService {
    private static final int CHUNK_LIMIT = 1200;
    private final MaterialRepository materials;
    private final ContentChunkRepository chunks;
    private final FileStorageService storage;
    private final DocumentExtractor extractor;
    private final MediaTranscriptionService transcription;

    public MaterialProcessingService(MaterialRepository materials, ContentChunkRepository chunks,
                                     FileStorageService storage, DocumentExtractor extractor,
                                     MediaTranscriptionService transcription) {
        this.materials = materials;
        this.chunks = chunks;
        this.storage = storage;
        this.extractor = extractor;
        this.transcription = transcription;
    }

    public boolean canTranscribe() { return transcription.isConfigured(); }

    @Async
    @Transactional
    public void process(UUID materialId) {
        Material material = materials.findById(materialId).orElse(null);
        if (material == null) return;
        try {
            Path source = storage.resolve(material.getStorageKey());
            List<DocumentExtractor.Section> sections = isMedia(material.getFilename())
                    ? transcription.transcribe(source, material.getFilename())
                    : extractor.extract(source, material.getFilename());
            if (sections.isEmpty()) {
                throw new IOException("No selectable text was found. Scanned documents need OCR processing.");
            }
            List<ContentChunk> extracted = new ArrayList<>();
            for (DocumentExtractor.Section section : sections) {
                List<String> parts = split(section.text());
                for (int index = 0; index < parts.size(); index++) {
                    String location = parts.size() == 1 ? section.location()
                            : section.location() + ", part " + (index + 1);
                    extracted.add(new ContentChunk(material.getCourseId(), material.getId(),
                            material.getOwnerId(), location, parts.get(index)));
                }
            }
            chunks.deleteAllByMaterialIdAndOwnerId(material.getId(), material.getOwnerId());
            chunks.saveAll(extracted);
            material.setStatus("READY");
            material.setErrorMessage(null);
        } catch (Exception exception) {
            material.setStatus("FAILED");
            material.setErrorMessage(safeMessage(exception));
        }
    }

    private boolean isMedia(String filename) {
        return switch (DocumentExtractor.extension(filename)) {
            case "mp3", "wav", "m4a", "aac", "flac", "ogg", "oga", "mpga", "mp4", "mov", "webm", "mpeg", "m4v", "mkv", "avi" -> true;
            default -> false;
        };
    }

    private List<String> split(String text) {
        List<String> parts = new ArrayList<>();
        String remaining = text.trim();
        while (!remaining.isEmpty()) {
            int end = Math.min(CHUNK_LIMIT, remaining.length());
            if (end < remaining.length()) {
                int boundary = remaining.lastIndexOf(' ', end);
                if (boundary > CHUNK_LIMIT / 2) end = boundary;
            }
            parts.add(remaining.substring(0, end).trim());
            remaining = remaining.substring(end).trim();
        }
        return parts;
    }

    private String safeMessage(Exception exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) return "The file could not be processed.";
        return message.length() > 300 ? message.substring(0, 300) : message;
    }
}
