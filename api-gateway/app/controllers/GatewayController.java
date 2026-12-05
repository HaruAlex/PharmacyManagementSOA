package controllers;

import play.mvc.*;
import play.Logger;
import com.ecwid.consul.v1.ConsulClient;
import com.ecwid.consul.v1.QueryParams;
import com.ecwid.consul.v1.catalog.model.CatalogService;
import play.libs.ws.WSClient;
import play.libs.Json;
import play.libs.ws.WSRequest;
import play.libs.ws.WSResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import security.AuthorizationException;
import security.RequestSecurity;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * API Gateway Controller - Forward requests tới microservices qua Consul service discovery
 * Với retry logic - nếu 1 instance fail, tự động retry với instance khác
 */
@Singleton
public class GatewayController extends Controller {
    
    private final ConsulClient consulClient;
    private final WSClient wsClient;
    private final Config config;
    private final Random random = new Random();
    
    @Inject
    public GatewayController(ConsulClient consulClient, WSClient wsClient, Config config) {
        this.consulClient = consulClient;
        this.wsClient = wsClient;
        this.config = config;
    }
    
    public CompletionStage<Result> proxyAuth(String path) {
        return proxyToService("auth-service", path);
    }
    
    public CompletionStage<Result> proxyCatalog(String path) {
        return proxyToService("catalog-service", path);
    }
    
    public CompletionStage<Result> proxyInventory(String path) {
        return proxyToService("inventory-service", path);
    }
    
    public CompletionStage<Result> proxyPurchase(String path) {
        return proxyToService("purchase-service", path);
    }
    
    public CompletionStage<Result> proxySales(String path) {
        return proxyToService("sales-service", path);
    }
    
    public CompletionStage<Result> proxyReport(String path) {
        return proxyToService("report-service", path);
    }

    public CompletionStage<Result> proxyV1Auth(String routePath, Http.Request request) {
        String path = request.path();
        if ("/api/v1/auth/login".equals(path)) {
            if (!"POST".equalsIgnoreCase(request.method())) {
                return CompletableFuture.completedFuture(apiError(405, "METHOD_NOT_ALLOWED", "Login requires POST"));
            }
        } else {
            try {
                RequestSecurity.authenticate(request, jwtSecret());
            } catch (Exception e) {
                return CompletableFuture.completedFuture(failure(e));
            }
        }
        return proxyV1ToService("auth-service", request);
    }

    public CompletionStage<Result> proxyV1Purchase(String routePath, Http.Request request) {
        try {
            RequestSecurity.Principal principal = RequestSecurity.authenticate(request, jwtSecret());
            if (request.path().startsWith("/api/v1/purchase/payments")) {
                if (!principal.isAdmin()) {
                    throw new AuthorizationException(403, "ADMIN_REQUIRED", "Only administrators can manage supplier payments");
                }
            } else {
                RequestSecurity.requirePermission(principal, "PURCHASE_MANAGE");
                validateBranchScope(request, principal);
            }
        } catch (Exception e) {
            return CompletableFuture.completedFuture(failure(e));
        }
        return proxyV1ToService("purchase-service", request);
    }

    public CompletionStage<Result> proxyV1Report(String routePath, Http.Request request) {
        try {
            RequestSecurity.Principal principal = RequestSecurity.authenticate(request, jwtSecret());
            RequestSecurity.requirePermission(principal, "REPORT_VIEW");
            validateBranchScope(request, principal);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(failure(e));
        }
        return proxyV1ToService("report-service", request);
    }

    private CompletionStage<Result> proxyV1ToService(String serviceName, Http.Request request) {
        try {
            List<CatalogService> services = consulClient.getCatalogService(serviceName, QueryParams.DEFAULT).getValue();
            if (services == null || services.isEmpty()) {
                return CompletableFuture.completedFuture(apiError(503, "SERVICE_UNAVAILABLE",
                        serviceName + " is not registered in Consul"));
            }
            CatalogService selected = services.get(random.nextInt(services.size()));
            if (selected.getServiceAddress() == null || selected.getServiceAddress().isBlank()
                    || selected.getServicePort() <= 0) {
                return CompletableFuture.completedFuture(apiError(503, "SERVICE_UNAVAILABLE",
                        serviceName + " has an invalid Consul registration"));
            }
            String url = "http://" + selected.getServiceAddress() + ":" + selected.getServicePort() + request.uri();
            WSRequest outgoing = wsClient.url(url).setRequestTimeout(10000);
            forwardHeader(request, outgoing, "Authorization");
            forwardHeader(request, outgoing, "Content-Type");
            forwardHeader(request, outgoing, "Accept");
            forwardHeader(request, outgoing, "X-Branch-Id");
            forwardHeader(request, outgoing, "X-Request-Id");
            forwardHeader(request, outgoing, "Idempotency-Key");

            JsonNode body = request.body().asJson();
            CompletionStage<WSResponse> call;
            if (body != null) {
                switch (request.method().toUpperCase()) {
                    case "POST": call = outgoing.post(body); break;
                    case "PUT": call = outgoing.put(body); break;
                    case "PATCH": call = outgoing.patch(body); break;
                    default: call = outgoing.execute(request.method());
                }
            } else {
                call = outgoing.execute(request.method());
            }
            return call.handle((response, error) -> {
                if (error != null) {
                    Logger.error("Gateway proxy request failed for " + serviceName, error);
                    return apiError(503, "SERVICE_UNAVAILABLE", serviceName + " is temporarily unavailable");
                }
                String contentType = response.getContentType();
                Result result = Results.status(response.getStatus(), response.getBody());
                return result.as(contentType == null ? "application/json" : contentType)
                        .withHeader("X-Served-By", selected.getServiceId());
            });
        } catch (Exception e) {
            Logger.error("Gateway could not route request to " + serviceName, e);
            return CompletableFuture.completedFuture(apiError(503, "SERVICE_UNAVAILABLE",
                    serviceName + " is temporarily unavailable"));
        }
    }

