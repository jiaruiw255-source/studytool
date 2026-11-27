package ca.utoronto.studycompanion.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileStorageService {
    private final Path root;

    public FileStorageService(@Value("${app.storage-root:./data/uploads}") String root) throws IOException {
        this.root = Paths.get(root).toAbsolutePath().normalize();
        Files.createDirectories(this.root);
    }

    public String store(MultipartFile upload) throws IOException {
        String key = UUID.randomUUID().toString();
        Path target = resolve(key);
        try (var input = upload.getInputStream()) {
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return key;
    }

    public Path resolve(String key) {
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) throw new IllegalArgumentException("Invalid file key");
        return target;
    }

    public void delete(String key) throws IOException {
        Files.deleteIfExists(resolve(key));
    }
}
