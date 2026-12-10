package clients;

import com.fasterxml.jackson.databind.JsonNode;
import com.ecwid.consul.v1.health.model.HealthService;
import com.typesafe.config.Config;
import integration.consul.ConsulServiceResolver;
import integration.consul.ServiceResolver;
import models.InvoiceDetail;
import models.SalesReturnDetail;
import play.libs.Json;
import play.mvc.Http;
import security.SalesBranchSupport;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * InventoryClient - HTTP Client để gọi Inventory Service
 * 
 * The Inventory instance is resolved through Consul.
 * 
 * Sales stock operations are handled atomically by Inventory per invoice.
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class InventoryClient {
    
    private final ServiceResolver resolver;
    private final String serviceName;
    private final String apiPrefix;
    private final String serviceToken;
    private final int timeoutMs;

    @Inject
    public InventoryClient(ServiceResolver resolver, Config config) {
        this.resolver = resolver;
        this.serviceName = config.getString("inventory.service.name");
        this.apiPrefix = config.getString("inventory.service.api-prefix");
        this.serviceToken = config.hasPath("inventory.service-token")
                ? config.getString("inventory.service-token") : "";
        this.timeoutMs = config.hasPath("inventory.service.timeout-ms")
                ? config.getInt("inventory.service.timeout-ms") : 1500;
    }
    
    public JsonNode deductInvoiceStockInternal(
            Long invoiceId, Long branchId, Long userId, List<InvoiceDetail> details, String requestId)
            throws Exception {
        com.fasterxml.jackson.databind.node.ObjectNode request = Json.newObject();
        request.put("invoiceId", invoiceId);
        request.put("branchId", branchId);
        request.put("userId", userId);
        com.fasterxml.jackson.databind.node.ArrayNode items = request.putArray("items");
        for (InvoiceDetail detail : details) {
            com.fasterxml.jackson.databind.node.ObjectNode item = items.addObject();
            item.put("invoiceDetailId", detail.getInvoiceDetailId());
            item.put("drugId", detail.getDrugId());
            item.put("quantityBase", detail.getQuantityBase());
        }
        String url = inventoryServiceUrl() + "/internal/sales/deduct";
        return Json.parse(makeInternalHttpPost(url, Json.stringify(request), branchId, requestId));
    }

    public boolean restoreStockByInvoiceIdInternal(
            Long branchId, Long invoiceId, Long userId, String requestId) throws Exception {
        com.fasterxml.jackson.databind.node.ObjectNode request = Json.newObject();
        request.put("branchId", branchId);
        request.put("userId", userId);
        String url = inventoryServiceUrl() + "/internal/sales/restore/" + invoiceId;
        JsonNode response = Json.parse(makeInternalHttpPost(url, Json.stringify(request), branchId, requestId));
        JsonNode success = response.get("success");
        return success != null && success.isBoolean() && success.booleanValue();
    }

    public JsonNode processSalesReturnInternal(
            String returnCode,
            Long invoiceId,
            Long branchId,
            Long userId,
            String note,
            List<SalesReturnDetail> details,
            String requestId) throws Exception {
        com.fasterxml.jackson.databind.node.ObjectNode request = Json.newObject();
        request.put("returnCode", returnCode);
        request.put("salesOrderId", String.valueOf(invoiceId));
        request.put("branchId", branchId);
        request.put("idempotencyKey", returnCode);
        request.put("performedBy", String.valueOf(userId));
        request.put("note", note);
        com.fasterxml.jackson.databind.node.ArrayNode items = request.putArray("items");
        for (SalesReturnDetail detail : details) {
            com.fasterxml.jackson.databind.node.ObjectNode item = items.addObject();
            item.put("invoiceDetailLotId", detail.getInvoiceDetailLotId());
            item.put("quantityBase", detail.getQuantityBase());
        }

        String url = inventoryServiceUrl() + "/returns/sales";
        JsonNode response = Json.parse(makeInternalHttpPost(
                url, Json.stringify(request), branchId, requestId));
        if (!returnCode.equals(response.path("returnCode").asText())
                || !String.valueOf(invoiceId).equals(response.path("salesOrderId").asText())
                || response.path("branchId").asLong(-1) != branchId
                || !"COMPLETED".equals(response.path("status").asText())) {
            throw new InventoryClientException(502, "Inventory returned an invalid Sales return response");
        }
        return response;
    }

    public JsonNode deductInvoiceStock(
            Long invoiceId, Long branchId, List<InvoiceDetail> details, Http.RequestHeader originalRequest)
            throws Exception {
        com.fasterxml.jackson.databind.node.ObjectNode request = Json.newObject();
        request.put("invoiceId", invoiceId);
        request.put("branchId", branchId);
        com.fasterxml.jackson.databind.node.ArrayNode items = request.putArray("items");
        for (InvoiceDetail detail : details) {
            com.fasterxml.jackson.databind.node.ObjectNode item = items.addObject();
            item.put("invoiceDetailId", detail.getInvoiceDetailId());
            item.put("drugId", detail.getDrugId());
            item.put("quantityBase", detail.getQuantityBase());
        }
        String url = inventoryServiceUrl() + "/sales/deduct";
        return Json.parse(makeHttpPost(url, Json.stringify(request), originalRequest, branchId));
    }
    
    /**
     * Hoàn trả tồn kho khi hủy hóa đơn (Restore stock from invoice)
     * 
     * POST /inventory/restore-by-invoice/{invoiceId}
     * 
     * @param branchId: Chi nhánh
     * @param invoiceId: ID hóa đơn cần hoàn trả tồn
     * @return true nếu thành công
     */
    public boolean restoreStockByInvoiceId(
            Long branchId, Long invoiceId, Http.RequestHeader originalRequest) throws Exception {
        String url = inventoryServiceUrl() + "/sales/restore/" + invoiceId;
        com.fasterxml.jackson.databind.node.ObjectNode request = Json.newObject();
        request.put("branchId", branchId);
        JsonNode response = Json.parse(makeHttpPost(url, Json.stringify(request), originalRequest, branchId));
        JsonNode success = response.get("success");
        return success != null && success.isBoolean() && success.booleanValue();
    }

    // ========== Helper Methods ==========

    private String inventoryServiceUrl() {
        HealthService instance = resolver.resolve(serviceName)
                .orElseThrow(() -> new InventoryClientException(503,
                        "No healthy Inventory Service instance is available"));
        String prefix = apiPrefix.startsWith("/") ? apiPrefix : "/" + apiPrefix;
        while (prefix.endsWith("/") && prefix.length() > 1) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        return ConsulServiceResolver.baseUrl(instance) + prefix;
    }
    
    private String makeInternalHttpPost(
            String urlString, String requestBody, Long branchId, String requestId) throws Exception {
        if (serviceToken.isBlank()) {
            throw new InventoryClientException(503, "Sales-to-Inventory service authentication is not configured");
        }
        URL url = new URL(urlString);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + serviceToken);
        connection.setRequestProperty("X-Branch-Id", String.valueOf(branchId));
        connection.setRequestProperty("X-Request-Id",
                requestId == null || requestId.isBlank() ? java.util.UUID.randomUUID().toString() : requestId);
        connection.setConnectTimeout(timeoutMs);
        connection.setReadTimeout(timeoutMs);
        connection.setDoOutput(true);
        try {
            try (OutputStream output = connection.getOutputStream()) {
                output.write(requestBody.getBytes(StandardCharsets.UTF_8));
            }
            int responseCode = connection.getResponseCode();
            InputStream responseStream = responseCode >= 200 && responseCode < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String responseBody = readResponse(responseStream);
            if (responseCode < 200 || responseCode >= 300) {
                throw new InventoryClientException(responseCode, responseBody);
            }
            return responseBody;
        } catch (java.net.SocketTimeoutException e) {
            throw new InventoryClientException(504, "Inventory Service request timed out");
        } catch (java.io.IOException e) {
            throw new InventoryClientException(503, "Inventory Service is unavailable");
        } finally {
            connection.disconnect();
        }
    }

    private String makeHttpPost(
            String urlString,
            String requestBody,
            Http.RequestHeader originalRequest,
            Long branchId) throws Exception {
        URL url = new URL(urlString);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/json");
        originalRequest.header("Authorization").ifPresent(
                value -> connection.setRequestProperty("Authorization", value));
        connection.setRequestProperty("X-Branch-Id", String.valueOf(branchId));
        connection.setRequestProperty("X-Request-Id", SalesBranchSupport.requestId(originalRequest));
        connection.setConnectTimeout(timeoutMs);
        connection.setReadTimeout(timeoutMs);
        connection.setDoOutput(true);
        
        try {
            try (OutputStream output = connection.getOutputStream()) {
                output.write(requestBody.getBytes(StandardCharsets.UTF_8));
            }
            int responseCode = connection.getResponseCode();
            InputStream responseStream = responseCode >= 200 && responseCode < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String responseBody = readResponse(responseStream);
            if (responseCode < 200 || responseCode >= 300) {
                throw new InventoryClientException(responseCode, responseBody);
            }
            return responseBody;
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
}
