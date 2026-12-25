package services.rag;

import models.DocumentChunk;

public record RetrievedChunk(
        DocumentChunk chunk,
        double cosineScore,
        double keywordScore,
        double combinedScore) {
}
