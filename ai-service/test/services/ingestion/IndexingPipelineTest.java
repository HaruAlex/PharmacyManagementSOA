package services.ingestion;

import clients.EmbeddingClient;
import clients.GeminiProviderException;
import models.KnowledgeDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import repositories.KnowledgeRepository;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IndexingPipelineTest {
    @TempDir
    Path tempDir;

    @Test
    void replacesChunksAtomicallyOnSuccessAndPreservesOldChunksOnEmbeddingFailure() {
        FileStorageService storage = new FileStorageService(tempDir, 10);
        FileStorageService.StoredFile stored = storage.validateAndStore(
                "sop.md", "# FEFO\nUu tien lo het han gan nhat.".getBytes(StandardCharsets.UTF_8));

        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setDocumentId(11);
        doc.setFileType("MD");
        doc.setStoredFilePath(stored.storedFilePath());

        KnowledgeRepository repo = mock(KnowledgeRepository.class);
        EmbeddingClient embedding = mock(EmbeddingClient.class);
        when(repo.findById(11)).thenReturn(Optional.of(doc));
        when(embedding.modelName()).thenReturn("text-embedding-004");
        when(embedding.embedBatch(anyList())).thenReturn(List.of(new float[]{0.1f, 0.2f, 0.3f}));

        IndexingPipeline pipeline = new IndexingPipeline(repo, storage, embedding);
        pipeline.indexDocument(11);
        verify(repo).replaceChunksAtomically(eq(11), anyList());

        KnowledgeRepository failRepo = mock(KnowledgeRepository.class);
        EmbeddingClient failEmbedding = mock(EmbeddingClient.class);
        when(failRepo.findById(11)).thenReturn(Optional.of(doc));
        when(failEmbedding.embedBatch(anyList()))
                .thenThrow(new GeminiProviderException(503, "AI_SERVICE_UNAVAILABLE", "Gemini down"));

        IndexingPipeline failPipeline = new IndexingPipeline(failRepo, storage, failEmbedding);
        assertThatThrownBy(() -> failPipeline.indexDocument(11))
                .isInstanceOf(GeminiProviderException.class);
        verify(failRepo, never()).replaceChunksAtomically(anyInt(), anyList());
        verify(failRepo).updateIndexStatus(eq(11), eq("FAILED"), eq(null), eq("Gemini down"), any());
    }
}
