package controllers;

import com.typesafe.config.ConfigFactory;
import models.returns.SalesReturnResponse;
import org.junit.Test;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import controllers.returns.SalesReturnController;
import services.returns.SalesReturnService;

import java.util.concurrent.CompletionStage;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.*;

public class SalesReturnControllerTest {
    @Test
    public void returnFromSalesRequiresSalesServiceCredentials() throws Exception {
        SalesReturnService service = mock(SalesReturnService.class);
        SalesReturnController controller = controller(service);
        Http.Request request = Helpers.fakeRequest("POST", "/api/v1/inventory/returns/sales")
                .bodyJson(Json.parse(requestBody(2)))
                .build();

        Result result = await(controller.returnFromSales(request));

        assertEquals(401, result.status());
        verifyNoInteractions(service);
    }

    @Test
    public void returnFromSalesRejectsBranchHeaderBodyMismatch() throws Exception {
        SalesReturnService service = mock(SalesReturnService.class);
        SalesReturnController controller = controller(service);
        Http.Request request = Helpers.fakeRequest("POST", "/api/v1/inventory/returns/sales")
                .header("Authorization", "Bearer shared-token")
                .header("X-Branch-Id", "3")
                .bodyJson(Json.parse(requestBody(2)))
                .build();

        Result result = await(controller.returnFromSales(request));

        assertEquals(403, result.status());
        verifyNoInteractions(service);
    }

    @Test
    public void ledgerReadRequiresSalesServiceCredentials() throws Exception {
        SalesReturnService service = mock(SalesReturnService.class);
        SalesReturnController controller = controller(service);
        Http.Request request = Helpers.fakeRequest(
                "GET", "/api/v1/inventory/ledger/reference/1001").build();

        Result result = await(controller.getLedgerByReference(request, "1001"));

        assertEquals(401, result.status());
        verifyNoInteractions(service);
    }

    @Test
    public void returnFromSalesAcceptsMatchingBranchAndServiceCredentials() throws Exception {
        SalesReturnService service = mock(SalesReturnService.class);
        SalesReturnResponse response = new SalesReturnResponse(
                "RET-001", "1001", 2, "COMPLETED", false, java.math.BigDecimal.ONE,
                java.time.Instant.now(), java.util.List.of(), java.util.List.of());
        when(service.processSalesReturn(any())).thenReturn(response);
        SalesReturnController controller = controller(service);
        Http.Request request = Helpers.fakeRequest("POST", "/api/v1/inventory/returns/sales")
                .header("Authorization", "Bearer shared-token")
                .header("X-Branch-Id", "2")
                .bodyJson(Json.parse(requestBody(2)))
                .build();

        Result result = await(controller.returnFromSales(request));

        assertEquals(200, result.status());
        verify(service).processSalesReturn(argThat(value ->
                value.getBranchId() == 2 && "RET-001".equals(value.getIdempotencyKey())));
    }

    private SalesReturnController controller(SalesReturnService service) {
        return new SalesReturnController(
                service, Json.mapper(), ConfigFactory.parseString("sales.service-token=\"shared-token\""));
    }

    private String requestBody(int branchId) {
        return "{\"returnCode\":\"RET-001\",\"salesOrderId\":\"1001\",\"branchId\":" + branchId
                + ",\"idempotencyKey\":\"RET-001\",\"performedBy\":\"7\",\"note\":\"Customer return\","
                + "\"items\":[{\"invoiceDetailLotId\":5001,\"quantityBase\":1}]}";
    }

    private Result await(CompletionStage<Result> stage) throws Exception {
        return stage.toCompletableFuture().get();
    }
}
