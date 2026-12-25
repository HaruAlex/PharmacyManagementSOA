package services.chat;

import clients.ChatModelClient;
import com.typesafe.config.Config;
import models.AnswerType;
import models.Citation;
import models.Conversation;
import models.Message;
import models.PagedResult;
import play.Logger;
import repositories.ConversationRepository;
import security.BranchContext;
import services.rag.RetrievalStrategy;
import services.rag.RetrievedChunk;
import utils.AiApiException;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Điều phối toàn bộ luồng hỏi đáp Chatbot AI (FR-01 -> FR-04, NFR-01 -> NFR-05).
 */
@Singleton
public class ChatOrchestrationService {
    private final ConversationRepository conversationRepository;
    private final RetrievalStrategy retrievalStrategy;
    private final IntentRouter intentRouter;
    private final PromptBuilder promptBuilder;
    private final ChatModelClient chatModelClient;
    private final UserRateLimiter rateLimiter;
    private final int maxHistoryTurns;
    private final int maxQuestionChars;

    @Inject
    public ChatOrchestrationService(
            ConversationRepository conversationRepository,
            RetrievalStrategy retrievalStrategy,
            IntentRouter intentRouter,
            PromptBuilder promptBuilder,
            ChatModelClient chatModelClient,
            UserRateLimiter rateLimiter,
            Config config) {
        this(
                conversationRepository,
                retrievalStrategy,
                intentRouter,
                promptBuilder,
                chatModelClient,
                rateLimiter,
                config.hasPath("ai.chat.max-history-turns") ? config.getInt("ai.chat.max-history-turns") : 8,
                config.hasPath("ai.chat.max-question-chars") ? config.getInt("ai.chat.max-question-chars") : 2000);
    }

    public ChatOrchestrationService(
            ConversationRepository conversationRepository,
            RetrievalStrategy retrievalStrategy,
            IntentRouter intentRouter,
            PromptBuilder promptBuilder,
            ChatModelClient chatModelClient,
            UserRateLimiter rateLimiter,
            int maxHistoryTurns,
            int maxQuestionChars) {
        this.conversationRepository = conversationRepository;
        this.retrievalStrategy = retrievalStrategy;
        this.intentRouter = intentRouter;
        this.promptBuilder = promptBuilder;
        this.chatModelClient = chatModelClient;
        this.rateLimiter = rateLimiter;
        this.maxHistoryTurns = Math.max(1, Math.min(10, maxHistoryTurns));
        this.maxQuestionChars = Math.max(100, maxQuestionChars);
    }

    public PagedResult<Conversation> listConversations(int userId, String keyword, int page, int size) {
        return conversationRepository.listByUser(userId, keyword, page, size);
    }

    public Conversation createConversation(BranchContext branchContext, String title, String pageContext) {
        Integer branchId = branchContext.readScope();
        return conversationRepository.create(branchContext.userId(), branchContext.role(), branchId, title, pageContext);
    }

    public ConversationDetail getConversation(int conversationId, int userId, int page, int size) {
        Conversation conv = conversationRepository.findOwned(conversationId, userId)
                .orElseThrow(() -> new AiApiException(404, "CONVERSATION_NOT_FOUND", "Không tìm thấy phiên hội thoại"));
        PagedResult<Message> messages = conversationRepository.listMessages(conversationId, page, size);
        return new ConversationDetail(conv, messages);
    }

