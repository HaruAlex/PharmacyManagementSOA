package services.ingestion;

import clients.EmbeddingClient;
import com.typesafe.config.Config;
import models.KnowledgeDocument;
import play.Environment;
import play.Logger;
import repositories.KnowledgeRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Nạp idempotent 7 tài liệu SOP nền tảng khi khởi động service.
 * Nếu chưa cấu hình GEMINI_API_KEY, chỉ lưu metadata ở trạng thái PENDING (không làm lỗi startup).
 */
@Singleton
public class SeedKnowledgeLoader {
    private static final List<SeedEntry> SEEDS = List.of(
            new SeedEntry("SEED-01-GENERAL", "Tổng quan hệ thống và thuật ngữ nghiệp vụ", "GENERAL",
                    List.of("AD", "WH", "SP"), "seed-knowledge/01-general-glossary.md", "01-general-glossary.md"),
            new SeedEntry("SEED-02-AUTH", "Quy trình tài khoản, phân quyền RBAC và bảo mật", "AUTH",
                    List.of("AD"), "seed-knowledge/02-auth-rbac.md", "02-auth-rbac.md"),
            new SeedEntry("SEED-03-CATALOG", "Quy trình danh mục thuốc, giá bán và ngưỡng tồn tối thiểu", "CATALOG",
                    List.of("AD", "WH", "SP"), "seed-knowledge/03-catalog-drugs-prices.md", "03-catalog-drugs-prices.md"),
            new SeedEntry("SEED-04-PURCHASE", "Quy trình đặt hàng PO, nhập kho, trả hàng và công nợ NCC", "PURCHASE",
                    List.of("AD", "WH"), "seed-knowledge/04-purchase-orders-receipts.md", "04-purchase-orders-receipts.md"),
            new SeedEntry("SEED-05-SALES", "Quy trình bán hàng, FEFO, đơn thuốc và đổi trả khách hàng", "SALES",
                    List.of("AD", "SP"), "seed-knowledge/05-sales-fefo-prescriptions.md", "05-sales-fefo-prescriptions.md"),
            new SeedEntry("SEED-06-INVENTORY", "Quy trình quản lý tồn kho, chuyển kho, kiểm kê và cảnh báo", "INVENTORY",
                    List.of("AD", "WH"), "seed-knowledge/06-inventory-transfers-stocktakes.md", "06-inventory-transfers-stocktakes.md"),
            new SeedEntry("SEED-07-REPORT", "Hướng dẫn tra cứu và phân quyền báo cáo", "REPORT",
                    List.of("AD", "WH", "SP"), "seed-knowledge/07-reports-guide.md", "07-reports-guide.md")
    );

    private final KnowledgeRepository repository;
    private final FileStorageService storageService;
    private final IndexingPipeline indexingPipeline;
    private final EmbeddingClient embeddingClient;
    private final Environment environment;

    @Inject
    public SeedKnowledgeLoader(
            KnowledgeRepository repository,
            FileStorageService storageService,
            IndexingPipeline indexingPipeline,
            EmbeddingClient embeddingClient,
            Environment environment,
            Config config) {
        this.repository = repository;
        this.storageService = storageService;
        this.indexingPipeline = indexingPipeline;
        this.embeddingClient = embeddingClient;
        this.environment = environment;

        boolean enabled = !config.hasPath("ai.seed.enabled") || config.getBoolean("ai.seed.enabled");
        if (enabled && !environment.isTest()) {
            CompletableFuture.runAsync(this::loadAllSafely);
        }
    }

    public void loadAllSafely() {
        for (SeedEntry entry : SEEDS) {
            try {
                loadOne(entry);
            } catch (RuntimeException e) {
                Logger.warn("[SeedKnowledgeLoader] Bỏ qua lỗi seed " + entry.docCode() + ": " + e.getMessage());
            }
        }
    }

    public void loadOne(SeedEntry entry) {
        byte[] bytes = readResource(entry.resourcePath());
        if (bytes == null || bytes.length == 0) {
            Logger.warn("[SeedKnowledgeLoader] Không tìm thấy tài nguyên seed: " + entry.resourcePath());
            return;
        }
        String hash = FileStorageService.sha256(bytes);
        Optional<KnowledgeDocument> existingOpt = repository.findByDocCode(entry.docCode());

        KnowledgeDocument doc;
        boolean needIndex;
        if (existingOpt.isEmpty()) {
            FileStorageService.StoredFile stored = storageService.validateAndStore(entry.fileName(), bytes);
            KnowledgeDocument newDoc = new KnowledgeDocument();
            newDoc.setDocCode(entry.docCode());
            newDoc.setTitle(entry.title());
            newDoc.setCategory(entry.category());
            newDoc.setSourceType("SEED");
            newDoc.setFileType("MD");
            newDoc.setOriginalFileName(stored.originalFileName());
            newDoc.setStoredFilePath(stored.storedFilePath());
            newDoc.setFileSizeBytes(stored.fileSizeBytes());
            newDoc.setContentHash(hash);
            newDoc.setBranchId(null);
            newDoc.setActive(true);
            newDoc.setIndexStatus("PENDING");
            newDoc.setCreatedBy(0);
            doc = repository.create(newDoc, entry.roles());
            needIndex = true;
        } else {
            doc = existingOpt.get();
            if (!hash.equals(doc.getContentHash())) {
                String oldPath = doc.getStoredFilePath();
                FileStorageService.StoredFile stored = storageService.validateAndStore(entry.fileName(), bytes);
                repository.updateFileInfo(doc.getDocumentId(), "MD", stored.originalFileName(),
                        stored.storedFilePath(), stored.fileSizeBytes(), hash, 0);
                storageService.deleteQuietly(oldPath);
                needIndex = true;
            } else {
                needIndex = !"INDEXED".equals(doc.getIndexStatus());
            }
        }

        if (needIndex && embeddingClient.isConfigured()) {
            indexingPipeline.indexDocument(doc.getDocumentId());
            Logger.info("[SeedKnowledgeLoader] Indexed seed document: " + entry.docCode());
        } else if (needIndex) {
            Logger.info("[SeedKnowledgeLoader] Stored seed document as PENDING (chưa có GEMINI_API_KEY): " + entry.docCode());
        }
    }

    private byte[] readResource(String path) {
        try (InputStream in = environment.resourceAsStream(path)) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }

    public record SeedEntry(
            String docCode,
            String title,
            String category,
            List<String> roles,
            String resourcePath,
            String fileName) {
    }
}
