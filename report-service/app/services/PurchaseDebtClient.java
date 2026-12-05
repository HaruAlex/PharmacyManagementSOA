package services;

import com.ecwid.consul.v1.ConsulClient;
import com.ecwid.consul.v1.QueryParams;
import com.ecwid.consul.v1.catalog.model.CatalogService;
import play.libs.ws.WSClient;
import play.libs.ws.WSRequest;
import play.libs.ws.WSResponse;
import play.mvc.Http;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

@Singleton
public class PurchaseDebtClient {
    private final ConsulClient consulClient;
    private final WSClient wsClient;

    @Inject
    public PurchaseDebtClient(ConsulClient consulClient, WSClient wsClient) {
        this.consulClient = consulClient;
        this.wsClient = wsClient;
    }

    public CompletionStage<WSResponse> getDebts(Http.Request request) {
        try {
            List<CatalogService> services = consulClient
                    .getCatalogService("purchase-service", QueryParams.DEFAULT).getValue();
            if (services == null || services.isEmpty()) {
                return failed(new IllegalStateException("purchase-service is not registered in Consul"));
            }
            CatalogService selected = services.get(0);
            if (selected.getServiceAddress() == null || selected.getServiceAddress().isBlank()
                    || selected.getServicePort() <= 0) {
                return failed(new IllegalStateException("purchase-service has an invalid Consul registration"));
            }
            String uri = request.uri();
            int queryStart = uri.indexOf('?');
            String query = queryStart < 0 ? "" : uri.substring(queryStart);
            String url = "http://" + selected.getServiceAddress() + ":" + selected.getServicePort()
                    + "/api/v1/purchase/debts" + query;
            WSRequest builder = wsClient.url(url)
                    .setRequestTimeout(10000)
                    .setHeader("Authorization", request.header("Authorization").orElse(""));
            request.header("X-Branch-Id").ifPresent(value -> builder.setHeader("X-Branch-Id", value));
            request.header("X-Request-Id").ifPresent(value -> builder.setHeader("X-Request-Id", value));
            return builder.get();
        } catch (Exception e) {
            return failed(e);
        }
    }

    private <T> CompletionStage<T> failed(Throwable error) {
        CompletableFuture<T> future = new CompletableFuture<>();
        future.completeExceptionally(error);
        return future;
    }
}
