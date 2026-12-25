package controllers;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.ecwid.consul.v1.health.model.HealthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;
import integration.consul.ServiceResolver;
import org.apache.pekko.stream.javadsl.Source;
import org.junit.jupiter.api.Test;
import play.libs.Json;
import play.libs.ws.WSClient;
import play.libs.ws.WSRequest;
import play.libs.ws.WSResponse;
import play.mvc.Http;
import play.mvc.Result;
import services.GatewayJwtVerifier;
import services.GatewayRouteConfig;

import java.io.IOException;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static play.test.Helpers.contentAsString;
import static play.test.Helpers.fakeRequest;

class GatewayControllerTest {
    private static final String SECRET = "a-development-secret-longer-than-32-characters";

    @Test
    void proxyPreservesMethodQueryStatusAndForwardedIdentityHeaders() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        WSClient wsClient = mock(WSClient.class);
        WSRequest wsRequest = mock(WSRequest.class);
        WSResponse wsResponse = mock(WSResponse.class);
        when(resolver.resolve(eq("sales-service"), any(Set.class)))
                .thenReturn(Optional.of(instance("sales-1", "sales", 9005)));
        when(wsClient.url("http://sales:9005/invoices/create?source=web")).thenReturn(wsRequest);
        when(wsRequest.setRequestTimeout(1000)).thenReturn(wsRequest);
        when(wsRequest.addHeader(anyString(), anyString())).thenReturn(wsRequest);
        when(wsRequest.execute("POST")).thenReturn(CompletableFuture.completedFuture(wsResponse));
        when(wsResponse.getStatus()).thenReturn(201);
        when(wsResponse.getBody()).thenReturn("{\"created\":true}");
        when(wsResponse.getContentType()).thenReturn("application/json");
        when(wsResponse.getHeaders()).thenReturn(Map.of());

        GatewayController controller = controller(resolver, wsClient);
        String accessToken = token("SP", List.of(3));
        Http.Request request = fakeRequest("POST", "/api/sales/invoices/create?source=web")
                .header("Authorization", "Bearer " + accessToken)
                .header("X-Branch-Id", "3")
                .header("X-Request-Id", "req-123")
                .bodyJson(Json.parse("{\"invoiceId\":9}"))
                .build();

        Result result = controller.proxy(request, "sales/invoices/create").toCompletableFuture().join();

