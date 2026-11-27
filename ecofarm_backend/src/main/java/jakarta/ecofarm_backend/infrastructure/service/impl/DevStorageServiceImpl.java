package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.annotation.PostConstruct;
import jakarta.ecofarm_backend.infrastructure.service.StorageService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.Part;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;


@ApplicationScoped
public class DevStorageServiceImpl implements StorageService {

    /**
     * Thư mục lưu file. Trong Docker/WildFly nên trỏ tới volume để không mất ảnh
     * khi container restart (xem deploy/docker-compose.yml).
     */
    @Inject
    @ConfigProperty(name = "nlu.eco.farm.storage.path", defaultValue = "/dev_uploads")
    String storagePathConfig;

    private Path storagePath;

    @PostConstruct
    void init() {
        this.storagePath = resolveStoragePath();
        try {
            Files.createDirectories(storagePath);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot initialize storage at " + storagePath, e);
        }
    }

    @Override
    public String upload(Part file) {
        if (file == null || file.getSize() == 0) {
            throw new IllegalArgumentException("File is empty");
        }

        try {
            String originalName = Paths.get(file.getSubmittedFileName())
                    .getFileName().toString();

            String extension = "";

            int dotIndex = originalName.lastIndexOf(".");
            if (dotIndex >= 0) {
                extension = originalName.substring(dotIndex);
            }

            String fileKey = UUID.randomUUID() + extension;

            Path target = resolve(fileKey);

            try (InputStream input = file.getInputStream()) {
                Files.copy(input, target);
            }

            return fileKey;

        } catch (IOException e) {
            throw new UncheckedIOException("Cannot upload file", e);
        }
    }

    @Override
    public void delete(String fileKey) {
        try {
            Files.deleteIfExists(resolve(fileKey));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot delete file", e);
        }
    }

    @Override
    public String getUrl(String fileKey) {
        return "/api/v1/event-attachments/files/" + fileKey;
    }

    @Override
    public InputStream open(String fileKey) {
        Path target = resolve(fileKey);
        if (!Files.isRegularFile(target)) {
            throw new UncheckedIOException(new java.io.FileNotFoundException(fileKey));
        }
        try {
            return Files.newInputStream(target);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read file " + fileKey, e);
        }
    }

    @Override
    public boolean exists(String fileKey) {
        return Files.isRegularFile(resolve(fileKey));
    }

    private Path resolve(String fileKey) {
        if (fileKey == null || fileKey.isBlank()) {
            throw new IllegalArgumentException("fileKey must not be blank");
        }
        Path target = storagePath.resolve(fileKey).normalize();
        if (!target.startsWith(storagePath)) {
            throw new SecurityException("Invalid file path");
        }
        return target;
    }

    private Path resolveStoragePath() {
        String configured = storagePathConfig;
        if (configured == null || configured.isBlank()) {
            configured = "/dev_uploads";
        }
        return Paths.get(configured).toAbsolutePath().normalize();
    }
}
