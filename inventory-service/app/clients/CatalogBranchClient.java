package clients;

import com.fasterxml.jackson.databind.JsonNode;
import com.ecwid.consul.v1.health.model.HealthService;
import com.typesafe.config.Config;
import integration.consul.ConsulServiceResolver;
import integration.consul.ServiceResolver;
import play.libs.ws.WSClient;
import play.libs.ws.WSRequest;
import play.libs.ws.WSResponse;
import play.mvc.Http;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

@Singleton
public class CatalogBranchClient {
    private final WSClient wsClient;
    private final ServiceResolver resolver;
    private final String serviceName;
    private final String transferTargetsPath;
    private final int requestTimeoutMillis;

    @Inject
    public CatalogBranchClient(WSClient wsClient, Config config, ServiceResolver resolver) {
        this.wsClient = wsClient;
        this.resolver = resolver;
        this.serviceName = config.getString("catalog.service.name");
        this.transferTargetsPath = config.getString("catalog.service.transfer-targets-path");
        this.requestTimeoutMillis = config.getInt("catalog.service.timeout-ms");
    }

    public CompletionStage<Boolean> isActiveTransferTarget(int targetBranchId, Http.RequestHeader originalRequest) {
        Optional<HealthService> instance = resolver.resolve(serviceName);
        if (instance.isEmpty()) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("No healthy Catalog Service instance is available"));
        }

        String path = transferTargetsPath.startsWith("/")
                ? transferTargetsPath
                : "/" + transferTargetsPath;
        String url = ConsulServiceResolver.baseUrl(instance.get()) + path;
        WSRequest request = wsClient.url(url).setRequestTimeout(requestTimeoutMillis);
        originalRequest.header("Authorization").ifPresent(value -> request.addHeader("Authorization", value));
        originalRequest.header("X-Branch-Id").ifPresent(value -> request.addHeader("X-Branch-Id", value));
        originalRequest.header("X-Request-Id").ifPresent(value -> request.addHeader("X-Request-Id", value));

        return request.get().thenApply(response -> containsActiveTarget(response, targetBranchId));
    }

    private boolean containsActiveTarget(WSResponse response, int targetBranchId) {
        if (response.getStatus() < 200 || response.getStatus() >= 300) {
            throw new IllegalStateException(
                    "Catalog Service returned HTTP " + response.getStatus() + " for transfer-target lookup");
        }
        JsonNode body = response.asJson();
        JsonNode items = body == null || !body.isObject() ? null : body.get("items");
        if (items == null || !items.isArray()) {
            throw new IllegalStateException("Catalog transfer-target response must contain an items array");
        }
        for (JsonNode item : items) {
            JsonNode id = item.isObject() ? item.get("id") : null;
            JsonNode status = item.isObject() ? item.get("status") : null;
            if (id == null || !id.isIntegralNumber() || !id.canConvertToInt()
                    || status == null || !status.isTextual()) {
                throw new IllegalStateException("Catalog returned an invalid transfer-target entry");
            }
            if (id.intValue() == targetBranchId && "ACTIVE".equalsIgnoreCase(status.textValue())) {
                return true;
            }
        }
        return false;
    }
}
