package clients;

import com.ecwid.consul.v1.health.model.HealthService;
import com.typesafe.config.ConfigFactory;
import org.junit.jupiter.api.Test;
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
