package com.biovote.organization.service;

import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.util.TokenHashUtil;
import com.biovote.config.BioVoteProperties;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class DocumentStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg");

    private final Path storageRoot;
    private final long maxDocumentBytes;

    public DocumentStorageService(BioVoteProperties properties) {
        this.storageRoot = Paths.get(properties.getStorage().getOrgDocumentsDir()).toAbsolutePath().normalize();
        this.maxDocumentBytes = properties.getStorage().getMaxDocumentBytes();
    }

    public StoredDocumentResult store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException("Uploaded document file cannot be empty", "EMPTY_DOCUMENT");
        }
        if (file.getSize() > maxDocumentBytes) {
            throw new BusinessRuleException(
                    "Document exceeds maximum allowed size of " + (maxDocumentBytes / (1024 * 1024)) + " MB",
                    "FILE_TOO_LARGE"
            );
        }

        String originalName = sanitizeFilename(file.getOriginalFilename());
        String ext = extractExtension(originalName);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessRuleException(
                    "Unsupported file extension. Allowed formats: PDF, PNG, JPG, JPEG",
                    "INVALID_FILE_EXTENSION"
            );
        }

        byte[] header = new byte[8];
        int headerRead;
        try (InputStream is = file.getInputStream()) {
            headerRead = is.read(header);
        } catch (IOException ex) {
            throw new BusinessRuleException("Failed to read uploaded file", HttpStatus.BAD_REQUEST, "FILE_READ_ERROR");
        }

        String detectedMimeType = detectAndVerifyContentType(ext, header, headerRead);
        String storedFilename = UUID.randomUUID() + "." + ext;

        try {
            Files.createDirectories(storageRoot);
            Path destination = storageRoot.resolve(storedFilename).normalize();
            if (!destination.startsWith(storageRoot)) {
                throw new BusinessRuleException("Invalid storage path", "INVALID_FILE_PATH");
            }
            try (InputStream is = file.getInputStream()) {
                Files.copy(is, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            String checksum = sha256(destination);
            return new StoredDocumentResult(originalName, storedFilename, detectedMimeType, file.getSize(), checksum);
        } catch (IOException ex) {
            throw new BusinessRuleException("Unable to store uploaded document securely",
                    HttpStatus.INTERNAL_SERVER_ERROR, "DOCUMENT_STORAGE_ERROR");
        }
    }

    public Resource loadAsResource(String storedFilename) {
        Path file = storageRoot.resolve(storedFilename).normalize();
        if (!file.startsWith(storageRoot) || !Files.exists(file)) {
            throw new ResourceNotFoundException("Supporting document file not found");
        }
        try {
            return new UrlResource(file.toUri());
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("Supporting document file not accessible");
        }
    }

    private String detectAndVerifyContentType(String ext, byte[] header, int len) {
        if (len >= 4 && header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F') {
            if (!"pdf".equals(ext)) {
                throw new BusinessRuleException("File content is PDF but extension does not match", "FILE_CONTENT_MISMATCH");
            }
            return "application/pdf";
        }
        if (len >= 8 && (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G') {
            if (!"png".equals(ext)) {
                throw new BusinessRuleException("File content is PNG but extension does not match", "FILE_CONTENT_MISMATCH");
            }
            return "image/png";
        }
        if (len >= 3 && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
            if (!"jpg".equals(ext) && !"jpeg".equals(ext)) {
                throw new BusinessRuleException("File content is JPEG but extension does not match", "FILE_CONTENT_MISMATCH");
            }
            return "image/jpeg";
        }
        throw new BusinessRuleException(
                "Invalid file signature. Only authentic PDF, PNG, or JPEG documents are accepted.",
                "INVALID_FILE_SIGNATURE"
        );
    }

    private String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) {
            return "document";
        }
        String base = Paths.get(raw).getFileName().toString();
        return base.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private String extractExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) {
            return "";
        }
        return filename.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    private String sha256(Path file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = Files.readAllBytes(file);
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            return TokenHashUtil.sha256Hex(file.getFileName().toString());
        }
    }

    public record StoredDocumentResult(
            String originalFilename,
            String storedFilename,
            String contentType,
            long fileSize,
            String sha256Checksum
    ) {
    }
}
