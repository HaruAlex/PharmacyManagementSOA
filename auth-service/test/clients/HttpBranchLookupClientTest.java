package clients;

import com.ecwid.consul.v1.health.model.HealthService;
import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;
import integration.consul.ServiceResolver;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HttpBranchLookupClientTest {
    @Test
    void getAllActiveBranchIds_forwardsCallerJwtAndRequestIdOverRealHttp() throws IOException {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> branchHeader = new AtomicReference<>();
        AtomicReference<String> requestId = new AtomicReference<>();
        HttpServer server = server(200,
                "{\"items\":[{\"id\":1},{\"id\":2},{\"id\":2}]}",
                exchange -> {
                    authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
                    branchHeader.set(exchange.getRequestHeaders().getFirst("X-Branch-Id"));
                    requestId.set(exchange.getRequestHeaders().getFirst("X-Request-Id"));
                });
        try {
            HttpBranchLookupClient client = client(server);

            assertThat(client.getAllActiveBranchIds("admin-jwt", null, "branch-assignment-test")
                    .toCompletableFuture().join()).containsExactly(1, 2);
            assertThat(authorization.get()).isEqualTo("Bearer admin-jwt");
            assertThat(branchHeader.get()).isNull();
            assertThat(requestId.get()).isEqualTo("branch-assignment-test");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void isBranchActive_forwardsSelectedBranchAsCatalogReadScope() throws IOException {
        AtomicReference<String> branchHeader = new AtomicReference<>();
        HttpServer server = server(200, "{\"items\":[{\"id\":2}]}",
                exchange -> branchHeader.set(exchange.getRequestHeaders().getFirst("X-Branch-Id")));
        try {
            HttpBranchLookupClient client = client(server);

            assertThat(client.isBranchActive(2, "user-jwt", "branch-select-test")
                    .toCompletableFuture().join()).isTrue();
            assertThat(branchHeader.get()).isEqualTo("2");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void getAllActiveBranchIds_whenCatalogReturnsError_shouldFailExplicitly() throws IOException {
        HttpServer server = server(503, "{}", null);
        try {
            assertThatThrownBy(() -> client(server)
                    .getAllActiveBranchIds("admin-jwt", null, null).toCompletableFuture().join())
                    .hasCauseInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("HTTP 503");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void getAllActiveBranchIds_withMalformedIds_shouldFailExplicitly() throws IOException {
        HttpServer server = server(200, "{\"items\":[{\"id\":1},{\"id\":\"2\"}]}", null);
        try {
            assertThatThrownBy(() -> client(server)
                    .getAllActiveBranchIds("admin-jwt", null, null).toCompletableFuture().join())
                    .hasCauseInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("non-integer branch ID");
        } finally {
            server.stop(0);
        }
    }

    private HttpServer server(int status, String body, ExchangeObserver observer) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/catalog/branches", exchange -> {
            if (observer != null) {
                observer.accept(exchange);
            }
            byte[] response = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();
        return server;
    }

    private HttpBranchLookupClient client(HttpServer server) {
        return new HttpBranchLookupClient(config(), resolver(server.getAddress().getPort()));
    }

    private Config config() {
        return ConfigFactory.parseString(
                "catalog.service.name=\"catalog-service\"\n"
                        + "catalog.service.timeout-ms=5000\n"
                        + "catalog.service.activeBranchesPath=\"/api/v1/catalog/branches\"");
    }

    private ServiceResolver resolver(int port) {
        ServiceResolver resolver = mock(ServiceResolver.class);
        HealthService instance = new HealthService();
        HealthService.Service service = new HealthService.Service();
        service.setAddress("127.0.0.1");
        service.setPort(port);
        service.setId("catalog-test");
        instance.setService(service);
        when(resolver.resolve("catalog-service")).thenReturn(Optional.of(instance));
        return resolver;
    }

    @FunctionalInterface
    private interface ExchangeObserver {
        void accept(HttpExchange exchange) throws IOException;
    }
}
