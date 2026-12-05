package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import play.Logger;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import repository.AuthRepository;
import security.JwtToken;

import javax.inject.Inject;
import javax.inject.Singleton;
import com.typesafe.config.Config;

@Singleton
public class AuthController extends Controller {
    private static final long TOKEN_LIFETIME_SECONDS = 1800;

    private final AuthRepository repository;
    private final Config config;

    @Inject
    public AuthController(AuthRepository repository, Config config) {
        this.repository = repository;
        this.config = config;
    }

    public Result login(Http.Request request) {
        JsonNode body = request.body().asJson();
        if (body == null || !body.path("username").isTextual() || !body.path("password").isTextual()) {
            return error(400, "VALIDATION_ERROR", "username and password are required");
        }

        String username = body.path("username").asText().trim();
        String password = body.path("password").asText();
        if (username.isEmpty() || password.isEmpty()) {
            return error(400, "VALIDATION_ERROR", "username and password are required");
        }

        try {
            AuthRepository.User user = repository.authenticate(username, password);
            if (user == null) return error(401, "INVALID_CREDENTIALS", "Invalid username or password");
            ObjectNode claims = Json.newObject();
            claims.put("userId", user.userId);
            claims.put("sub", Integer.toString(user.userId));
            claims.put("username", user.username);
            claims.put("fullName", user.fullName);
            claims.put("role", user.role);
            if (user.email != null) claims.put("email", user.email);
            ArrayNode branches = claims.putArray("branchIds");
            user.branchIds.forEach(branches::add);
            ArrayNode permissions = claims.putArray("permissions");
            user.permissions.forEach(permissions::add);

            String token = JwtToken.issue(claims, jwtSecret(), TOKEN_LIFETIME_SECONDS);
            ObjectNode data = Json.newObject();
            data.put("accessToken", token);
            data.put("tokenType", "Bearer");
            data.put("expiresIn", TOKEN_LIFETIME_SECONDS);
            ObjectNode profile = data.putObject("user");
            profile.put("userId", user.userId);
            profile.put("username", user.username);
            profile.put("fullName", user.fullName);
            profile.put("role", user.role);
            if (user.email != null) profile.put("email", user.email);
            ArrayNode profileBranches = profile.putArray("branchIds");
            user.branchIds.forEach(profileBranches::add);
            ArrayNode profilePermissions = profile.putArray("permissions");
            user.permissions.forEach(profilePermissions::add);

            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.set("data", data);
            return ok(response);
        } catch (IllegalStateException e) {
            Logger.error("Auth token configuration error", e);
            return error(503, "AUTH_NOT_CONFIGURED", e.getMessage());
        } catch (Exception e) {
            Logger.error("Authentication request failed", e);
            return error(503, "AUTH_SERVICE_UNAVAILABLE", "Authentication service is unavailable");
        }
    }

    public Result getProfile(Http.Request request) {
        try {
            JsonNode claims = security.RequestSecurity.authenticate(request, jwtSecret()).claims;
            ObjectNode data = Json.newObject();
            data.put("userId", claims.path("userId").asInt());
            data.put("username", claims.path("username").asText());
            data.put("fullName", claims.path("fullName").asText());
            data.put("role", claims.path("role").asText());
            if (claims.hasNonNull("email")) data.put("email", claims.path("email").asText());
            data.set("branchIds", claims.path("branchIds"));
            data.set("permissions", claims.path("permissions"));
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.set("data", data);
            return ok(response);
        } catch (security.AuthorizationException e) {
            return error(e.getStatus(), e.getCode(), e.getMessage());
        } catch (IllegalStateException e) {
            Logger.error("Auth token configuration error", e);
            return error(503, "AUTH_NOT_CONFIGURED", e.getMessage());
        }
    }

    private String jwtSecret() {
        String secret = config.hasPath("auth.jwt.secret") ? config.getString("auth.jwt.secret") : null;
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("Set JWT_SECRET to a value of at least 32 characters");
        }
        return secret;
    }

    private Result error(int status, String code, String message) {
        ObjectNode response = Json.newObject();
        response.put("success", false);
        ObjectNode error = response.putObject("error");
        error.put("code", code);
        error.put("message", message);
        return status(status, response);
    }
}
