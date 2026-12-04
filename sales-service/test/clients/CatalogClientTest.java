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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CatalogClientTest {
    @Test
    void unavailableCatalogDiscoveryReturnsServiceUnavailable() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        when(resolver.resolve("catalog-service")).thenReturn(Optional.empty());
        CatalogClient client = new CatalogClient(
                resolver,
                ConfigFactory.parseString(
                        "catalog.service.name=\"catalog-service\"\n"
                                + "catalog.service.api-prefix=\"/api/v1/catalog\""));
        Http.Request request = Helpers.fakeRequest("GET", "/api/sales/drugs/by-barcode/unknown").build();

        CatalogClient.CatalogClientException failure = assertThrows(
                CatalogClient.CatalogClientException.class,
                () -> client.getDrugByBarcode("unknown", 2L, request));

        assertEquals(503, failure.getStatusCode());
        assertTrue(failure.getResponseBody().contains("No healthy Catalog Service"));
    }

    @Test
    void searchDrugsForwardsEncodedFiltersAndAuthenticatedContext() throws Exception {
        AtomicReference<String> rawQuery = new AtomicReference<>();
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> branchId = new AtomicReference<>();
        AtomicReference<String> requestId = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/catalog/drugs", exchange -> {
            rawQuery.set(exchange.getRequestURI().getRawQuery());
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            branchId.set(exchange.getRequestHeaders().getFirst("X-Branch-Id"));
            requestId.set(exchange.getRequestHeaders().getFirst("X-Request-Id"));
            byte[] response = "{\"items\":[],\"page\":2,\"size\":25,\"total\":0}"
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
            Http.Request request = Helpers.fakeRequest("GET", "/api/v1/sales/drugs")
                    .header("Authorization", "Bearer test")
                    .header("X-Request-Id", "req-drugs-1")
                    .build()
                    .addAttr(BranchContext.REQUEST_ID, "req-drugs-1");

            String body = client.searchDrugs("amoxi +", 4L, "RX", 2, 25, 2L, request);

            assertTrue(body.contains("\"total\":0"));
            assertTrue(rawQuery.get().contains("q=amoxi%20%2B"));
            assertTrue(rawQuery.get().contains("groupId=4"));
            assertTrue(rawQuery.get().contains("type=RX"));
            assertTrue(rawQuery.get().contains("page=2"));
            assertTrue(rawQuery.get().contains("size=25"));
            assertEquals("Bearer test", authorization.get());
            assertEquals("2", branchId.get());
            assertEquals("req-drugs-1", requestId.get());
        } finally {
            server.stop(0);
        }
    }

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
