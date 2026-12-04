package controllers;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.junit.Test;
import play.Application;
import play.inject.guice.GuiceApplicationBuilder;
import play.mvc.Http;
import play.mvc.Result;
import play.test.WithApplication;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static play.mvc.Http.Status.FORBIDDEN;
import static play.mvc.Http.Status.OK;
import static play.mvc.Http.Status.UNAUTHORIZED;
import static play.test.Helpers.GET;
import static play.test.Helpers.route;

public class HomeControllerTest extends WithApplication {
    private static final String JWT_SECRET = "test-jwt-secret-at-least-32-bytes-long";

    @Override
    protected Application provideApplication() {
        return new GuiceApplicationBuilder()
                .configure("play.http.secret.key", "auth-test-application-secret-key-32-bytes")
                .configure("jwt.secret", "test-jwt-secret-at-least-32-bytes-long")
                .configure("jwt.issuer", "test-issuer")
                .configure("jwt.audience", "test-audience")
                .configure("jwt.clock-skew-seconds", 0)
                .configure("db.default.url", "jdbc:sqlserver://127.0.0.1:1433;databaseName=PurchaseTest;encrypt=false")
                .configure("db.default.username", "test")
                .configure("db.default.password", "test")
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
    public void protectedRouteRejectsMissingToken() {
        Result result = route(app, new Http.RequestBuilder().method(GET).uri("/"));

        assertEquals(UNAUTHORIZED, result.status());
    }

    @Test
    public void pharmacistRoleCannotAccessPurchaseService() {
        Http.RequestBuilder request = new Http.RequestBuilder()
                .method(GET)
                .uri("/purchase-orders")
                .header("Authorization", "Bearer " + createToken("SP"));

        Result result = route(app, request);

        assertEquals(FORBIDDEN, result.status());
    }

    private String createToken() {
        return createToken("AD");
    }

    private String createToken(String role) {
        Instant now = Instant.now();
        return JWT.create()
                .withIssuer("test-issuer")
                .withAudience("test-audience")
                .withSubject("17")
                .withClaim("userId", 17)
                .withClaim("role", role)
                .withClaim("branch_ids", List.of(1))
                .withIssuedAt(Date.from(now))
                .withExpiresAt(Date.from(now.plusSeconds(600)))
                .sign(Algorithm.HMAC256(JWT_SECRET));
    }

}
