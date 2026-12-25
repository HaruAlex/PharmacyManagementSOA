package controllers;

import models.KnowledgeDocument;
import models.PagedResult;
import org.junit.jupiter.api.Test;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import security.JwtIdentity;
import services.KnowledgeService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static play.test.Helpers.contentAsString;
import static play.test.Helpers.fakeRequest;

class KnowledgeControllerTest {
    @Test
    void nonAdminRolesAreRejectedWith403() {
        KnowledgeService service = mock(KnowledgeService.class);
        KnowledgeController controller = new KnowledgeController(service);
        JwtIdentity sp = new JwtIdentity(7, "SP", List.of(1), 1);
        Http.Request request = fakeRequest("GET", "/api/v1/ai/knowledge/documents")
                .build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, sp)
                .addAttr(BranchContext.REQUEST_CONTEXT, BranchContext.resolve(sp, fakeRequest().build()));

        Result result = controller.list(request, null, null, null, null, null, null, 0, 20);
        assertThat(result.status()).isEqualTo(403);
        assertThat(Json.parse(contentAsString(result)).path("code").asText()).isEqualTo("FORBIDDEN");
    }

    @Test
    void adminCanListAndToggleStatusAndReindex() {
        KnowledgeService service = mock(KnowledgeService.class);
        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setDocumentId(5);
        doc.setTitle("SOP Kho");
        doc.setCategory("INVENTORY");
        doc.setSourceType("UPLOAD");
        doc.setFileType("MD");
        doc.setOriginalFileName("kho.md");
        doc.setFileSizeBytes(120);
        doc.setActive(true);
        doc.setIndexStatus("INDEXED");
        doc.setChunkCount(2);
        doc.setRoles(List.of("AD", "WH"));

        when(service.list(any())).thenReturn(new PagedResult<>(List.of(doc), 0, 20, 1));
        when(service.toggleStatus(5, false, 1)).thenReturn(doc);
        when(service.reindex(5)).thenReturn(doc);

        KnowledgeController controller = new KnowledgeController(service);
        JwtIdentity ad = new JwtIdentity(1, "AD", List.of(1, 2), null);

        Http.Request listReq = fakeRequest("GET", "/api/v1/ai/knowledge/documents").build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, ad)
                .addAttr(BranchContext.REQUEST_CONTEXT, BranchContext.resolve(ad, fakeRequest().build()));
        Result listRes = controller.list(listReq, null, null, null, null, null, null, 0, 20);
        assertThat(listRes.status()).isEqualTo(200);
        assertThat(Json.parse(contentAsString(listRes)).path("totalItems").asInt()).isEqualTo(1);

        Http.Request toggleReq = fakeRequest("PATCH", "/api/v1/ai/knowledge/documents/5/status")
                .bodyJson(Json.parse("{\"isActive\":false}")).build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, ad)
                .addAttr(BranchContext.REQUEST_CONTEXT, BranchContext.resolve(ad, fakeRequest().build()));
        assertThat(controller.toggleStatus(toggleReq, 5).status()).isEqualTo(200);

        Http.Request reindexReq = fakeRequest("POST", "/api/v1/ai/knowledge/documents/5/reindex").build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, ad)
                .addAttr(BranchContext.REQUEST_CONTEXT, BranchContext.resolve(ad, fakeRequest().build()));
        assertThat(controller.reindex(reindexReq, 5).status()).isEqualTo(200);
    }
}
