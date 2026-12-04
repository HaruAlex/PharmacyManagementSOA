package filters;

import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;
import org.apache.pekko.stream.Materializer;
import org.junit.jupiter.api.Test;
import play.mvc.Http;
import play.mvc.Result;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static play.test.Helpers.fakeRequest;
import static play.mvc.Results.ok;

class RequestResponseLoggingFilterTest {
    @Test
    void preservesUpstreamInstanceAndAddsGatewayInstanceOnlyWhenMissing() {
        Config config = ConfigFactory.parseString(
                "service.name=\"api-gateway\"\n"
                        + "service.address=\"127.0.0.1\"\n"
                        + "service.port=9000\n"
                        + "service.instance.id=\"api-gateway-test\"");
        RequestResponseLoggingFilter filter =
                new RequestResponseLoggingFilter(mock(Materializer.class), config);
        Http.Request request = fakeRequest("GET", "/api/inventory/lots")
                .header("X-Request-Id", "req-filter")
                .build();

        Result upstreamResponse = filter.apply(
                        ignored -> CompletableFuture.completedFuture(
                                ok().withHeader("X-Served-By", "inventory-service-127.0.0.1-9003")),
                        request)
                .toCompletableFuture()
                .join();
        Result localResponse = filter.apply(
                        ignored -> CompletableFuture.completedFuture(ok()),
                        request)
                .toCompletableFuture()
                .join();

        assertThat(upstreamResponse.headers().get("X-Served-By"))
                .isEqualTo("inventory-service-127.0.0.1-9003");
        assertThat(upstreamResponse.headers().get("X-Request-Id")).isEqualTo("req-filter");
        assertThat(localResponse.headers().get("X-Served-By")).isEqualTo("api-gateway-test");
    }
}
