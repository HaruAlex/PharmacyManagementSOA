package services.chat;

import clients.ChatModelClient;
import clients.GeminiCircuitBreaker;
import clients.GeminiProviderException;
import models.Conversation;
import models.DocumentChunk;
import models.Message;
import org.junit.jupiter.api.Test;
import repositories.ConversationRepository;
import security.BranchContext;
import security.JwtIdentity;
import services.rag.RetrievalStrategy;
import services.rag.RetrievedChunk;
import utils.AiApiException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static play.test.Helpers.fakeRequest;

class ChatOrchestrationServiceTest {
    @Test
    void returnsGroundedReplyWithOnlyVerifiedCitationsAndHandlesClarificationNoInfoAndIsolation() {
        ConversationRepository repo = mock(ConversationRepository.class);
        RetrievalStrategy retrieval = mock(RetrievalStrategy.class);
        ChatModelClient llm = mock(ChatModelClient.class);

        Conversation conv = new Conversation();
        conv.setConversationId(50);
        conv.setUserId(10);
        conv.setTitle(ConversationRepository.DEFAULT_TITLE);

        when(repo.findOwned(50, 10)).thenReturn(Optional.of(conv));
        when(repo.findOwned(50, 99)).thenReturn(Optional.empty());
        when(repo.findRecentMessages(anyInt(), anyInt())).thenReturn(List.of());
        when(repo.saveTurn(anyInt(), any(Message.class), any(Message.class), anyString())).thenReturn("Bán thuốc RX?");

        DocumentChunk chunk = new DocumentChunk();
        chunk.setChunkId(28);
        chunk.setDocumentId(3);
        chunk.setDocumentTitle("SOP Bán hàng");
        chunk.setSectionTitle("3.2 Thuốc kê đơn RX");
        chunk.setContent("Bắt buộc gắn đơn thuốc hợp lệ.");
        when(retrieval.retrieve(anyString(), any(), any()))
                .thenReturn(List.of(new RetrievedChunk(chunk, 0.9, 0.8, 0.875)));

        // LLM trả thêm chunkId ảo 999 -> server phải lọc bỏ, chỉ giữ chunk 28
        when(llm.generate(anyString(), anyString()))
                .thenReturn(new ChatModelClient.ChatCompletionResult(
                        "{\"answerType\":\"GROUNDED\",\"content\":\"Bắt buộc gắn đơn thuốc.\",\"citedChunkIds\":[28,999]}",
                        120, 40));

        ChatOrchestrationService service = new ChatOrchestrationService(
                repo, retrieval, new IntentRouter(), new PromptBuilder(), llm, new UserRateLimiter(20, 200), 8, 2000);

        JwtIdentity sp = new JwtIdentity(10, "SP", List.of(1), 1);
        BranchContext spCtx = BranchContext.resolve(sp, fakeRequest().build());

        ChatOrchestrationService.SendMessageResult res = service.sendMessage(
                50, spCtx, "Bán thuốc RX cần gì?", "sales/pos.html", "req-1");
        assertThat(res.assistantMessage().getAnswerType()).isEqualTo("GROUNDED");
        assertThat(res.assistantMessage().getCitations()).hasSize(1);
        assertThat(res.assistantMessage().getCitations().get(0).chunkId()).isEqualTo(28);

        // Truy cập chéo phiên người khác -> 404
        JwtIdentity other = new JwtIdentity(99, "SP", List.of(1), 1);
        BranchContext otherCtx = BranchContext.resolve(other, fakeRequest().build());
        assertThatThrownBy(() -> service.getConversation(50, otherCtx.userId(), 0, 20))
                .isInstanceOf(AiApiException.class)
                .satisfies(ex -> assertThat(((AiApiException) ex).status()).isEqualTo(404));

        // Thiếu tài liệu -> NO_INFO không gọi LLM
        when(retrieval.retrieve(anyString(), any(), any())).thenReturn(List.of());
        ChatOrchestrationService.SendMessageResult noInfo = service.sendMessage(
                50, spCtx, "Quy trình chưa từng có trong hệ thống?", "sales/pos.html", "req-2");
        assertThat(noInfo.assistantMessage().getAnswerType()).isEqualTo("NO_INFO");

        // Câu mơ hồ -> CLARIFICATION từ LLM
        when(retrieval.retrieve(anyString(), any(), any()))
                .thenReturn(List.of(new RetrievedChunk(chunk, 0.7, 0.5, 0.65)));
        when(llm.generate(anyString(), anyString()))
                .thenReturn(new ChatModelClient.ChatCompletionResult(
                        "{\"answerType\":\"CLARIFICATION\",\"content\":\"Bạn muốn hỏi hủy hóa đơn hay hủy đơn thuốc?\",\"citedChunkIds\":[]}",
                        100, 30));
        ChatOrchestrationService.SendMessageResult clarify = service.sendMessage(
                50, spCtx, "Hủy phiếu làm sao?", "sales/pos.html", "req-3");
        assertThat(clarify.assistantMessage().getAnswerType()).isEqualTo("CLARIFICATION");
    }

    @Test
    void circuitBreakerOpensAfterFiveFailuresAndBlocksRequests() {
        GeminiCircuitBreaker breaker = new GeminiCircuitBreaker(5, 2, 30);
        for (int i = 0; i < 5; i++) {
            assertThat(breaker.allowRequest()).isTrue();
            breaker.recordFailure();
        }
        assertThat(breaker.currentState()).isEqualTo(GeminiCircuitBreaker.State.OPEN);
        assertThat(breaker.allowRequest()).isFalse();
        assertThat(new GeminiProviderException(503, "AI_SERVICE_UNAVAILABLE", "open").status()).isEqualTo(503);
    }
}
