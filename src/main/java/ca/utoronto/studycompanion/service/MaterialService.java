package ca.utoronto.studycompanion.service;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import ca.utoronto.studycompanion.domain.Material;
import ca.utoronto.studycompanion.repository.ContentChunkRepository;
import ca.utoronto.studycompanion.repository.MaterialRepository;

@Service
public class MaterialService {
    private static final Set<String> DOCUMENT_TYPES = Set.of("pdf", "ppt", "pptx", "docx", "txt", "md");
    private static final Set<String> MEDIA_TYPES = Set.of("mp3", "wav", "m4a", "aac", "flac", "ogg", "oga", "mp4", "mov", "webm", "mpeg", "m4v", "mkv", "avi", "mpga");
    private static final long MAX_UPLOAD_BYTES = 100L * 1024 * 1024;
    private final MaterialRepository materials;
    private final ContentChunkRepository chunks;
    private final CourseService courses;
    private final FileStorageService storage;
    private final MaterialProcessingService processor;

    public MaterialService(MaterialRepository materials, ContentChunkRepository chunks,
                           CourseService courses, FileStorageService storage,
                           MaterialProcessingService processor) {
        this.materials = materials;
        this.chunks = chunks;
        this.courses = courses;
        this.storage = storage;
        this.processor = processor;
    }

    public List<Material> list(UUID courseId, String ownerId) {
        courses.getOwned(courseId, ownerId);
        return materials.findAllByCourseIdAndOwnerIdOrderByCreatedAtDesc(courseId, ownerId);
    }

    public Material upload(UUID courseId, String ownerId, MultipartFile upload) {
        courses.getOwned(courseId, ownerId);
        if (upload.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a non-empty file.");
        if (upload.getSize() > MAX_UPLOAD_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Files must be 100 MB or smaller.");
        }
        String originalName = upload.getOriginalFilename() == null ? "course-material" : upload.getOriginalFilename();
        String filename = Paths.get(originalName.replace('\\', '/')).getFileName().toString();
        String extension = DocumentExtractor.extension(filename).toLowerCase(Locale.ROOT);
        boolean document = DOCUMENT_TYPES.contains(extension);
        boolean media = MEDIA_TYPES.contains(extension);
        if (!document && !media) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Supported files: PDF, PPT/PPTX, DOCX, TXT, Markdown, audio, and video.");
        }
        try {
            String key = storage.store(upload);
            String contentType = upload.getContentType() == null ? "application/octet-stream" : upload.getContentType();
            boolean process = document || processor.canTranscribe();
            String status = process ? "PROCESSING" : "AWAITING_TRANSCRIPTION_PROVIDER";
            Material saved = materials.save(new Material(courseId, ownerId, filename, contentType,
                    upload.getSize(), status, key));
            if (process) processor.process(saved.getId());
            return saved;
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store the uploaded file.");
        }
    }

    public Material retry(UUID materialId, String ownerId) {
        Material material = materials.findByIdAndOwnerId(materialId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Material not found."));
        if ("PROCESSING".equals(material.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This material is already processing.");
        }
        String extension = DocumentExtractor.extension(material.getFilename()).toLowerCase(Locale.ROOT);
        boolean supported = DOCUMENT_TYPES.contains(extension) || MEDIA_TYPES.contains(extension);
        if (!supported) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "This file cannot be processed.");
        boolean media = MEDIA_TYPES.contains(extension);
        if (media && !processor.canTranscribe()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Set AI_BASE_URL and AI_API_KEY to enable audio and video transcription.");
        }
        material.setStatus("PROCESSING"); material.setErrorMessage(null);
        Material saved = materials.save(material);
        processor.process(saved.getId());
        return saved;
    }

    @Transactional
    public void delete(UUID materialId, String ownerId) {
        Material material = materials.findByIdAndOwnerId(materialId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Material not found."));
        chunks.deleteAllByMaterialIdAndOwnerId(materialId, ownerId);
        materials.delete(material);
        try { storage.delete(material.getStorageKey()); }
        catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not remove the stored file.");
        }
    }
}
