package clients;

import com.ecwid.consul.v1.health.model.HealthService;
import com.typesafe.config.ConfigFactory;
import integration.consul.ServiceResolver;
import org.junit.jupiter.api.Test;
import play.mvc.Http;
import play.test.Helpers;
import security.BranchContext;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CatalogClientTest {
    @Test
    void getDrugForwardsAuthenticatedBranchContext() throws Exception {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> branchId = new AtomicReference<>();
        AtomicReference<String> requestId = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/catalog/drugs/17", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            branchId.set(exchange.getRequestHeaders().getFirst("X-Branch-Id"));
            requestId.set(exchange.getRequestHeaders().getFirst("X-Request-Id"));
            byte[] response = ("{\"id\":17,\"name\":\"Amoxicillin\","
                    + "\"prescriptionRequired\":true,\"controlledDrug\":false}")
                    .getBytes(StandardCharsets.UTF_8);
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
            service.setId("catalog-local-test");
            service.setAddress("127.0.0.1");
            service.setPort(server.getAddress().getPort());
            instance.setService(service);
            when(resolver.resolve("catalog-service")).thenReturn(Optional.of(instance));

            CatalogClient client = new CatalogClient(
                    resolver,
                    ConfigFactory.parseString(
                            "catalog.service.name=\"catalog-service\"\n"
                                    + "catalog.service.api-prefix=\"/api/v1/catalog\""));
            Http.Request request = Helpers.fakeRequest("POST", "/api/v1/sales/invoices/9")
                    .header("Authorization", "Bearer original-token")
                    .header("X-Branch-Id", "2")
                    .header("X-Request-Id", "req-sales-9")
                    .build()
                    .addAttr(BranchContext.REQUEST_ID, "req-sales-9");

            CatalogClient.DrugInfo drug = client.getDrug(17, 2, request);
            assertEquals(17, drug.getId());
            assertEquals("Amoxicillin", drug.getName());
            assertTrue(drug.isPrescriptionRequired());
            assertEquals("Bearer original-token", authorization.get());
            assertEquals("2", branchId.get());
            assertEquals("req-sales-9", requestId.get());
        } finally {
            server.stop(0);
        }
    }
}
