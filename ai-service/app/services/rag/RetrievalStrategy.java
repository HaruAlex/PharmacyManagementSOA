package services.rag;

import models.Message;
import security.BranchContext;

import java.util.List;

/**
 * Chiến lược truy xuất ngữ cảnh mở rộng được cho Phase 2 (live service tool-calling).
 */
public interface RetrievalStrategy {
    List<RetrievedChunk> retrieve(String query, List<Message> recentHistory, BranchContext branchContext);
}
