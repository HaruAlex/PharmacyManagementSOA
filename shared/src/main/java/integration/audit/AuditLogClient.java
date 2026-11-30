package integration.audit;

import com.ecwid.consul.v1.health.model.HealthService;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import integration.consul.ConsulServiceResolver;
import integration.consul.ServiceResolver;
import play.libs.Json;
import play.mvc.Http;
import security.BranchContext;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

@Singleton
public final class AuditLogClient {
    private static final Logger LOGGER = Logger.getLogger(AuditLogClient.class.getName());

    private final ServiceResolver resolver;
    private final String serviceName;
    private final String endpointPath;
    private final String serviceToken;
    private final int timeoutMillis;
    private final HttpClient httpClient;

    @Inject
    public AuditLogClient(ServiceResolver resolver, Config config) {
        this.resolver = resolver;
        this.serviceName = config.getString("audit.service.name");
        this.endpointPath = normalizePath(config.getString("audit.service.path"));
        this.timeoutMillis = config.getInt("audit.service.timeout-ms");
        this.serviceToken = config.hasPath("audit.service.token")
                ? config.getString("audit.service.token")
                : null;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(timeoutMillis))
                .build();
    }

    public void record(
            Http.RequestHeader originalRequest,
            String actionCode,
            String entityName,
            Long entityId,
            String details) {
        String requestId = requestId(originalRequest);
        String authorization = originalRequest.header("Authorization").orElse(null);
        if (authorization == null || authorization.isBlank()) {
            logFailure(actionCode, requestId, "missing user JWT");
            return;
        }

        try {
            Optional<HealthService> instance = resolver.resolve(serviceName);
            if (instance.isEmpty()) {
                logFailure(actionCode, requestId, "no healthy Auth Service instance");
                return;
            }

            ObjectNode body = Json.newObject();
            body.put("actionCode", actionCode);
            body.put("entityName", entityName);
            if (entityId == null) {
                body.putNull("entityId");
            } else {
                body.put("entityId", entityId);
            }
            if (details == null) {
                body.putNull("details");
            } else {
                body.put("details", details);
            }

            String url = ConsulServiceResolver.baseUrl(instance.get()) + endpointPath;
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofMillis(timeoutMillis))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json")
                    .header("Authorization", authorization)
                    .header("X-Request-Id", requestId)
                    .POST(HttpRequest.BodyPublishers.ofString(Json.stringify(body), StandardCharsets.UTF_8));
            originalRequest.header("X-Branch-Id")
                    .ifPresent(value -> request.header("X-Branch-Id", value));
            if (serviceToken != null && !serviceToken.isBlank()) {
                request.header("X-Audit-Service-Token", serviceToken);
            }

            HttpResponse<String> response = httpClient.send(
                    request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                logFailure(actionCode, requestId, "Auth Service returned HTTP " + response.statusCode());
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            logFailure(actionCode, requestId, "interrupted while writing audit event");
        } catch (IOException | RuntimeException exception) {
            logFailure(actionCode, requestId,
                    "audit request failed (" + exception.getClass().getSimpleName() + ")");
        }
    }

    private String requestId(Http.RequestHeader request) {
        return request.attrs().getOptional(BranchContext.REQUEST_ID)
                .orElseGet(() -> request.header("X-Request-Id")
                        .filter(value -> value.length() <= 128 && value.matches("[A-Za-z0-9._:-]+"))
                        .orElseGet(() -> UUID.randomUUID().toString()));
    }

    private static String normalizePath(String path) {
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("audit.service.path must not be empty");
        }
        String normalized = path.startsWith("/") ? path : "/" + path;
        if (normalized.contains("://") || normalized.contains("..")) {
            throw new IllegalArgumentException("audit.service.path must be a local service path");
        }
        return normalized;
    }

    private static void logFailure(String actionCode, String requestId, String reason) {
        LOGGER.log(Level.WARNING,
                "Audit event was not recorded: actionCode={0}, requestId={1}, reason={2}",
                new Object[]{actionCode, requestId, reason});
    }
}
