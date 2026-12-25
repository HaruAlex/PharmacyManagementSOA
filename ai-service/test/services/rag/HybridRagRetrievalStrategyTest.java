package services.rag;

import clients.EmbeddingClient;
import models.DocumentChunk;
import models.Message;
import org.junit.jupiter.api.Test;
import repositories.KnowledgeRepository;
import security.BranchContext;
import security.JwtIdentity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static play.test.Helpers.fakeRequest;

class HybridRagRetrievalStrategyTest {
    @Test
    void prefiltersByRoleAndBranchAndRanksByHybridScore() {
        KnowledgeRepository repo = mock(KnowledgeRepository.class);
        EmbeddingClient embedding = mock(EmbeddingClient.class);

        DocumentChunk matching = new DocumentChunk();
        matching.setChunkId(1);
        matching.setDocumentId(10);
        matching.setDocumentTitle("SOP Bán hàng");
        matching.setSectionTitle("FEFO");
        matching.setContent("Quy tắc FEFO xuất lô gần hết hạn trước.");
        matching.setNormalizedKeywords("quy tac fefo xuat lo gan het han");
        matching.setEmbeddingVector(VectorCodec.encode(new float[]{1f, 0f, 0f}));

        DocumentChunk irrelevant = new DocumentChunk();
        irrelevant.setChunkId(2);
        irrelevant.setDocumentId(11);
        irrelevant.setDocumentTitle("SOP Khác");
        irrelevant.setSectionTitle("Khác");
        irrelevant.setContent("Nội dung không liên quan.");
        irrelevant.setNormalizedKeywords("khac noi dung");
        irrelevant.setEmbeddingVector(VectorCodec.encode(new float[]{0f, 1f, 0f}));

        when(repo.findCandidateChunks("SP", 2)).thenReturn(List.of(irrelevant, matching));
        when(embedding.embed(anyString())).thenReturn(new float[]{1f, 0f, 0f});

        JwtIdentity sp = new JwtIdentity(9, "SP", List.of(2), 2);
        BranchContext ctx = BranchContext.resolve(sp, fakeRequest().build());

        HybridRagRetrievalStrategy strategy = new HybridRagRetrievalStrategy(repo, embedding, 0.55, 6);
        Message prev = new Message();
        prev.setSenderRole("USER");
        prev.setContent("Quy tắc FEFO");
        List<RetrievedChunk> results = strategy.retrieve("áp dụng thế nào?", List.of(prev), ctx);

        verify(repo).findCandidateChunks("SP", 2);
        assertThat(results).hasSize(1);
        assertThat(results.get(0).chunk().getChunkId()).isEqualTo(1);
        assertThat(results.get(0).combinedScore()).isGreaterThan(0.75);
    }
}
