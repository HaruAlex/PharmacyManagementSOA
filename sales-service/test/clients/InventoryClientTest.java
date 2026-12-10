package clients;

import com.ecwid.consul.v1.health.model.HealthService;
import com.typesafe.config.ConfigFactory;
import models.InvoiceDetail;
import models.SalesReturnDetail;
import org.junit.jupiter.api.Test;
import play.libs.Json;
import play.mvc.Http;
import play.test.Helpers;
import security.BranchContext;
import integration.consul.ServiceResolver;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InventoryClientTest {
    @Test
    void deductInvoiceStockUsesInternalEndpointAndForwardsInvoiceContext() throws Exception {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> branchId = new AtomicReference<>();
        AtomicReference<String> requestId = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/inventory/internal/sales/deduct", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            branchId.set(exchange.getRequestHeaders().getFirst("X-Branch-Id"));
            requestId.set(exchange.getRequestHeaders().getFirst("X-Request-Id"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "{\"success\":true,\"allocations\":[]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();

        try {
            ServiceResolver resolver = mock(ServiceResolver.class);
            HealthService instance = new HealthService();
            HealthService.Service service = new HealthService.Service();
            service.setId("inventory-local-test");
            service.setAddress("127.0.0.1");
            service.setPort(server.getAddress().getPort());
            instance.setService(service);
            when(resolver.resolve("inventory-service")).thenReturn(Optional.of(instance));

            InventoryClient client = new InventoryClient(
                    resolver,
                    ConfigFactory.parseString(
                            "inventory.service.name=\"inventory-service\"\n" +
                                    "inventory.service.api-prefix=\"/api/v1/inventory\"\n" +
                                    "inventory.service-token=\"shared-token\""));
            InvoiceDetail detail = new InvoiceDetail();
            detail.setInvoiceDetailId(12L);
            detail.setDrugId(3L);
            detail.setQuantityBase(new java.math.BigDecimal("2.50"));

            com.fasterxml.jackson.databind.JsonNode response = client.deductInvoiceStockInternal(
                    41L, 2L, 7L, java.util.List.of(detail), "req-invoice-41");

            assertTrue(response.path("success").asBoolean());
            assertEquals("Bearer shared-token", authorization.get());
            assertEquals("2", branchId.get());
            assertEquals("req-invoice-41", requestId.get());
            com.fasterxml.jackson.databind.JsonNode item =
                    Json.parse(requestBody.get()).path("items").get(0);
            assertEquals(12L, item.path("invoiceDetailId").asLong());
            assertEquals(3L, item.path("drugId").asLong());
            assertEquals(0, item.path("quantityBase").decimalValue()
                    .compareTo(new java.math.BigDecimal("2.50")));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void salesReturnUsesServiceCredentialsAndExistingInvoiceDetailLot() throws Exception {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> branchId = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/inventory/returns/sales", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            branchId.set(exchange.getRequestHeaders().getFirst("X-Branch-Id"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = ("{\"returnCode\":\"RET-9\",\"salesOrderId\":\"41\","
                    + "\"branchId\":2,\"status\":\"COMPLETED\"}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();

        try {
            ServiceResolver resolver = mock(ServiceResolver.class);
            HealthService instance = new HealthService();
            HealthService.Service service = new HealthService.Service();
            service.setId("inventory-local-test");
            service.setAddress("127.0.0.1");
            service.setPort(server.getAddress().getPort());
            instance.setService(service);
            when(resolver.resolve("inventory-service")).thenReturn(Optional.of(instance));

            InventoryClient client = new InventoryClient(
                    resolver,
                    ConfigFactory.parseString(
                            "inventory.service.name=\"inventory-service\"\n" +
                                    "inventory.service.api-prefix=\"/api/v1/inventory\"\n" +
                                    "inventory.service-token=\"shared-token\""));
            SalesReturnDetail detail = new SalesReturnDetail();
            detail.setInvoiceDetailLotId(501L);
            detail.setQuantityBase(new java.math.BigDecimal("1.50"));

            client.processSalesReturnInternal(
                    "RET-9", 41L, 2L, 7L, "Customer return", java.util.List.of(detail), "req-return-9");

            assertEquals("Bearer shared-token", authorization.get());
            assertEquals("2", branchId.get());
            assertTrue(requestBody.get().contains("\"invoiceDetailLotId\":501"));
            assertEquals(0, Json.parse(requestBody.get()).path("items").get(0)
                    .path("quantityBase").decimalValue().compareTo(new java.math.BigDecimal("1.50")));
            assertTrue(requestBody.get().contains("\"idempotencyKey\":\"RET-9\""));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void internalRestoreUsesServiceTokenAndForwardsBranchRequestAndActor() throws Exception {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        AtomicReference<String> requestId = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/inventory/internal/sales/restore/9", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestId.set(exchange.getRequestHeaders().getFirst("X-Request-Id"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "{\"success\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();

        try {
            ServiceResolver resolver = mock(ServiceResolver.class);
            HealthService instance = new HealthService();
            HealthService.Service service = new HealthService.Service();
            service.setId("inventory-local-test");
            service.setAddress("127.0.0.1");
            service.setPort(server.getAddress().getPort());
            instance.setService(service);
            when(resolver.resolve("inventory-service")).thenReturn(Optional.of(instance));

            InventoryClient client = new InventoryClient(
                    resolver,
                    ConfigFactory.parseString(
                            "inventory.service.name=\"inventory-service\"\n" +
                                    "inventory.service.api-prefix=\"/api/v1/inventory\"\n" +
                                    "inventory.service-token=\"shared-token\""));

            assertTrue(client.restoreStockByInvoiceIdInternal(2L, 9L, 7L, "req-internal-9"));
            assertEquals("Bearer shared-token", authorization.get());
            assertEquals("req-internal-9", requestId.get());
            assertTrue(body.get().contains("\"branchId\":2"));
            assertTrue(body.get().contains("\"userId\":7"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void restoreForwardsOriginalJwtBranchAndRequestId() throws Exception {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> branchId = new AtomicReference<>();
        AtomicReference<String> requestId = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/inventory/sales/restore/9", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            branchId.set(exchange.getRequestHeaders().getFirst("X-Branch-Id"));
            requestId.set(exchange.getRequestHeaders().getFirst("X-Request-Id"));
            byte[] response = "{\"success\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();

        try {
            ServiceResolver resolver = mock(ServiceResolver.class);
            HealthService instance = new HealthService();
            HealthService.Service service = new HealthService.Service();
            service.setId("inventory-local-test");
            service.setAddress("127.0.0.1");
            service.setPort(server.getAddress().getPort());
            instance.setService(service);
            when(resolver.resolve("inventory-service")).thenReturn(Optional.of(instance));

            InventoryClient client = new InventoryClient(
                    resolver,
                    ConfigFactory.parseString(
                            "inventory.service.name=\"inventory-service\"\n" +
                                    "inventory.service.api-prefix=\"/api/v1/inventory\""));
            Http.Request request = Helpers.fakeRequest("POST", "/api/v1/sales/invoices/9/cancel")
                    .header("Authorization", "Bearer original-token")
                    .header("X-Branch-Id", "2")
                    .header("X-Request-Id", "req-sales-9")
                    .build()
                    .addAttr(BranchContext.REQUEST_ID, "req-sales-9");

            assertTrue(client.restoreStockByInvoiceId(2L, 9L, request));
            assertEquals("Bearer original-token", authorization.get());
            assertEquals("2", branchId.get());
            assertEquals("req-sales-9", requestId.get());
        } finally {
            server.stop(0);
        }
    }
}
