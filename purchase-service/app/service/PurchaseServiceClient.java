package service;

import com.ecwid.consul.v1.ConsulClient;
import com.ecwid.consul.v1.QueryParams;
import com.ecwid.consul.v1.catalog.model.CatalogService;
import com.fasterxml.jackson.databind.JsonNode;
import exception.PurchaseException;
import play.libs.Json;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Singleton
public class PurchaseServiceClient {
    private final ConsulClient consulClient;
    private final HttpClient httpClient;

    @Inject
    public PurchaseServiceClient(ConsulClient consulClient) {
        this.consulClient = consulClient;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    PurchaseServiceClient() {
        this.consulClient = null;
        this.httpClient = null;
    }

    public boolean exists(String serviceName, String path) {
        JsonNode response = send(serviceName, path, "GET", null);
        JsonNode exists = response.get("exists");
        if (exists == null || !exists.isBoolean()) {
            throw new PurchaseException(502, "Invalid reference response from " + serviceName);
        }
        return exists.asBoolean();
    }

    public JsonNode get(String serviceName, String path) {
        JsonNode response = send(serviceName, path, "GET", null);
        JsonNode data = response.get("data");
        if (data == null || !data.isObject()) {
            throw new PurchaseException(502, "Invalid response from " + serviceName);
        }
        return data;
    }

    public void post(String serviceName, String path, JsonNode body) {
        send(serviceName, path, "POST", body);
    }

    private JsonNode send(String serviceName, String path, String method, JsonNode body) {
        String baseUrl = discover(serviceName);
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(8))
                    .header("Accept", "application/json");
            if (body == null) {
                request.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                request.header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(Json.stringify(body)));
            }
            HttpResponse<String> response = httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 404) throw new PurchaseException(404, "Referenced resource not found");
            if (response.statusCode() == 400 || response.statusCode() == 409) {
                throw new PurchaseException(response.statusCode(), errorMessage(response.body()));
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new PurchaseException(503, serviceName + " returned HTTP " + response.statusCode());
            }
            try {
                return Json.parse(response.body());
            } catch (RuntimeException e) {
                throw new PurchaseException(502, "Invalid JSON response from " + serviceName);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PurchaseException(503, "Request to " + serviceName + " was interrupted");
        } catch (IOException | IllegalArgumentException e) {
            throw new PurchaseException(503, "Unable to reach " + serviceName);
        }
    }

    private String discover(String serviceName) {
        try {
            List<CatalogService> instances = consulClient
                    .getCatalogService(serviceName, QueryParams.DEFAULT).getValue();
            if (instances == null || instances.isEmpty()) {
                throw new PurchaseException(503, serviceName + " is not registered in Consul");
            }
            CatalogService instance = instances.get(ThreadLocalRandom.current().nextInt(instances.size()));
            String host = instance.getServiceAddress();
            if (host == null || host.isBlank() || instance.getServicePort() <= 0) {
                throw new PurchaseException(503, "Consul returned an invalid instance for " + serviceName);
            }
            return "http://" + host + ":" + instance.getServicePort();
        } catch (PurchaseException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new PurchaseException(503, "Unable to discover " + serviceName + " in Consul");
        }
    }

    private String errorMessage(String responseBody) {
        try {
            JsonNode error = Json.parse(responseBody).get("error");
            return error == null ? "Service request was rejected" : error.asText();
        } catch (RuntimeException e) {
            return "Service request was rejected";
        }
    }
}
