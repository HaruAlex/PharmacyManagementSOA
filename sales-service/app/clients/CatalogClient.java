package clients;

import com.ecwid.consul.v1.health.model.HealthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.typesafe.config.Config;
import integration.consul.ConsulServiceResolver;
import integration.consul.ServiceDiscoveryException;
import integration.consul.ServiceResolver;
import play.libs.Json;
import play.mvc.Http;
import security.SalesBranchSupport;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Singleton
public class CatalogClient {
    private final ServiceResolver resolver;
    private final String serviceName;
    private final String apiPrefix;

    @Inject
    public CatalogClient(ServiceResolver resolver, Config config) {
        this.resolver = resolver;
        this.serviceName = config.getString("catalog.service.name");
        this.apiPrefix = config.getString("catalog.service.api-prefix");
    }

    public DrugInfo getDrug(long drugId, long branchId, Http.RequestHeader request) throws Exception {
        JsonNode json = Json.parse(getResource("/drugs/" + drugId, null, branchId, request));
        if (!json.isObject()
                || !json.hasNonNull("id")
                || !json.hasNonNull("name")
                || !json.has("prescriptionRequired")
                || !json.has("controlledDrug")) {
            throw new IllegalStateException("Catalog Service returned incomplete drug information");
        }
        return new DrugInfo(
                json.get("id").asLong(),
                json.get("name").asText(),
                json.get("prescriptionRequired").asBoolean(),
                json.get("controlledDrug").asBoolean());
    }

    // BE-84: Sales forwards drug search and detail lookups to Catalog without storing a local copy.
    public String searchDrugs(
            String query, Long groupId, String type, int page, int size,
            Long branchId, Http.RequestHeader request) throws Exception {
        StringBuilder queryString = new StringBuilder();
        appendQueryParameter(queryString, "q", query);
        if (groupId != null) appendQueryParameter(queryString, "groupId", groupId.toString());
        appendQueryParameter(queryString, "type", type);
        appendQueryParameter(queryString, "page", String.valueOf(page));
        appendQueryParameter(queryString, "size", String.valueOf(size));
        return getResource("/drugs", queryString.toString(), branchId, request);
    }

    public String getDrugByBarcode(
            String barcode, Long branchId, Http.RequestHeader request) throws Exception {
        return getResource("/drugs/by-barcode/" + encode(barcode), null, branchId, request);
    }

    public String getDrugDetails(
            long drugId, Long branchId, Http.RequestHeader request) throws Exception {
        return getResource("/drugs/" + drugId, null, branchId, request);
    }

    private String getResource(
            String resourcePath, String query, Long branchId, Http.RequestHeader request) throws Exception {
        HealthService instance;
        try {
            instance = resolver.resolve(serviceName).orElseThrow(
                    () -> new CatalogClientException(503,
                            "{\"error\":\"No healthy Catalog Service instance is available\"}"));
        } catch (ServiceDiscoveryException e) {
            throw new CatalogClientException(503,
                    "{\"error\":\"Catalog Service discovery is unavailable\"}");
        }
        String prefix = apiPrefix.startsWith("/") ? apiPrefix : "/" + apiPrefix;
        while (prefix.endsWith("/") && prefix.length() > 1) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        String urlString = ConsulServiceResolver.baseUrl(instance) + prefix + resourcePath;
        if (query != null && !query.isEmpty()) urlString += "?" + query;

        HttpURLConnection connection = (HttpURLConnection) new URL(urlString).openConnection();
        connection.setRequestMethod("GET");
        request.header("Authorization").ifPresent(
                value -> connection.setRequestProperty("Authorization", value));
        if (branchId != null) {
            connection.setRequestProperty("X-Branch-Id", String.valueOf(branchId));
        }
        String requestId = SalesBranchSupport.requestId(request);
        if (!requestId.isBlank()) connection.setRequestProperty("X-Request-Id", requestId);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);

        try {
            int status = connection.getResponseCode();
            InputStream responseStream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String body = readResponse(responseStream);
            if (status < 200 || status >= 300) {
                if (body.isBlank()) {
                    body = "{\"error\":\"Catalog Service returned HTTP " + status + "\"}";
                }
                throw new CatalogClientException(status, body);
            }
            return body;
        } catch (SocketTimeoutException e) {
            throw new CatalogClientException(504,
                    "{\"error\":\"Catalog Service request timed out\"}");
        } catch (IOException e) {
            throw new CatalogClientException(502,
                    "{\"error\":\"Catalog Service request failed\"}");
        } finally {
            connection.disconnect();
        }
    }

    private void appendQueryParameter(StringBuilder query, String name, String value) {
        if (value == null) return;
        if (query.length() > 0) query.append('&');
        query.append(encode(name)).append('=').append(encode(value));
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private String readResponse(InputStream input) throws IOException {
        if (input == null) {
            return "";
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(input, StandardCharsets.UTF_8))) {
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            return response.toString();
        }
    }

    public static final class DrugInfo {
        private final long id;
        private final String name;
        private final boolean prescriptionRequired;
        private final boolean controlledDrug;

        public DrugInfo(long id, String name, boolean prescriptionRequired, boolean controlledDrug) {
            this.id = id;
            this.name = name;
            this.prescriptionRequired = prescriptionRequired;
            this.controlledDrug = controlledDrug;
        }

        public long getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public boolean isPrescriptionRequired() {
            return prescriptionRequired;
        }

        public boolean isControlledDrug() {
            return controlledDrug;
        }
    }

    public static final class CatalogClientException extends RuntimeException {
        private final int statusCode;
        private final String responseBody;

        public CatalogClientException(int statusCode, String responseBody) {
            super("Catalog Service returned HTTP " + statusCode);
            this.statusCode = statusCode;
            this.responseBody = responseBody;
        }

        public int getStatusCode() {
            return statusCode;
        }

        public String getResponseBody() {
            return responseBody;
        }
    }
}