    private void validateBranchScope(Http.Request request, RequestSecurity.Principal principal) {
        String branch = request.header("X-Branch-Id").orElse(null);
        if (branch == null && !principal.isAdmin()) {
            RequestSecurity.requireBranch(request, principal, false);
            return;
        }
        if (branch != null) RequestSecurity.requireBranch(request, principal, false);
        String requested = request.getQueryString("branchId");
        if (requested != null && !requested.isBlank()) {
            int requestedBranch;
            try {
                requestedBranch = Integer.parseInt(requested);
            } catch (NumberFormatException e) {
                throw new AuthorizationException(400, "INVALID_BRANCH", "branchId must be an integer");
            }
            if (requestedBranch <= 0) {
                throw new AuthorizationException(400, "INVALID_BRANCH", "branchId must be positive");
            }
            if (branch != null && requestedBranch != Integer.parseInt(branch)) {
                throw new AuthorizationException(403, "BRANCH_MISMATCH", "branchId must match X-Branch-Id");
            }
            if (!principal.isAdmin() && !principal.branchIds.contains(requestedBranch)) {
                throw new AuthorizationException(403, "BRANCH_FORBIDDEN", "User is not assigned to this branch");
            }
        }
    }

    private void forwardHeader(Http.Request request, WSRequest outgoing, String name) {
        request.header(name).ifPresent(value -> outgoing.setHeader(name, value));
    }

    private String jwtSecret() {
        String secret = config.hasPath("auth.jwt.secret") ? config.getString("auth.jwt.secret") : null;
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("Set JWT_SECRET to a value of at least 32 characters");
        }
        return secret;
    }

    private Result failure(Exception exception) {
        if (exception instanceof AuthorizationException) {
            AuthorizationException e = (AuthorizationException) exception;
            return apiError(e.getStatus(), e.getCode(), e.getMessage());
        }
        if (exception instanceof IllegalStateException) {
            Logger.error("Gateway authentication configuration error", exception);
            return apiError(503, "AUTH_NOT_CONFIGURED", exception.getMessage());
        }
        Logger.error("Gateway request authorization failed", exception);
        return apiError(401, "INVALID_TOKEN", "Bearer token is invalid or expired");
    }

    private Result apiError(int status, String code, String message) {
        ObjectNode response = Json.newObject();
        response.put("success", false);
        ObjectNode error = response.putObject("error");
        error.put("code", code);
        error.put("message", message);
        return Results.status(status, response).as("application/json");
    }
    
    /**
     * Forward request tới service với retry logic
     */
    private CompletionStage<Result> proxyToService(String serviceName, String path) {
        return proxyWithRetry(serviceName, path, 0);
    }
    
    /**
     * Proxy với retry - nếu instance fail, retry với instance khác
     */
    private CompletionStage<Result> proxyWithRetry(String serviceName, String path, int attempt) {
        // Max 3 attempts
        if (attempt > 2) {
            return CompletableFuture.completedFuture(
                Results.ok("{\"error\":\"All instances unavailable after 3 attempts\"}").as("application/json")
            );
        }
        
        try {
            // Query Consul mỗi lần (không cache) để có danh sách instance mới nhất
            List<CatalogService> services = consulClient.getCatalogService(serviceName, QueryParams.DEFAULT).getValue();
            
            if (services == null || services.isEmpty()) {
                return CompletableFuture.completedFuture(
                    Results.ok("{\"error\":\"Service " + serviceName + " not found in Consul\"}").as("application/json")
                );
            }
            
            // Random load balancing - chọn random instance
            CatalogService selected = services.get(random.nextInt(services.size()));
            
            // Build target URL
            String url = String.format("http://%s:%d/%s", 
                selected.getServiceAddress(), 
                selected.getServicePort(), 
                path);
            
            String selectedId = selected.getServiceId();
            
            // Forward request với timeout
            return wsClient.url(url)
                .setRequestTimeout(5000)
                .get()
                .thenApply(wsResponse -> 
                    Results.ok(wsResponse.getBody())
                        .as("application/json")
                        .withHeader("X-Served-By", selectedId)
                )
                .exceptionally(e -> {
                    // Nếu fail, retry với instance khác
                    return proxyWithRetry(serviceName, path, attempt + 1)
                        .toCompletableFuture()
                        .join();
                });
            
        } catch (Exception e) {
            return CompletableFuture.completedFuture(
                Results.ok("{\"error\":\"Gateway error: " + e.getMessage() + "\"}").as("application/json")
            );
        }
    }
}
