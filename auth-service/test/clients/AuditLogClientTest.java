package clients;

import com.ecwid.consul.v1.health.model.HealthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;
import integration.audit.AuditLogClient;
import integration.consul.ServiceResolver;
import org.junit.jupiter.api.Test;
import play.libs.Json;
import play.mvc.Http;
import play.test.Helpers;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class AuditLogClientTest {
    private static final String SERVICE_TOKEN =
            "test-only-audit-service-token-not-a-real-secret";

    @Test
    void resolvesAuthAndForwardsJwtBranchRequestIdAndServiceToken() throws IOException {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> serviceToken = new AtomicReference<>();
        AtomicReference<String> branchId = new AtomicReference<>();
        AtomicReference<String> requestId = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = server(exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            serviceToken.set(exchange.getRequestHeaders().getFirst("X-Audit-Service-Token"));
            branchId.set(exchange.getRequestHeaders().getFirst("X-Branch-Id"));
            requestId.set(exchange.getRequestHeaders().getFirst("X-Request-Id"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 201);
        });

        try {
            ServiceResolver resolver = resolver(server.getAddress().getPort());
            AuditLogClient client = new AuditLogClient(resolver, config(SERVICE_TOKEN));
            client.record(request(), "INVOICE_CANCELLED", "Invoice", 123L, "cancelled");

            assertEquals("Bearer user-jwt", authorization.get());
            assertEquals(SERVICE_TOKEN, serviceToken.get());
            assertEquals("6", branchId.get());
            assertEquals("audit-client-test", requestId.get());
            JsonNode body = Json.parse(requestBody.get());
            assertEquals("INVOICE_CANCELLED", body.get("actionCode").asText());
            assertFalse(body.has("userId"));
            assertFalse(body.has("branchId"));
            verify(resolver).resolve("auth-service");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void serviceRejectionIsLoggedWithoutThrowingIntoBusinessOperation() throws IOException {
        AtomicBoolean requestReceived = new AtomicBoolean();
        AtomicReference<String> serviceToken = new AtomicReference<>();
        HttpServer server = server(exchange -> {
            requestReceived.set(true);
            serviceToken.set(exchange.getRequestHeaders().getFirst("X-Audit-Service-Token"));
            respond(exchange, 401);
        });
        try {
            AuditLogClient client = new AuditLogClient(
                    resolver(server.getAddress().getPort()), config(null));

            client.record(request(), "STOCK_ADJUSTMENT_APPROVED", "StockAdjustment", 22L, "approved");

            assertTrue(requestReceived.get());
            assertNull(serviceToken.get());
        } finally {
            server.stop(0);
        }
    }

    private HttpServer server(com.sun.net.httpserver.HttpHandler handler) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/audit", handler);
        server.start();
        return server;
    }

    private void respond(com.sun.net.httpserver.HttpExchange exchange, int status) throws IOException {
        byte[] response = "{}".getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, response.length);
        try (var output = exchange.getResponseBody()) {
            output.write(response);
        }
    }

    private ServiceResolver resolver(int port) {
        ServiceResolver resolver = mock(ServiceResolver.class);
        HealthService instance = new HealthService();
        HealthService.Service service = new HealthService.Service();
        service.setAddress("127.0.0.1");
        service.setPort(port);
        service.setId("auth-service-test");
        instance.setService(service);
        when(resolver.resolve("auth-service")).thenReturn(Optional.of(instance));
        return resolver;
    }

    private Config config(String token) {
        String text = "audit.service.name=\"auth-service\"\n"
                + "audit.service.path=\"/internal/audit\"\n"
                + "audit.service.timeout-ms=2000\n";
        if (token != null) {
            text += "audit.service.token=\"" + token + "\"\n";
        }
        return ConfigFactory.parseString(text);
    }

    private Http.Request request() {
        return Helpers.fakeRequest("POST", "/api/v1/sales/invoices/123/cancel")
                .header("Authorization", "Bearer user-jwt")
                .header("X-Branch-Id", "6")
                .header("X-Request-Id", "audit-client-test")
                .build();
    }
}
