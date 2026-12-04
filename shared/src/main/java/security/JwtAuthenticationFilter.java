package security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import play.libs.Json;
import play.libs.typedmap.TypedKey;
import play.mvc.Filter;
import play.mvc.Http;
import play.mvc.Result;
import org.apache.pekko.stream.Materializer;

import javax.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;

public final class JwtAuthenticationFilter extends Filter {
    private static final Set<String> ALLOWED_ROLES = Set.of("AD", "WH", "SP");
    private static final TypedKey<String> REQUEST_ID = BranchContext.REQUEST_ID;

    private final JWTVerifier verifier;
    private final List<String> publicPathPrefixes;
    private final List<PublicRoute> publicRoutes;
    private final Set<String> allowedRoles;

    @Inject
    public JwtAuthenticationFilter(Materializer materializer, Config config) {
        super(materializer);
        String secret = required(config, "jwt.secret");
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must be at least 32 bytes");
        }
        this.verifier = JWT.require(Algorithm.HMAC256(secret))
                .withIssuer(required(config, "jwt.issuer"))
                .withAudience(required(config, "jwt.audience"))
                .acceptLeeway(config.getLong("jwt.clock-skew-seconds"))
                .build();
        this.publicPathPrefixes = config.getStringList("security.jwt.public-path-prefixes");
        this.publicRoutes = config.getConfigList("security.jwt.public-routes").stream()
                .map(route -> new PublicRoute(
                        route.getString("path"),
                        route.getStringList("methods")))
                .toList();
        this.allowedRoles = config.hasPath("security.jwt.allowed-roles")
                ? Set.copyOf(config.getStringList("security.jwt.allowed-roles"))
                : ALLOWED_ROLES;
        if (allowedRoles.isEmpty() || !ALLOWED_ROLES.containsAll(allowedRoles)) {
            throw new IllegalArgumentException("security.jwt.allowed-roles contains an invalid role");
        }
    }

    @Override
    public CompletionStage<Result> apply(
            Function<Http.RequestHeader, CompletionStage<Result>> next,
            Http.RequestHeader requestHeader) {
        String requestId = requestHeader.header("X-Request-Id")
                .filter(this::isValidRequestId)
                .orElseGet(() -> UUID.randomUUID().toString());
        Http.RequestHeader requestWithId = requestHeader.addAttr(REQUEST_ID, requestId);

        if (isPublic(requestHeader.path(), requestHeader.method())) {
            return withRequestId(next.apply(requestWithId), requestId);
        }

        String token = bearerToken(requestHeader);
        if (token == null) {
            return unauthorized(requestId);
        }

        try {
            JwtIdentity identity = readIdentity(verifier.verify(token));
            if (!allowedRoles.contains(identity.getRole())) {
                return forbidden(requestId);
            }
            BranchContext branchContext = BranchContext.resolve(identity, requestWithId);
            Http.RequestHeader authenticated = requestWithId.addAttr(
                    JwtIdentity.REQUEST_IDENTITY,
                    identity).addAttr(
                    BranchContext.REQUEST_CONTEXT,
                    branchContext);
            return withRequestId(next.apply(authenticated), requestId);
        } catch (BranchContext.BranchContextException exception) {
            return branchError(requestId, exception);
        } catch (JWTVerificationException | IllegalArgumentException exception) {
            return unauthorized(requestId);
        }
    }

    private JwtIdentity readIdentity(DecodedJWT jwt) {
        if (jwt.getExpiresAt() == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            throw new IllegalArgumentException("JWT is missing required identity claims");
        }
        int userId = Integer.parseInt(jwt.getSubject());
        Integer claimedUserId = jwt.getClaim("userId").asInt();
        String role = jwt.getClaim("role").asString();
        List<Integer> branchIds = jwt.getClaim("branch_ids").asList(Integer.class);
        Integer currentBranchId = jwt.getClaim("current_branch_id").isNull()
                ? null
                : jwt.getClaim("current_branch_id").asInt();

        if (userId < 1 || claimedUserId == null || claimedUserId != userId
                || role == null || !ALLOWED_ROLES.contains(role)
                || branchIds == null
                || branchIds.stream().anyMatch(branchId -> branchId == null || branchId < 1)
                || new HashSet<>(branchIds).size() != branchIds.size()
                || (currentBranchId != null && !branchIds.contains(currentBranchId))) {
            throw new IllegalArgumentException("JWT contains invalid identity claims");
        }
        return new JwtIdentity(userId, role, branchIds, currentBranchId);
    }

    private boolean isPublic(String path, String method) {
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }
        if (publicPathPrefixes.stream().anyMatch(prefix -> matchesPathPrefix(path, prefix))) {
            return true;
        }
        return publicRoutes.stream().anyMatch(route ->
                route.path.equals(path) && route.methods.contains(method.toUpperCase()));
    }

    private static boolean matchesPathPrefix(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix.endsWith("/") ? prefix : prefix + "/");
    }

    private static String bearerToken(Http.RequestHeader request) {
        return request.header("Authorization")
                .filter(value -> value.regionMatches(true, 0, "Bearer ", 0, 7))
                .map(value -> value.substring(7).trim())
                .filter(value -> !value.isEmpty())
                .orElse(null);
    }

    private CompletionStage<Result> unauthorized(String requestId) {
        ObjectNode body = Json.newObject();
        body.put("success", false);
        body.put("code", "UNAUTHORIZED");
        body.put("message", "A valid Bearer token is required");
        body.put("requestId", requestId);
        return java.util.concurrent.CompletableFuture.completedFuture(
                play.mvc.Results.status(Http.Status.UNAUTHORIZED, body)
                        .as("application/json")
                        .withHeader("X-Request-Id", requestId));
    }

    private CompletionStage<Result> forbidden(String requestId) {
        ObjectNode body = Json.newObject();
        body.put("success", false);
        body.put("code", "FORBIDDEN");
        body.put("message", "The user's role cannot access this service");
        body.put("requestId", requestId);
        return java.util.concurrent.CompletableFuture.completedFuture(
                play.mvc.Results.status(Http.Status.FORBIDDEN, body)
                        .as("application/json")
                        .withHeader("X-Request-Id", requestId));
    }

    private CompletionStage<Result> branchError(
            String requestId,
            BranchContext.BranchContextException exception) {
        ObjectNode body = Json.newObject();
        body.put("success", false);
        body.put("code", exception.code());
        body.put("message", exception.getMessage());
        body.put("requestId", requestId);
        return java.util.concurrent.CompletableFuture.completedFuture(
                play.mvc.Results.status(exception.status(), body)
                        .as("application/json")
                        .withHeader("X-Request-Id", requestId));
    }

    private CompletionStage<Result> withRequestId(
            CompletionStage<Result> response,
            String requestId) {
        return response.thenApply(result -> result.withHeader("X-Request-Id", requestId));
    }

    private boolean isValidRequestId(String requestId) {
        return requestId.length() <= 128 && requestId.matches("[A-Za-z0-9._:-]+");
    }

    private static String required(Config config, String path) {
        if (!config.hasPath(path) || config.getString(path).isBlank()) {
            throw new IllegalArgumentException("Required JWT configuration is missing: " + path);
        }
        return config.getString(path);
    }

    private static final class PublicRoute {
        private final String path;
        private final Set<String> methods;

        private PublicRoute(String path, List<String> methods) {
            this.path = path;
            this.methods = methods.stream()
                    .map(String::toUpperCase)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
        }
    }
}
