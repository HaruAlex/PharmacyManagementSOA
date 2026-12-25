package controllers;

import models.Conversation;
import models.Message;
import org.junit.jupiter.api.Test;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import security.JwtIdentity;
import services.chat.ChatOrchestrationService;
import services.chat.QuickPromptService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static play.test.Helpers.contentAsString;
import static play.test.Helpers.fakeRequest;

class ChatControllerTest {
    @Test
    void requiresBranchForNonAdminAndReturnsQuickPromptsAndChatResponse() {
        ChatOrchestrationService chatService = mock(ChatOrchestrationService.class);
        ChatController controller = new ChatController(chatService, new QuickPromptService());

        JwtIdentity spNoBranch = new JwtIdentity(12, "SP", List.of(1), null);
        Http.Request noBranchReq = fakeRequest("GET", "/api/v1/ai/quick-prompts").build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, spNoBranch)
                .addAttr(BranchContext.REQUEST_CONTEXT, BranchContext.resolve(spNoBranch, fakeRequest().build()));
        Result denied = controller.quickPrompts(noBranchReq, "sales/pos.html");
        assertThat(denied.status()).isEqualTo(403);
        assertThat(Json.parse(contentAsString(denied)).path("code").asText()).isEqualTo("BRANCH_REQUIRED");

        JwtIdentity sp = new JwtIdentity(12, "SP", List.of(1), 1);
        Http.Request promptReq = fakeRequest("GET", "/api/v1/ai/quick-prompts").build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, sp)
                .addAttr(BranchContext.REQUEST_CONTEXT, BranchContext.resolve(sp, fakeRequest().build()));
        Result promptRes = controller.quickPrompts(promptReq, "sales/pos.html");
        assertThat(promptRes.status()).isEqualTo(200);
        assertThat(Json.parse(contentAsString(promptRes)).path("prompts").size()).isGreaterThanOrEqualTo(3);

        Conversation c = new Conversation();
        c.setConversationId(5);
        c.setUserId(12);
        c.setRoleCode("SP");
        c.setTitle("FEFO");
        when(chatService.createConversation(any(), any(), any())).thenReturn(c);

        Http.Request createReq = fakeRequest("POST", "/api/v1/ai/conversations")
                .bodyJson(Json.parse("{\"pageContext\":\"sales/pos.html\"}")).build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, sp)
                .addAttr(BranchContext.REQUEST_CONTEXT, BranchContext.resolve(sp, fakeRequest().build()));
        assertThat(controller.createConversation(createReq).status()).isEqualTo(201);

        Message um = new Message();
        um.setMessageId(1);
        um.setConversationId(5);
        um.setSenderRole("USER");
        um.setContent("FEFO?");
        Message am = new Message();
        am.setMessageId(2);
        am.setConversationId(5);
        am.setSenderRole("ASSISTANT");
        am.setContent("Xuất lô hết hạn gần nhất trước.");
        am.setAnswerType("GROUNDED");
        when(chatService.sendMessage(anyInt(), any(), anyString(), any(), anyString()))
                .thenReturn(new ChatOrchestrationService.SendMessageResult(um, am, "FEFO?"));

        Http.Request msgReq = fakeRequest("POST", "/api/v1/ai/conversations/5/messages")
                .bodyJson(Json.parse("{\"content\":\"FEFO?\",\"pageContext\":\"sales/pos.html\"}")).build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, sp)
                .addAttr(BranchContext.REQUEST_CONTEXT, BranchContext.resolve(sp, fakeRequest().build()));
        Result msgRes = controller.sendMessage(msgReq, 5);
        assertThat(msgRes.status()).isEqualTo(200);
        assertThat(Json.parse(contentAsString(msgRes)).path("assistantMessage").path("answerType").asText())
                .isEqualTo("GROUNDED");
    }
}
