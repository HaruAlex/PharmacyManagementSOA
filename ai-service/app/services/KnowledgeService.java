package services;

import models.KnowledgeDocument;
import models.KnowledgeFilter;
import models.PagedResult;
import repositories.KnowledgeRepository;
import services.ingestion.FileStorageService;
import services.ingestion.IndexingPipeline;
import utils.AiApiException;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Nghiệp vụ quản trị kho tri thức (chỉ AD được phép thao tác).
 */
@Singleton
public class KnowledgeService {
    public static final Set<String> VALID_CATEGORIES = Set.of(
            "AUTH", "CATALOG", "PURCHASE", "SALES", "INVENTORY", "REPORT", "GENERAL");
    public static final Set<String> VALID_ROLES = Set.of("AD", "WH", "SP");

    private final KnowledgeRepository repository;
    private final FileStorageService storageService;
    private final IndexingPipeline indexingPipeline;

    @Inject
    public KnowledgeService(
            KnowledgeRepository repository,
            FileStorageService storageService,
            IndexingPipeline indexingPipeline) {
        this.repository = repository;
        this.storageService = storageService;
        this.indexingPipeline = indexingPipeline;
    }

    public PagedResult<KnowledgeDocument> list(KnowledgeFilter filter) {
        return repository.list(filter);
    }

    public KnowledgeDocument get(int documentId) {
        return repository.findById(documentId)
                .orElseThrow(() -> new AiApiException(404, "DOCUMENT_NOT_FOUND", "Không tìm thấy tài liệu tri thức"));
    }

    public KnowledgeDocument createAndIndex(
            String title,
            String category,
            List<String> roles,
            Integer branchId,
            boolean active,
            String originalFileName,
            Path tempFile,
            int userId) {
        String cleanTitle = validateTitle(title);
        String cleanCategory = validateCategory(category);
        List<String> cleanRoles = validateRoles(roles);
        if (branchId != null && branchId < 1) {
            throw new AiApiException(400, "VALIDATION_ERROR", "branchId phải là số nguyên dương");
        }

        FileStorageService.StoredFile stored = storageService.validateAndStore(originalFileName, tempFile);
        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setTitle(cleanTitle);
        doc.setCategory(cleanCategory);
        doc.setSourceType("UPLOAD");
        doc.setFileType(stored.fileType());
        doc.setOriginalFileName(stored.originalFileName());
        doc.setStoredFilePath(stored.storedFilePath());
        doc.setFileSizeBytes(stored.fileSizeBytes());
        doc.setContentHash(stored.contentHash());
        doc.setBranchId(branchId);
        doc.setActive(active);
        doc.setIndexStatus("PENDING");
        doc.setCreatedBy(userId);

        KnowledgeDocument created = repository.create(doc, cleanRoles);
        try {
            return indexingPipeline.indexDocument(created.getDocumentId());
        } catch (AiApiException e) {
            // Giữ tài liệu đã lưu để AD có thể xem trạng thái FAILED và bấm Re-index sau khi xử lý lỗi file/API
            throw e;
        }
    }

    public KnowledgeDocument updateMetadata(
            int documentId,
            String title,
            String category,
            Integer branchId,
            Boolean active,
            List<String> roles,
            int userId) {
        KnowledgeDocument existing = get(documentId);
        String cleanTitle = title == null ? existing.getTitle() : validateTitle(title);
        String cleanCategory = category == null ? existing.getCategory() : validateCategory(category);
        List<String> cleanRoles = roles == null ? existing.getRoles() : validateRoles(roles);
        if (branchId != null && branchId < 1) {
            throw new AiApiException(400, "VALIDATION_ERROR", "branchId phải là số nguyên dương");
        }
        repository.updateMetadata(documentId, cleanTitle, cleanCategory, branchId, active, cleanRoles, userId);
        return get(documentId);
    }

    public KnowledgeDocument updateWithFile(
            int documentId,
            String title,
            String category,
            Integer branchId,
            Boolean active,
            List<String> roles,
            String originalFileName,
            Path tempFile,
            int userId) {
        KnowledgeDocument existing = get(documentId);
        String oldPath = existing.getStoredFilePath();

        String cleanTitle = title == null ? existing.getTitle() : validateTitle(title);
        String cleanCategory = category == null ? existing.getCategory() : validateCategory(category);
        List<String> cleanRoles = roles == null ? existing.getRoles() : validateRoles(roles);
        if (branchId != null && branchId < 1) {
            throw new AiApiException(400, "VALIDATION_ERROR", "branchId phải là số nguyên dương");
        }

        FileStorageService.StoredFile stored = storageService.validateAndStore(originalFileName, tempFile);
        repository.updateMetadata(documentId, cleanTitle, cleanCategory, branchId, active, cleanRoles, userId);
        repository.updateFileInfo(documentId, stored.fileType(), stored.originalFileName(),
                stored.storedFilePath(), stored.fileSizeBytes(), stored.contentHash(), userId);

        KnowledgeDocument reindexed = indexingPipeline.indexDocument(documentId);
        if (oldPath != null && !oldPath.equals(stored.storedFilePath())) {
            storageService.deleteQuietly(oldPath);
        }
        return reindexed;
    }

    public KnowledgeDocument toggleStatus(int documentId, boolean active, int userId) {
        boolean updated = repository.updateActive(documentId, active, userId);
        if (!updated) {
            throw new AiApiException(404, "DOCUMENT_NOT_FOUND", "Không tìm thấy tài liệu tri thức");
        }
        return get(documentId);
    }

    public KnowledgeDocument reindex(int documentId) {
        get(documentId);
        return indexingPipeline.indexDocument(documentId);
    }

    public void delete(int documentId) {
        KnowledgeDocument existing = get(documentId);
        repository.delete(documentId);
        storageService.deleteQuietly(existing.getStoredFilePath());
    }

    public static String validateTitle(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Tiêu đề tài liệu không được để trống");
        }
        String clean = title.trim();
        if (clean.length() > 200) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Tiêu đề tài liệu tối đa 200 ký tự");
        }
        return clean;
    }

    public static String validateCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Nhóm nghiệp vụ không được để trống");
        }
        String upper = category.trim().toUpperCase(Locale.ROOT);
        if (!VALID_CATEGORIES.contains(upper)) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Nhóm nghiệp vụ không hợp lệ: " + upper);
        }
        return upper;
    }

    public static List<String> validateRoles(List<String> roles) {
        if (roles == null || roles.isEmpty()) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Phải chọn ít nhất 1 vai trò được phép xem");
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String r : roles) {
            if (r == null || r.isBlank()) {
                continue;
            }
            for (String part : r.split(",")) {
                String code = part.trim().toUpperCase(Locale.ROOT);
                if (code.isEmpty()) {
                    continue;
                }
                if (!VALID_ROLES.contains(code)) {
                    throw new AiApiException(400, "VALIDATION_ERROR", "Vai trò không hợp lệ: " + code);
                }
                normalized.add(code);
            }
        }
        if (normalized.isEmpty()) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Phải chọn ít nhất 1 vai trò được phép xem");
        }
        return List.copyOf(normalized);
    }
}