    public Conversation renameConversation(int conversationId, int userId, String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Tiêu đề phiên không được để trống");
        }
        if (title.trim().length() > 150) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Tiêu đề phiên tối đa 150 ký tự");
        }
        boolean updated = conversationRepository.updateTitle(conversationId, userId, title);
        if (!updated) {
            throw new AiApiException(404, "CONVERSATION_NOT_FOUND", "Không tìm thấy phiên hội thoại");
        }
        return conversationRepository.findOwned(conversationId, userId).orElseThrow();
    }

    public void deleteConversation(int conversationId, int userId) {
        boolean deleted = conversationRepository.deleteOwned(conversationId, userId);
        if (!deleted) {
            throw new AiApiException(404, "CONVERSATION_NOT_FOUND", "Không tìm thấy phiên hội thoại");
        }
    }

    public SendMessageResult sendMessage(
            int conversationId,
            BranchContext branchContext,
            String rawContent,
            String pageContext,
            String requestId) {
        long startNs = System.nanoTime();
        int userId = branchContext.userId();
        String role = branchContext.role();
        Integer branchId = branchContext.readScope();

        if (rawContent == null || rawContent.trim().isEmpty()) {
            throw new AiApiException(400, "VALIDATION_ERROR", "Nội dung câu hỏi không được để trống");
        }
        String content = rawContent.trim();
        if (content.length() > maxQuestionChars) {
            throw new AiApiException(400, "VALIDATION_ERROR",
                    "Nội dung câu hỏi tối đa " + maxQuestionChars + " ký tự");
        }

        // Cô lập phiên theo chủ sở hữu
        conversationRepository.findOwned(conversationId, userId)
                .orElseThrow(() -> new AiApiException(404, "CONVERSATION_NOT_FOUND", "Không tìm thấy phiên hội thoại"));

        rateLimiter.checkAndRecord(userId);

        List<Message> recentHistory = conversationRepository.findRecentMessages(conversationId, maxHistoryTurns * 2);
        IntentRouter.RouteDecision decision = intentRouter.classify(content, role);

        AnswerType answerType;
        String replyText;
        List<Citation> citations = List.of();
        int promptTokens = 0;
        int completionTokens = 0;

        if (decision.intent() != IntentRouter.Intent.KNOWLEDGE_QA) {
            answerType = decision.intent() == IntentRouter.Intent.FORBIDDEN_ROLE
                    ? AnswerType.FORBIDDEN_ROLE
                    : AnswerType.OUT_OF_SCOPE;
            replyText = decision.directReply();
        } else {
            List<RetrievedChunk> topChunks = retrievalStrategy.retrieve(content, recentHistory, branchContext);
            if (topChunks.isEmpty()) {
                answerType = AnswerType.NO_INFO;
                replyText = "Hiện hệ thống chưa tìm thấy tài liệu quy định chính thức nào trong phạm vi quyền hạn của bạn để trả lời chắc chắn câu hỏi này. Vui lòng liên hệ quản lý chi nhánh hoặc Quản trị viên (AD) để được xác nhận hoặc bổ sung tài liệu.";
            } else {
                String systemPrompt = promptBuilder.buildSystemInstruction(role, branchId);
                String userPrompt = promptBuilder.buildUserPrompt(content, recentHistory, topChunks);
                ChatModelClient.ChatCompletionResult llm = chatModelClient.generate(systemPrompt, userPrompt);
                promptTokens = llm.promptTokens();
                completionTokens = llm.completionTokens();

                StructuredAiReply parsed = promptBuilder.parseReply(llm.text());
                answerType = parsed.answerType();
                replyText = parsed.content();
                citations = resolveVerifiedCitations(parsed.citedChunkIds(), topChunks);
                if (answerType == AnswerType.GROUNDED && citations.isEmpty()) {
                    // Nếu mô hình đánh dấu GROUNDED nhưng thiếu chunk ID hợp lệ, gắn chunk có điểm cao nhất để giữ trích dẫn bắt buộc.
                    var best = topChunks.get(0).chunk();
                    citations = List.of(new Citation(best.getDocumentId(), best.getDocumentTitle(), best.getSectionTitle(), best.getChunkId()));
                }
            }
        }

        int latencyMs = (int) ((System.nanoTime() - startNs) / 1_000_000L);

        Message userMsg = new Message();
        userMsg.setConversationId(conversationId);
        userMsg.setSenderRole("USER");
        userMsg.setContent(content);
        userMsg.setPageContext(pageContext);
        userMsg.setBranchId(branchId);

        Message assistantMsg = new Message();
        assistantMsg.setConversationId(conversationId);
        assistantMsg.setSenderRole("ASSISTANT");
        assistantMsg.setContent(replyText);
        assistantMsg.setAnswerType(answerType.name());
        assistantMsg.setCitations(citations);
        assistantMsg.setPageContext(pageContext);
        assistantMsg.setBranchId(branchId);
        assistantMsg.setLatencyMs(latencyMs);
        assistantMsg.setPromptTokens(promptTokens);
        assistantMsg.setCompletionTokens(completionTokens);

        String conversationTitle = conversationRepository.saveTurn(conversationId, userMsg, assistantMsg, content);

        Logger.info("[" + requestId + "] AI chat completed: userId=" + userId
                + " role=" + role + " branchId=" + branchId
                + " answerType=" + answerType + " latencyMs=" + latencyMs
                + " promptTokens=" + promptTokens + " completionTokens=" + completionTokens);

        return new SendMessageResult(userMsg, assistantMsg, conversationTitle);
    }

    /**
     * Chỉ giữ lại trích dẫn nằm trong danh sách top-K chunks đã cung cấp cho Gemini (triệt tiêu trích dẫn ảo).
     */
    private List<Citation> resolveVerifiedCitations(List<Integer> citedIds, List<RetrievedChunk> topChunks) {
        if (citedIds == null || citedIds.isEmpty()) {
            return List.of();
        }
        Map<Integer, RetrievedChunk> byChunkId = new LinkedHashMap<>();
        for (RetrievedChunk rc : topChunks) {
            byChunkId.put(rc.chunk().getChunkId(), rc);
        }
        List<Citation> verified = new ArrayList<>();
        for (Integer id : citedIds) {
            RetrievedChunk found = byChunkId.remove(id);
            if (found != null) {
                var c = found.chunk();
                verified.add(new Citation(c.getDocumentId(), c.getDocumentTitle(), c.getSectionTitle(), c.getChunkId()));
            }
        }
        return verified;
    }

    public record ConversationDetail(Conversation conversation, PagedResult<Message> messages) {
    }

    public record SendMessageResult(Message userMessage, Message assistantMessage, String conversationTitle) {
    }
}
