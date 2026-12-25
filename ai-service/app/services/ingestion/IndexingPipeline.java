package services.ingestion;

import clients.EmbeddingClient;
import models.DocumentChunk;
import models.KnowledgeDocument;
import play.Logger;
import repositories.KnowledgeRepository;
import services.rag.VectorCodec;
import utils.AiApiException;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.nio.file.Path;
import java.util.List;

/**
 * Đường ống Parse -> Chunk -> Embed -> Atomic Swap trong SQL Server.
 * Nếu lỗi ở bất kỳ bước nào khi Re-index, giữ nguyên chunks cũ và ghi LastError.
 */
@Singleton
public class IndexingPipeline {
    private final KnowledgeRepository repository;
    private final FileStorageService storageService;
    private final List<DocumentParser> parsers;
    private final TextChunker chunker;
    private final EmbeddingClient embeddingClient;

    @Inject
    public IndexingPipeline(
            KnowledgeRepository repository,
            FileStorageService storageService,
            EmbeddingClient embeddingClient) {
        this(
                repository,
                storageService,
                List.of(new MarkdownDocumentParser(), new PdfDocumentParser(), new DocxDocumentParser()),
                new TextChunker(),
                embeddingClient);
    }

    public IndexingPipeline(
            KnowledgeRepository repository,
            FileStorageService storageService,
            List<DocumentParser> parsers,
            TextChunker chunker,
            EmbeddingClient embeddingClient) {
        this.repository = repository;
        this.storageService = storageService;
        this.parsers = parsers;
        this.chunker = chunker;
        this.embeddingClient = embeddingClient;
    }

    public KnowledgeDocument indexDocument(int documentId) {
        KnowledgeDocument doc = repository.findById(documentId)
                .orElseThrow(() -> new AiApiException(404, "DOCUMENT_NOT_FOUND", "Không tìm thấy tài liệu tri thức"));

        repository.updateIndexStatus(documentId, "INDEXING", null, null, null);
        try {
            DocumentParser parser = parsers.stream()
                    .filter(p -> p.supports(doc.getFileType()))
                    .findFirst()
                    .orElseThrow(() -> new AiApiException(415, "UNSUPPORTED_FILE_TYPE",
                            "Không có bộ đọc hỗ trợ định dạng " + doc.getFileType()));

            Path filePath = storageService.resolveStoredPath(doc.getStoredFilePath());
            List<ParsedSection> sections = parser.parse(filePath);
            List<DocumentChunk> chunks = chunker.chunk(documentId, sections);
            if (chunks.isEmpty()) {
                throw new AiApiException(422, "EXTRACTION_FAILED", "Không trích xuất được đoạn văn bản nào từ tài liệu");
            }

            List<String> texts = chunks.stream()
                    .map(c -> (c.getSectionTitle() == null ? "" : c.getSectionTitle() + "\n") + c.getContent())
                    .toList();
            List<float[]> vectors = embeddingClient.embedBatch(texts);
            if (vectors.size() != chunks.size()) {
                throw new AiApiException(502, "AI_PROVIDER_ERROR", "Số vector embedding trả về không khớp số đoạn văn");
            }

            String model = embeddingClient.modelName();
            for (int i = 0; i < chunks.size(); i++) {
                float[] vec = vectors.get(i);
                chunks.get(i).setEmbeddingModel(model);
                chunks.get(i).setEmbeddingDim(vec.length);
                chunks.get(i).setEmbeddingVector(VectorCodec.encode(vec));
            }

            repository.replaceChunksAtomically(documentId, chunks);
            return repository.findById(documentId).orElse(doc);
        } catch (RuntimeException e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            Logger.warn("[IndexingPipeline] Index failed for documentId=" + documentId + ": " + message);
            repository.updateIndexStatus(documentId, "FAILED", null, message, null);
            throw e;
        }
    }
}
