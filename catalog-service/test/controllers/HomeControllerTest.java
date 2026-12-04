package controllers;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.junit.Test;
import play.libs.Json;
import play.Application;
import play.inject.guice.GuiceApplicationBuilder;
import play.mvc.Http;
import play.mvc.Result;
import play.test.WithApplication;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static play.mvc.Http.Status.OK;
import static play.mvc.Http.Status.UNAUTHORIZED;
import static play.test.Helpers.GET;
import static play.test.Helpers.contentAsString;
import static play.test.Helpers.route;

public class HomeControllerTest extends WithApplication {
    private static final String JWT_SECRET = "test-jwt-secret-at-least-32-bytes-long";

    @Override
    protected Application provideApplication() {
        return new GuiceApplicationBuilder()
                .configure("play.http.secret.key", "auth-test-application-secret-key-32-bytes")
                .configure("jwt.secret", JWT_SECRET)
                .configure("jwt.issuer", "test-issuer")
                .configure("jwt.audience", "test-audience")
                .configure("jwt.clock-skew-seconds", 0)
                .configure("db.default.driver", "org.h2.Driver")
                .configure("db.default.url", "jdbc:h2:mem:catalog_home_test;MODE=MSSQLServer;DB_CLOSE_DELAY=-1")
                .configure("db.default.username", "sa")
                .configure("db.default.password", "")
                .configure("db.default.hikaricp.initializationFailTimeout", -1)
                .build();
    }

    @Test
    public void testIndex() {
        Http.RequestBuilder request = new Http.RequestBuilder()
                .method(GET)
                .uri("/")
                .header("Authorization", "Bearer " + createToken());

        Result result = route(app, request);
        assertEquals(OK, result.status());
    }

    @Test
    public void protectedRouteRejectsMissingTokenWithStandardError() {
        Result result = route(app, new Http.RequestBuilder().method(GET).uri("/"));

        assertEquals(UNAUTHORIZED, result.status());
        var body = Json.parse(contentAsString(result));
        assertFalse(body.get("success").asBoolean());
        assertEquals("UNAUTHORIZED", body.get("code").asText());
        assertEquals("A valid Bearer token is required", body.get("message").asText());
        assertFalse(body.get("requestId").asText().isBlank());
    }

    @Test
    public void healthRouteDoesNotRequireToken() {
        Result result = route(app, new Http.RequestBuilder().method(GET).uri("/health"));

        assertEquals(OK, result.status());
    }

    @Test
    public void protectedRouteRejectsInvalidToken() {
        Result result = route(app, new Http.RequestBuilder()
                .method(GET)
                .uri("/")
                .header("Authorization", "Bearer invalid"));

        assertEquals(UNAUTHORIZED, result.status());
    }

    private String createToken() {
        Instant now = Instant.now();
        return JWT.create()
                .withIssuer("test-issuer")
                .withAudience("test-audience")
                .withSubject("17")
                .withClaim("userId", 17)
                .withClaim("role", "AD")
                .withClaim("branch_ids", List.of(1, 2))
                .withIssuedAt(Date.from(now))
                .withExpiresAt(Date.from(now.plusSeconds(600)))
                .sign(Algorithm.HMAC256(JWT_SECRET));
    }

}
