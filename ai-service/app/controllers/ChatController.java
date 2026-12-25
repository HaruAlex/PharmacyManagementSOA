package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import models.Citation;
import models.Conversation;
import models.Message;
import models.PagedResult;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import services.chat.ChatOrchestrationService;
import services.chat.QuickPromptService;
import utils.ApiResponses;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;

/**
 * Controller hội thoại Chatbot AI nghiệp vụ (AD, WH, SP).
 */
@Singleton
public class ChatController extends Controller {
    private final ChatOrchestrationService chatService;
    private final QuickPromptService quickPromptService;

    @Inject
    public ChatController(ChatOrchestrationService chatService, QuickPromptService quickPromptService) {
        this.chatService = chatService;
        this.quickPromptService = quickPromptService;
    }

    public Result quickPrompts(Http.Request request, String page) {
        try {
            BranchContext ctx = BranchContext.from(request);
            ctx.readScope();
            List<String> prompts = quickPromptService.getPrompts(ctx.role(), page);
            ObjectNode json = Json.newObject();
            json.put("role", ctx.role());
            json.put("page", page == null ? "" : page);
            ArrayNode arr = json.putArray("prompts");
            prompts.forEach(arr::add);
            return ApiResponses.okJson(json);
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result listConversations(Http.Request request, String keyword, Integer page, Integer size) {
        try {
            BranchContext ctx = BranchContext.from(request);
            ctx.readScope();
            PagedResult<Conversation> result = chatService.listConversations(
                    ctx.userId(), keyword, page == null ? 0 : page, size == null ? 20 : size);
            ObjectNode json = Json.newObject();
            ArrayNode items = json.putArray("items");
            for (Conversation c : result.getItems()) {
                items.add(conversationToJson(c));
            }
            json.put("page", result.getPage());
            json.put("size", result.getSize());
            json.put("totalItems", result.getTotalItems());
            json.put("totalPages", result.getTotalPages());
            return ApiResponses.okJson(json);
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result createConversation(Http.Request request) {
        try {
            BranchContext ctx = BranchContext.from(request);
            JsonNode body = request.body().asJson();
            String title = (body != null && body.hasNonNull("title")) ? body.get("title").asText() : null;
            String pageContext = (body != null && body.hasNonNull("pageContext")) ? body.get("pageContext").asText() : null;
            Conversation created = chatService.createConversation(ctx, title, pageContext);
            return ApiResponses.createdJson(conversationToJson(created));
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result getConversation(Http.Request request, int id, Integer page, Integer size) {
        try {
            BranchContext ctx = BranchContext.from(request);
            ctx.readScope();
            ChatOrchestrationService.ConversationDetail detail = chatService.getConversation(
                    id, ctx.userId(), page == null ? 0 : page, size == null ? 100 : size);
            ObjectNode json = conversationToJson(detail.conversation());
            ObjectNode msgPage = json.putObject("messagesPage");
            ArrayNode items = msgPage.putArray("items");
            for (Message m : detail.messages().getItems()) {
                items.add(messageToJson(m));
            }
            msgPage.put("page", detail.messages().getPage());
            msgPage.put("size", detail.messages().getSize());
            msgPage.put("totalItems", detail.messages().getTotalItems());
            msgPage.put("totalPages", detail.messages().getTotalPages());
            return ApiResponses.okJson(json);
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result renameConversation(Http.Request request, int id) {
        try {
            BranchContext ctx = BranchContext.from(request);
            ctx.readScope();
            JsonNode body = request.body().asJson();
            String title = (body != null && body.hasNonNull("title")) ? body.get("title").asText() : null;
            Conversation updated = chatService.renameConversation(id, ctx.userId(), title);
            return ApiResponses.okJson(conversationToJson(updated));
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result deleteConversation(Http.Request request, int id) {
        try {
            BranchContext ctx = BranchContext.from(request);
            ctx.readScope();
            chatService.deleteConversation(id, ctx.userId());
            return ApiResponses.noContent();
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result sendMessage(Http.Request request, int id) {
        try {
            BranchContext ctx = BranchContext.from(request);
            JsonNode body = request.body().asJson();
            String content = (body != null && body.hasNonNull("content")) ? body.get("content").asText() : null;
            String pageContext = (body != null && body.hasNonNull("pageContext")) ? body.get("pageContext").asText() : null;
            ChatOrchestrationService.SendMessageResult result = chatService.sendMessage(
                    id, ctx, content, pageContext, ApiResponses.requestId(request));

            ObjectNode json = Json.newObject();
            json.set("userMessage", messageToJson(result.userMessage()));
            json.set("assistantMessage", messageToJson(result.assistantMessage()));
            json.put("conversationTitle", result.conversationTitle());
            return ApiResponses.okJson(json);
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    private ObjectNode conversationToJson(Conversation c) {
        ObjectNode node = Json.newObject();
        node.put("conversationId", c.getConversationId());
        node.put("userId", c.getUserId());
        node.put("roleCode", c.getRoleCode());
        if (c.getBranchId() == null) node.putNull("branchId"); else node.put("branchId", c.getBranchId());
        node.put("title", c.getTitle());
        if (c.getPageContext() == null) node.putNull("pageContext"); else node.put("pageContext", c.getPageContext());
        node.put("messageCount", c.getMessageCount());
        if (c.getCreatedAt() == null) node.putNull("createdAt"); else node.put("createdAt", c.getCreatedAt().toString());
        if (c.getUpdatedAt() == null) node.putNull("updatedAt"); else node.put("updatedAt", c.getUpdatedAt().toString());
        return node;
    }

    private ObjectNode messageToJson(Message m) {
        ObjectNode node = Json.newObject();
        node.put("messageId", m.getMessageId());
        node.put("conversationId", m.getConversationId());
        node.put("senderRole", m.getSenderRole());
        node.put("content", m.getContent());
        if (m.getAnswerType() == null) node.putNull("answerType"); else node.put("answerType", m.getAnswerType());
        ArrayNode citations = node.putArray("citations");
        for (Citation citation : m.getCitations()) {
            ObjectNode cNode = citations.addObject();
            cNode.put("documentId", citation.documentId());
            cNode.put("documentTitle", citation.documentTitle());
            cNode.put("sectionTitle", citation.sectionTitle() == null ? "" : citation.sectionTitle());
            cNode.put("chunkId", citation.chunkId());
        }
        if (m.getLatencyMs() == null) node.putNull("latencyMs"); else node.put("latencyMs", m.getLatencyMs());
        if (m.getCreatedAt() == null) node.putNull("createdAt"); else node.put("createdAt", m.getCreatedAt().toString());
        return node;
    }
}
