package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class LocalFileStorageService implements FileStorageService {

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024L * 1024L;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Map<String, Set<String>> ALLOWED_MIME_TYPES_BY_EXTENSION = Map.of(
            "jpg", Set.of("image/jpeg"),
            "jpeg", Set.of("image/jpeg"),
            "png", Set.of("image/png"),
            "webp", Set.of("image/webp")
    );

    private final Path uploadRoot;

    public LocalFileStorageService(@Value("${app.storage.upload-dir:./uploads/posters}") String uploadDir) {
        this.uploadRoot = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public String storePoster(Long entryId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Poster file must not be empty");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException("Poster file exceeds the 5 MB limit");
        }

        String extension = extractAndValidateExtension(file.getOriginalFilename());
        validateContentType(extension, file.getContentType());
        validateImageSignature(extension, file);

        String safeFilename = "poster-" + entryId + "-" + UUID.randomUUID() + "." + extension;
        try {
            Files.createDirectories(uploadRoot);
            Path targetPath = uploadRoot.resolve(safeFilename).normalize();
            if (!targetPath.startsWith(uploadRoot)) {
                throw new BadRequestException("Invalid target path for poster upload");
            }
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
            return "/uploads/posters/" + safeFilename;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store poster file", ex);
        }
    }

    private String extractAndValidateExtension(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new BadRequestException("Poster filename is missing");
        }
        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == originalFilename.length() - 1) {
            throw new BadRequestException("Poster file must have a supported extension (jpg, jpeg, png, webp)");
        }
        String extension = originalFilename.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Unsupported poster file extension: " + extension);
        }
        return extension;
    }

    private void validateContentType(String extension, String contentType) {
        if (contentType == null || contentType.isBlank()) {
            throw new BadRequestException("Poster content type is required");
        }
        String normalizedType = contentType.toLowerCase(Locale.ROOT).split(";")[0].trim();
        Set<String> allowedTypes = ALLOWED_MIME_TYPES_BY_EXTENSION.getOrDefault(extension, Set.of());
        if (!allowedTypes.contains(normalizedType)) {
            throw new BadRequestException("Unsupported poster MIME type '" + normalizedType + "' for ." + extension);
        }
    }

    private void validateImageSignature(String extension, MultipartFile file) {
        byte[] header = new byte[12];
        int bytesRead;
        try (InputStream inputStream = file.getInputStream()) {
            bytesRead = inputStream.readNBytes(header, 0, header.length);
        } catch (IOException ex) {
            throw new BadRequestException("Unable to read uploaded poster file");
        }

        boolean valid = switch (extension) {
            case "png" -> bytesRead >= 8
                    && (header[0] & 0xFF) == 0x89 && header[1] == 0x50
                    && header[2] == 0x4E && header[3] == 0x47
                    && header[4] == 0x0D && header[5] == 0x0A
                    && header[6] == 0x1A && header[7] == 0x0A;
            case "jpg", "jpeg" -> bytesRead >= 3
                    && (header[0] & 0xFF) == 0xFF
                    && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;
            case "webp" -> bytesRead >= 12
                    && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
            default -> false;
        };

        if (!valid) {
            throw new BadRequestException("Uploaded file content does not match a valid ." + extension + " image");
        }
    }
}
