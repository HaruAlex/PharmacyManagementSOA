package services.rag;

import clients.EmbeddingClient;
import com.typesafe.config.Config;
import models.DocumentChunk;
import models.Message;
import repositories.KnowledgeRepository;
import security.BranchContext;
import services.ingestion.VietnameseTextNormalizer;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Truy xuất Hybrid RAG (0.75 * Cosine Similarity + 0.25 * Keyword Score)
 * trên tập chunks đã pre-filter cứng theo vai trò và chi nhánh trong SQL Server.
 */
@Singleton
public class HybridRagRetrievalStrategy implements RetrievalStrategy {
    private static final double COSINE_WEIGHT = 0.75;
    private static final double KEYWORD_WEIGHT = 0.25;

    private final KnowledgeRepository knowledgeRepository;
    private final EmbeddingClient embeddingClient;
    private final double similarityThreshold;
    private final int topK;

    @Inject
    public HybridRagRetrievalStrategy(
            KnowledgeRepository knowledgeRepository,
            EmbeddingClient embeddingClient,
            Config config) {
        this(
                knowledgeRepository,
                embeddingClient,
                config.hasPath("ai.rag.similarity-threshold") ? config.getDouble("ai.rag.similarity-threshold") : 0.55,
                config.hasPath("ai.rag.top-k") ? config.getInt("ai.rag.top-k") : 6);
    }

    public HybridRagRetrievalStrategy(
            KnowledgeRepository knowledgeRepository,
            EmbeddingClient embeddingClient,
            double similarityThreshold,
            int topK) {
        this.knowledgeRepository = knowledgeRepository;
        this.embeddingClient = embeddingClient;
        this.similarityThreshold = similarityThreshold;
        this.topK = Math.max(1, topK);
    }

    @Override
    public List<RetrievedChunk> retrieve(String query, List<Message> recentHistory, BranchContext branchContext) {
        Integer branchScope = branchContext.readScope();
        String roleCode = branchContext.role();

        List<DocumentChunk> candidates = knowledgeRepository.findCandidateChunks(roleCode, branchScope);
        if (candidates.isEmpty()) {
            return List.of();
        }

        String searchText = buildSearchQuery(query, recentHistory);
        float[] queryVector = embeddingClient.embed(searchText);
        Set<String> queryTokens = VietnameseTextNormalizer.tokenize(searchText);

        List<RetrievedChunk> scored = new ArrayList<>(candidates.size());
        for (DocumentChunk chunk : candidates) {
            double cosine = 0.0;
            if (chunk.getEmbeddingVector() != null && chunk.getEmbeddingVector().length > 0) {
                cosine = VectorCodec.cosineSimilarity(queryVector, VectorCodec.decode(chunk.getEmbeddingVector()));
            }
            double keyword = keywordScore(queryTokens, chunk);
            double combined = COSINE_WEIGHT * Math.max(0.0, cosine) + KEYWORD_WEIGHT * keyword;
            scored.add(new RetrievedChunk(chunk, cosine, keyword, combined));
        }

        scored.sort(Comparator.comparingDouble(RetrievedChunk::combinedScore).reversed());
        List<RetrievedChunk> selected = new ArrayList<>();
        for (RetrievedChunk item : scored) {
            if (item.combinedScore() >= similarityThreshold) {
                selected.add(item);
                if (selected.size() >= topK) {
                    break;
                }
            }
        }
        return selected;
    }

    private String buildSearchQuery(String currentQuery, List<Message> recentHistory) {
        String trimmed = currentQuery == null ? "" : currentQuery.trim();
        if (recentHistory == null || recentHistory.isEmpty() || trimmed.length() > 100) {
            return trimmed;
        }
        // Với câu hỏi nối tiếp ngắn (VD: "Còn trường hợp nhận thiếu thì sao?"), ghép câu hỏi USER gần nhất.
        for (int i = recentHistory.size() - 1; i >= 0; i--) {
            Message msg = recentHistory.get(i);
            if ("USER".equals(msg.getSenderRole()) && msg.getContent() != null && !msg.getContent().isBlank()) {
                return msg.getContent().trim() + " " + trimmed;
            }
        }
        return trimmed;
    }

    private double keywordScore(Set<String> queryTokens, DocumentChunk chunk) {
        if (queryTokens.isEmpty()) {
            return 0.0;
        }
        String chunkKeywords = chunk.getNormalizedKeywords() == null
                ? VietnameseTextNormalizer.buildKeywords(chunk.getSectionTitle(), chunk.getContent())
                : chunk.getNormalizedKeywords();
        Set<String> chunkTokens = VietnameseTextNormalizer.tokenize(chunkKeywords);
        if (chunkTokens.isEmpty()) {
            return 0.0;
        }
        int matched = 0;
        for (String token : queryTokens) {
            if (chunkTokens.contains(token)) {
                matched++;
            }
        }
        return (double) matched / queryTokens.size();
    }
}
