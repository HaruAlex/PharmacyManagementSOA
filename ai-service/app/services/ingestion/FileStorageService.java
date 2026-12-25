package services.ingestion;

import com.typesafe.config.Config;
import utils.AiApiException;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Kiểm định dung lượng/định dạng (extension + magic bytes), tính SHA-256
 * và lưu trữ tệp an toàn theo UUID chống path traversal.
 */
@Singleton
public class FileStorageService {
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("md", "pdf", "docx");
    private final Path storageDir;
    private final long maxBytes;

    @Inject
    public FileStorageService(Config config) {
        this(
                Paths.get(config.hasPath("ai.storage.dir") ? config.getString("ai.storage.dir") : "./data/ai-knowledge"),
                config.hasPath("ai.upload.max-mb") ? config.getLong("ai.upload.max-mb") : 10L);
    }

    public FileStorageService(Path storageDir, long maxMb) {
        this.storageDir = storageDir.toAbsolutePath().normalize();
        this.maxBytes = Math.max(1L, maxMb) * 1024L * 1024L;
    }

    public StoredFile validateAndStore(String originalFileName, Path tempFile) {
        byte[] bytes;
        try {
            long size = Files.size(tempFile);
            if (size <= 0) {
                throw new AiApiException(422, "EXTRACTION_FAILED", "Tệp tài liệu rỗng");
            }
            if (size > maxBytes) {
                throw new AiApiException(413, "FILE_TOO_LARGE",
                        "Tệp tài liệu vượt quá giới hạn dung lượng " + (maxBytes / (1024 * 1024)) + " MB");
            }
            bytes = Files.readAllBytes(tempFile);
        } catch (IOException e) {
            throw new AiApiException(500, "STORAGE_ERROR", "Không thể đọc tệp tải lên", e);
        }
        return validateAndStore(originalFileName, bytes);
    }

    public StoredFile validateAndStore(String originalFileName, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new AiApiException(422, "EXTRACTION_FAILED", "Tệp tài liệu rỗng");
        }
        if (bytes.length > maxBytes) {
            throw new AiApiException(413, "FILE_TOO_LARGE",
                    "Tệp tài liệu vượt quá giới hạn dung lượng " + (maxBytes / (1024 * 1024)) + " MB");
        }

        String safeName = sanitizeDisplayName(originalFileName);
        String ext = extractExtension(safeName);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new AiApiException(415, "UNSUPPORTED_FILE_TYPE",
                    "Chỉ hỗ trợ tài liệu định dạng MD, PDF hoặc DOCX");
        }
        String fileType = ext.toUpperCase(Locale.ROOT);
        validateMagicBytes(fileType, bytes);

        try {
            Files.createDirectories(storageDir);
            String storedName = UUID.randomUUID() + "." + ext;
            Path target = storageDir.resolve(storedName).normalize();
            if (!target.startsWith(storageDir)) {
                throw new AiApiException(400, "VALIDATION_ERROR", "Đường dẫn lưu trữ không hợp lệ");
            }
            Files.write(target, bytes);
            return new StoredFile(safeName, fileType, target.toString(), bytes.length, sha256(bytes));
        } catch (IOException e) {
            throw new AiApiException(500, "STORAGE_ERROR", "Không thể lưu tệp tài liệu", e);
        }
    }

    public Path resolveStoredPath(String storedFilePath) {
        Path path = Paths.get(storedFilePath).toAbsolutePath().normalize();
        if (!path.startsWith(storageDir)) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Đường dẫn tệp nằm ngoài thư mục lưu trữ");
        }
        return path;
    }

    public void deleteQuietly(String storedFilePath) {
        if (storedFilePath == null || storedFilePath.isBlank()) {
            return;
        }
        try {
            Path path = Paths.get(storedFilePath).toAbsolutePath().normalize();
            if (path.startsWith(storageDir)) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ignored) {
            // Bỏ qua lỗi xóa file vật lý khi bản ghi DB đã được xử lý
        }
    }

    public static String sha256(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private void validateMagicBytes(String fileType, byte[] bytes) {
        switch (fileType) {
            case "PDF" -> {
                boolean isPdf = bytes.length >= 5
                        && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-';
                if (!isPdf) {
                    throw new AiApiException(415, "UNSUPPORTED_FILE_TYPE",
                            "Nội dung tệp không phải PDF hợp lệ");
                }
            }
            case "DOCX" -> {
                boolean isZip = bytes.length >= 4
                        && bytes[0] == 'P' && bytes[1] == 'K'
                        && ((bytes[2] == 3 && bytes[3] == 4) || (bytes[2] == 5 && bytes[3] == 6));
                if (!isZip || !containsDocxEntry(bytes)) {
                    throw new AiApiException(415, "UNSUPPORTED_FILE_TYPE",
                            "Nội dung tệp không phải DOCX hợp lệ");
                }
            }
            case "MD" -> {
                for (byte b : bytes) {
                    if (b == 0) {
                        throw new AiApiException(415, "UNSUPPORTED_FILE_TYPE",
                                "Tệp Markdown không được chứa dữ liệu nhị phân");
                    }
                }
                try {
                    StandardCharsets.UTF_8.newDecoder()
                            .onMalformedInput(CodingErrorAction.REPORT)
                            .onUnmappableCharacter(CodingErrorAction.REPORT)
                            .decode(ByteBuffer.wrap(bytes));
                } catch (CharacterCodingException e) {
                    throw new AiApiException(415, "UNSUPPORTED_FILE_TYPE",
                            "Tệp Markdown phải được mã hóa UTF-8 hợp lệ", e);
                }
            }
            default -> throw new AiApiException(415, "UNSUPPORTED_FILE_TYPE",
                    "Định dạng tài liệu không được hỗ trợ");
        }
    }

    private boolean containsDocxEntry(byte[] bytes) {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("word/document.xml".equals(entry.getName())) {
                    return true;
                }
            }
            return false;
        } catch (IOException e) {
            return false;
        }
    }

    private String sanitizeDisplayName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Tên tệp không được để trống");
        }
        String base = fileName.replace('\\', '/');
        int idx = base.lastIndexOf('/');
        String clean = (idx >= 0 ? base.substring(idx + 1) : base).trim();
        if (clean.isEmpty() || clean.length() > 255) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Tên tệp không hợp lệ");
        }
        return clean;
    }

    private String extractExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public record StoredFile(
            String originalFileName,
            String fileType,
            String storedFilePath,
            long fileSizeBytes,
            String contentHash) {
    }
}
