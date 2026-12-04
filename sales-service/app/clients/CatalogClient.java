package clients;

import com.ecwid.consul.v1.health.model.HealthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.typesafe.config.Config;
import integration.consul.ConsulServiceResolver;
import integration.consul.ServiceResolver;
import play.libs.Json;
import play.mvc.Http;
import security.SalesBranchSupport;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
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
        HealthService instance = resolver.resolve(serviceName)
                .orElseThrow(() -> new IllegalStateException(
                        "No healthy Catalog Service instance is available"));
        String prefix = apiPrefix.startsWith("/") ? apiPrefix : "/" + apiPrefix;
        while (prefix.endsWith("/") && prefix.length() > 1) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }

        URL url = new URL(ConsulServiceResolver.baseUrl(instance) + prefix + "/drugs/" + drugId);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("GET");
        request.header("Authorization").ifPresent(
                value -> connection.setRequestProperty("Authorization", value));
        connection.setRequestProperty("X-Branch-Id", String.valueOf(branchId));
        connection.setRequestProperty("X-Request-Id", SalesBranchSupport.requestId(request));
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);

        try {
            int status = connection.getResponseCode();
            InputStream responseStream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String body = readResponse(responseStream);
            if (status < 200 || status >= 300) {
                throw new CatalogClientException(status, body);
            }

            JsonNode json = Json.parse(body);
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
        } finally {
            connection.disconnect();
        }
    }

    private String readResponse(InputStream input) throws Exception {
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