        assertThat(result.status()).isEqualTo(201);
        assertThat(contentAsString(result)).isEqualTo("{\"created\":true}");
        verify(wsRequest).execute("POST");
        verify(wsRequest).addHeader("Authorization", "Bearer " + accessToken);
        verify(wsRequest).addHeader("X-User-Id", "42");
        verify(wsRequest).addHeader("X-User-Role", "SP");
        verify(wsRequest).addHeader("X-Branch-Id", "3");
        verify(wsRequest).addHeader("X-Request-Id", "req-123");
        verify(wsRequest).setBody(any(Source.class));
    }

    @Test
    void configuredAuthRoutesPreserveTheirUpstreamBasePaths() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        WSClient wsClient = mock(WSClient.class);
        WSRequest wsRequest = mock(WSRequest.class);
        WSResponse wsResponse = mock(WSResponse.class);
        when(resolver.resolve(eq("auth-service"), any(Set.class)))
                .thenReturn(Optional.of(instance("auth-1", "auth", 9001)));
        when(wsClient.url(anyString())).thenReturn(wsRequest);
        when(wsRequest.setRequestTimeout(1000)).thenReturn(wsRequest);
        when(wsRequest.addHeader(anyString(), anyString())).thenReturn(wsRequest);
        when(wsRequest.execute("GET")).thenReturn(CompletableFuture.completedFuture(wsResponse));
        when(wsResponse.getStatus()).thenReturn(200);
        when(wsResponse.getBody()).thenReturn("{\"ok\":true}");
        when(wsResponse.getContentType()).thenReturn("application/json");
        when(wsResponse.getHeaders()).thenReturn(Map.of());

        Config config = ConfigFactory.parseString(
                        "jwt.secret=\"" + SECRET + "\"\n"
                                + "jwt.issuer=\"auth-service-test\"\n"
                                + "jwt.audience=\"pharmacy-services-test\"\n"
                                + "jwt.clock-skew-seconds=0\n"
                                + "gateway.timeout-ms=1000")
                .withFallback(ConfigFactory.load());
        GatewayController controller = new GatewayController(
                resolver,
                wsClient,
                new GatewayRouteConfig(config),
                new GatewayJwtVerifier(config),
                config);
        String accessToken = token("AD", List.of(1));

        for (String path : List.of(
                "/api/users",
                "/api/users/42",
                "/api/roles",
                "/api/permissions",
                "/api/audit-logs")) {
            Http.Request request = fakeRequest("GET", path)
                    .header("Authorization", "Bearer " + accessToken)
                    .build();

            Result result = controller.proxy(request, path).toCompletableFuture().join();

            assertThat(result.status()).isEqualTo(200);
            verify(wsClient).url("http://auth:9001" + path);
        }
    }

    @Test
    void generatedRequestIdIsForwardedAndReturned() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        WSClient wsClient = mock(WSClient.class);
        WSRequest wsRequest = mock(WSRequest.class);
        WSResponse wsResponse = mock(WSResponse.class);
        when(resolver.resolve(eq("sales-service"), any(Set.class)))
                .thenReturn(Optional.of(instance("sales-1", "sales", 9005)));
        when(wsClient.url("http://sales:9005/shifts/current")).thenReturn(wsRequest);
        when(wsRequest.setRequestTimeout(1000)).thenReturn(wsRequest);
        when(wsRequest.addHeader(anyString(), anyString())).thenReturn(wsRequest);
        when(wsRequest.execute("GET")).thenReturn(CompletableFuture.completedFuture(wsResponse));
        when(wsResponse.getStatus()).thenReturn(200);
        when(wsResponse.getBody()).thenReturn("{\"ok\":true}");
        when(wsResponse.getContentType()).thenReturn("application/json");
        when(wsResponse.getHeaders()).thenReturn(Map.of());

        GatewayController controller = controller(resolver, wsClient);
        Http.Request request = fakeRequest("GET", "/api/sales/shifts/current")
                .header("Authorization", "Bearer " + token("SP", List.of(3)))
                .build();

        Result result = controller.proxy(request, "sales/shifts/current").toCompletableFuture().join();
        String requestId = result.header("X-Request-Id").orElseThrow();

        assertThat(requestId).isEqualTo(UUID.fromString(requestId).toString());
        verify(wsRequest).addHeader("X-Request-Id", requestId);
    }

    @Test
    void protectedRouteWithoutTokenReturnsStandard401Envelope() {
        GatewayController controller = controller(mock(ServiceResolver.class), mock(WSClient.class));
        Http.Request request = fakeRequest("GET", "/api/sales/shifts/current")
                .header("X-Request-Id", "req-no-token")
                .build();

        Result result = controller.proxy(request, "sales/shifts/current").toCompletableFuture().join();
        JsonNode body = Json.parse(contentAsString(result));

        assertThat(result.status()).isEqualTo(401);
        assertThat(body.path("success").asBoolean()).isFalse();
        assertThat(body.path("code").asText()).isEqualTo("UNAUTHORIZED");
        assertThat(body.path("requestId").asText()).isEqualTo("req-no-token");
    }

    @Test
    void branchOutsideTokenClaimsReturns403BeforeServiceDiscovery() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        GatewayController controller = controller(resolver, mock(WSClient.class));
        Http.Request request = fakeRequest("GET", "/api/sales/shifts/current")
                .header("Authorization", "Bearer " + token("SP", List.of(3)))
                .header("X-Branch-Id", "4")
                .build();

        Result result = controller.proxy(request, "sales/shifts/current").toCompletableFuture().join();

        assertThat(result.status()).isEqualTo(403);
        verify(resolver, org.mockito.Mockito.never()).resolve(anyString(), any(Set.class));
    }

    @Test
    void noHealthyInstanceReturnsStandard503Envelope() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        when(resolver.resolve(eq("sales-service"), any(Set.class))).thenReturn(Optional.empty());
        GatewayController controller = controller(resolver, mock(WSClient.class));
        Http.Request request = fakeRequest("GET", "/api/sales/shifts/current")
                .header("Authorization", "Bearer " + token("SP", List.of(3)))
                .header("X-Request-Id", "req-unavailable")
                .build();

        Result result = controller.proxy(request, "sales/shifts/current").toCompletableFuture().join();
        JsonNode body = Json.parse(contentAsString(result));

        assertThat(result.status()).isEqualTo(503);
        assertThat(body.path("code").asText()).isEqualTo("SERVICE_UNAVAILABLE");
        assertThat(body.path("requestId").asText()).isEqualTo("req-unavailable");
    }

    @Test
    void routeNotFoundReturnsStandard404Envelope() {
        GatewayController controller = controller(mock(ServiceResolver.class), mock(WSClient.class));
        Http.Request request = fakeRequest("GET", "/api/not-configured")
                .header("X-Request-Id", "req-not-found")
                .build();

        Result result = controller.proxy(request, "not-configured").toCompletableFuture().join();
        JsonNode body = Json.parse(contentAsString(result));

        assertThat(result.status()).isEqualTo(404);
        assertErrorEnvelope(body, "ROUTE_NOT_FOUND", "req-not-found");
    }

    @Test
    void exhaustedTransportFailureReturnsStandard502Envelope() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        WSClient wsClient = mock(WSClient.class);
        WSRequest wsRequest = mock(WSRequest.class);
        when(resolver.resolve(eq("sales-service"), any(Set.class)))
                .thenAnswer(invocation -> ((Set<?>) invocation.getArgument(1)).isEmpty()
                        ? Optional.of(instance("sales-1", "sales", 9005))
                        : Optional.empty());
        when(wsClient.url("http://sales:9005/shifts/current")).thenReturn(wsRequest);
        when(wsRequest.setRequestTimeout(1000)).thenReturn(wsRequest);
        when(wsRequest.addHeader(anyString(), anyString())).thenReturn(wsRequest);
        when(wsRequest.execute("GET")).thenReturn(CompletableFuture.failedFuture(new IOException("offline")));
        GatewayController controller = controller(resolver, wsClient);

        Result result = controller.proxy(protectedSalesRequest("req-upstream-failure"), "shifts/current")
                .toCompletableFuture().join();
        JsonNode body = Json.parse(contentAsString(result));

        assertThat(result.status()).isEqualTo(502);
        assertErrorEnvelope(body, "UPSTREAM_FAILURE", "req-upstream-failure");
    }

    @Test
    void exhaustedTimeoutReturnsStandard504Envelope() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        WSClient wsClient = mock(WSClient.class);
        WSRequest wsRequest = mock(WSRequest.class);
        when(resolver.resolve(eq("sales-service"), any(Set.class)))
                .thenAnswer(invocation -> ((Set<?>) invocation.getArgument(1)).isEmpty()
                        ? Optional.of(instance("sales-1", "sales", 9005))
                        : Optional.empty());
        when(wsClient.url("http://sales:9005/shifts/current")).thenReturn(wsRequest);
        when(wsRequest.setRequestTimeout(1000)).thenReturn(wsRequest);
        when(wsRequest.addHeader(anyString(), anyString())).thenReturn(wsRequest);
        when(wsRequest.execute("GET")).thenReturn(CompletableFuture.failedFuture(new TimeoutException("timeout")));
        GatewayController controller = controller(resolver, wsClient);

        Result result = controller.proxy(protectedSalesRequest("req-upstream-timeout"), "shifts/current")
                .toCompletableFuture().join();
        JsonNode body = Json.parse(contentAsString(result));

        assertThat(result.status()).isEqualTo(504);
        assertErrorEnvelope(body, "UPSTREAM_TIMEOUT", "req-upstream-timeout");
    }

    @Test
    void failedInstanceIsExcludedAndRequestRetriesAnotherInstance() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        WSClient wsClient = mock(WSClient.class);
        WSRequest firstRequest = mock(WSRequest.class);
        WSRequest secondRequest = mock(WSRequest.class);
        WSResponse response = mock(WSResponse.class);
        when(resolver.resolve(eq("sales-service"), any(Set.class))).thenAnswer(invocation -> {
            Set<String> excluded = invocation.getArgument(1);
            return Optional.of(excluded.contains("sales-1")
                    ? instance("sales-2", "sales-two", 9005)
                    : instance("sales-1", "sales-one", 9005));
        });
        when(wsClient.url("http://sales-one:9005/shifts/current")).thenReturn(firstRequest);
        when(wsClient.url("http://sales-two:9005/shifts/current")).thenReturn(secondRequest);
        when(firstRequest.setRequestTimeout(1000)).thenReturn(firstRequest);
        when(secondRequest.setRequestTimeout(1000)).thenReturn(secondRequest);
        when(firstRequest.addHeader(anyString(), anyString())).thenReturn(firstRequest);
        when(secondRequest.addHeader(anyString(), anyString())).thenReturn(secondRequest);
        when(firstRequest.execute("GET")).thenReturn(CompletableFuture.failedFuture(new IOException("offline")));
        when(secondRequest.execute("GET")).thenReturn(CompletableFuture.completedFuture(response));
        when(response.getStatus()).thenReturn(200);
        when(response.getBody()).thenReturn("{\"ok\":true}");
        when(response.getContentType()).thenReturn("application/json");
        when(response.getHeaders()).thenReturn(Map.of());
        GatewayController controller = controller(resolver, wsClient);
        Http.Request request = fakeRequest("GET", "/api/sales/shifts/current")
                .header("Authorization", "Bearer " + token("SP", List.of(3)))
                .build();

        Result result = controller.proxy(request, "sales/shifts/current").toCompletableFuture().join();

        assertThat(result.status()).isEqualTo(200);
        verify(resolver, org.mockito.Mockito.times(2)).resolve(eq("sales-service"), any(Set.class));
        verify(resolver).resolve(eq("sales-service"), argThat(ids -> ids.contains("sales-1")));
    }

    @Test
    void aiKnowledgeRouteRejectsNonAdminRolesBeforeServiceDiscovery() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        GatewayController controller = aiController(resolver, mock(WSClient.class));
        Http.Request request = fakeRequest("POST", "/api/ai/knowledge/documents")
                .header("Authorization", "Bearer " + token("SP", List.of(1)))
                .build();

        Result result = controller.proxy(request, "ai/knowledge/documents").toCompletableFuture().join();

        assertThat(result.status()).isEqualTo(403);
        verify(resolver, org.mockito.Mockito.never()).resolve(anyString(), any(Set.class));
    }

    @Test
    void aiPostUsesRouteTimeoutDoesNotRetryAndPreservesErrorBody() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        WSClient wsClient = mock(WSClient.class);
        WSRequest wsRequest = mock(WSRequest.class);
        WSResponse wsResponse = mock(WSResponse.class);
        when(resolver.resolve(eq("ai-service"), any(Set.class)))
                .thenReturn(Optional.of(instance("ai-1", "127.0.0.1", 9007)));
        when(wsClient.url("http://127.0.0.1:9007/api/v1/ai/conversations/7/messages")).thenReturn(wsRequest);
        when(wsRequest.setRequestTimeout(30000)).thenReturn(wsRequest);
        when(wsRequest.addHeader(anyString(), anyString())).thenReturn(wsRequest);
        when(wsRequest.execute("POST")).thenReturn(CompletableFuture.completedFuture(wsResponse));
        when(wsResponse.getStatus()).thenReturn(503);
        when(wsResponse.getBody()).thenReturn("{\"success\":false,\"code\":\"AI_SERVICE_UNAVAILABLE\",\"message\":\"Gemini offline\"}");
        when(wsResponse.getContentType()).thenReturn("application/json");
        when(wsResponse.getHeaders()).thenReturn(Map.of());

        GatewayController controller = aiController(resolver, wsClient);
        Http.Request request = fakeRequest("POST", "/api/ai/conversations/7/messages")
                .header("Authorization", "Bearer " + token("SP", List.of(1)))
                .bodyJson(Json.parse("{\"content\":\"Quy trình FEFO?\"}"))
                .build();

        Result result = controller.proxy(request, "ai/conversations/7/messages").toCompletableFuture().join();
        JsonNode body = Json.parse(contentAsString(result));

        assertThat(result.status()).isEqualTo(503);
        assertThat(body.path("code").asText()).isEqualTo("AI_SERVICE_UNAVAILABLE");
        verify(wsRequest).setRequestTimeout(30000);
        verify(resolver, org.mockito.Mockito.times(1)).resolve(eq("ai-service"), any(Set.class));
        verify(wsRequest, org.mockito.Mockito.times(1)).execute("POST");
    }

    @Test
    void aiPassthroughErrorsPreserve400And403And404BodiesAndForwardRawMultipart() {
        ServiceResolver resolver = mock(ServiceResolver.class);
        WSClient wsClient = mock(WSClient.class);
        WSRequest wsRequest = mock(WSRequest.class);
        WSResponse wsResponse = mock(WSResponse.class);
        when(resolver.resolve(eq("ai-service"), any(Set.class)))
                .thenReturn(Optional.of(instance("ai-1", "127.0.0.1", 9007)));
        when(wsClient.url("http://127.0.0.1:9007/api/v1/ai/knowledge/documents")).thenReturn(wsRequest);
        when(wsRequest.setRequestTimeout(30000)).thenReturn(wsRequest);
        when(wsRequest.addHeader(anyString(), anyString())).thenReturn(wsRequest);
        when(wsRequest.execute("POST")).thenReturn(CompletableFuture.completedFuture(wsResponse));
        when(wsResponse.getStatus()).thenReturn(403);
        when(wsResponse.getBody()).thenReturn("{\"success\":false,\"code\":\"BRANCH_REQUIRED\",\"message\":\"Select branch\"}");
        when(wsResponse.getContentType()).thenReturn("application/json");
        when(wsResponse.getHeaders()).thenReturn(Map.of());

        byte[] multipartBytes = "--b\r\nContent-Disposition: form-data; name=\"title\"\r\n\r\nSOP\r\n--b--\r\n"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        GatewayController controller = aiController(resolver, wsClient);
        Http.Request request = fakeRequest("POST", "/api/ai/knowledge/documents")
                .header("Authorization", "Bearer " + token("AD", List.of(1)))
                .header("Content-Type", "multipart/form-data; boundary=b")
                .bodyRaw(multipartBytes)
                .build();

        Result result = controller.proxy(request, "ai/knowledge/documents").toCompletableFuture().join();
        JsonNode body = Json.parse(contentAsString(result));

        assertThat(result.status()).isEqualTo(403);
        assertThat(body.path("code").asText()).isEqualTo("BRANCH_REQUIRED");
        verify(wsRequest).setBody(any(Source.class));
    }

    private GatewayController aiController(ServiceResolver resolver, WSClient wsClient) {
        Config config = ConfigFactory.parseString(
                "gateway.timeout-ms=1000\n"
                        + "gateway.max-attempts=3\n"
                        + "gateway.routes=[{public-prefix=\"/api/ai\", service-name=\"ai-service\", upstream-prefix=\"/api/v1/ai\", timeout-ms=30000, no-retry-methods=[\"POST\", \"PUT\"], passthrough-errors=true}]\n"
                        + "gateway.public-routes=[]\n"
                        + "gateway.role-rules=["
                        + "{path-prefix=\"/api/ai/knowledge\", methods=[\"GET\",\"POST\",\"PUT\",\"PATCH\",\"DELETE\"], roles=[\"AD\"]},"
                        + "{path-prefix=\"/api/ai\", methods=[\"GET\",\"POST\",\"PUT\",\"PATCH\",\"DELETE\"], roles=[\"AD\",\"WH\",\"SP\"]}"
                        + "]\n"
                        + "jwt.secret=\"" + SECRET + "\"\n"
                        + "jwt.issuer=\"auth-service-test\"\n"
                        + "jwt.audience=\"pharmacy-services-test\"\n"
                        + "jwt.clock-skew-seconds=0");
        return new GatewayController(
                resolver,
                wsClient,
                new GatewayRouteConfig(config),
                new GatewayJwtVerifier(config),
                config);
    }

    private GatewayController controller(ServiceResolver resolver, WSClient wsClient) {
        Config config = ConfigFactory.parseString(
                "gateway.timeout-ms=1000\n"
                        + "gateway.max-attempts=2\n"
                        + "gateway.routes=[{public-prefix=\"/api/sales\", service-name=\"sales-service\", upstream-prefix=\"\"}]\n"
                        + "gateway.public-routes=[]\n"
                        + "gateway.role-rules=[{path-prefix=\"/api/sales\", methods=[\"GET\", \"POST\"], roles=[\"AD\", \"SP\"]}]\n"
                        + "jwt.secret=\"" + SECRET + "\"\n"
                        + "jwt.issuer=\"auth-service-test\"\n"
                        + "jwt.audience=\"pharmacy-services-test\"\n"
                        + "jwt.clock-skew-seconds=0");
        return new GatewayController(
                resolver,
                wsClient,
                new GatewayRouteConfig(config),
                new GatewayJwtVerifier(config),
                config);
    }

    private Http.Request protectedSalesRequest(String requestId) {
        return fakeRequest("GET", "/api/sales/shifts/current")
                .header("Authorization", "Bearer " + token("SP", List.of(3)))
                .header("X-Request-Id", requestId)
                .build();
    }

    private void assertErrorEnvelope(JsonNode body, String code, String requestId) {
        assertThat(body.path("success").asBoolean()).isFalse();
        assertThat(body.path("code").asText()).isEqualTo(code);
        assertThat(body.path("message").asText()).isNotBlank();
        assertThat(body.path("requestId").asText()).isEqualTo(requestId);
        assertThat(body.size()).isEqualTo(4);
    }

    private String token(String role, List<Integer> branches) {
        return JWT.create()
                .withSubject("42")
                .withClaim("userId", 42)
                .withClaim("role", role)
                .withClaim("branch_ids", branches)
                .withClaim("current_branch_id", branches.get(0))
                .withIssuer("auth-service-test")
                .withAudience("pharmacy-services-test")
                .withExpiresAt(Date.from(Instant.now().plusSeconds(120)))
                .sign(Algorithm.HMAC256(SECRET));
    }

    private HealthService instance(String id, String address, int port) {
        HealthService.Service service = new HealthService.Service();
        service.setId(id);
        service.setAddress(address);
        service.setPort(port);
        HealthService instance = new HealthService();
        instance.setService(service);
        return instance;
    }
}
