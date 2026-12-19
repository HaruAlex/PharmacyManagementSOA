package clients;

import com.ecwid.consul.v1.health.model.HealthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.typesafe.config.Config;
import integration.consul.ConsulServiceResolver;
import integration.consul.ServiceResolver;
import models.internal.*;
import play.libs.Json;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * InventoryClient - HTTP Client để gọi Inventory Service từ Purchase Service.
 * 
 * Giải quyết vi phạm SOA: Purchase Service không còn ghi trực tiếp vào inventory schema.
 * Thay vào đó, gọi Inventory Service qua REST API.
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class InventoryClient {
    
    private final ServiceResolver resolver;
    private final String serviceName;
    private final String serviceToken;
    private final int timeoutMs;

    @Inject
    public InventoryClient(ServiceResolver resolver, Config config) {
        this.resolver = resolver;
        this.serviceName = config.getString("inventory.service.name");
        this.serviceToken = config.hasPath("internal.service-token")
                ? config.getString("internal.service-token") : "";
        this.timeoutMs = config.hasPath("inventory.service.timeout-ms")
                ? config.getInt("inventory.service.timeout-ms") : 3000;
    }
    
    /**
     * Gọi Inventory Service để nhận hàng (tạo lô, cập nhật tồn, ghi ledger).
     * 
     * POST /internal/v1/inventory/receipts
     * 
     * @param request PurchaseReceiptRequest với idempotencyKey
     * @return PurchaseReceiptResponse với danh sách lô đã tạo
     * @throws InventoryClientException nếu call failed
     */
    public PurchaseReceiptResponse receiveGoods(PurchaseReceiptRequest request) throws Exception {
        if (serviceToken.isBlank()) {
            throw new InventoryClientException(503, 
                "Purchase-to-Inventory service authentication is not configured");
        }
        
        request.validate();
        
        String url = inventoryServiceUrl() + "/internal/v1/inventory/receipts";
        String requestBody = Json.stringify(Json.toJson(request));
        String responseBody = makeInternalHttpPost(url, requestBody, request.getBranchId(), 
                                                   request.getIdempotencyKey());
        
        JsonNode responseJson = Json.parse(responseBody);
        PurchaseReceiptResponse response = Json.fromJson(responseJson, PurchaseReceiptResponse.class);
        
        if (!response.isSuccess()) {
            throw new InventoryClientException(500, 
                "Inventory Service failed to process receipt: " + response.getError());
        }
        
        return response;
    }
    
    /**
     * Gọi Inventory Service để trả hàng cho nhà cung cấp (giảm tồn, ghi ledger).
     * 
     * POST /internal/v1/inventory/supplier-returns
     * 
     * @param request SupplierReturnRequest với idempotencyKey
     * @return SupplierReturnResponse với danh sách tồn đã giảm
     * @throws InventoryClientException nếu call failed
     */
    public SupplierReturnResponse returnToSupplier(SupplierReturnRequest request) throws Exception {
        if (serviceToken.isBlank()) {
            throw new InventoryClientException(503, 
                "Purchase-to-Inventory service authentication is not configured");
        }
        
        request.validate();
        
        String url = inventoryServiceUrl() + "/internal/v1/inventory/supplier-returns";
        String requestBody = Json.stringify(Json.toJson(request));
        String responseBody = makeInternalHttpPost(url, requestBody, request.getBranchId(), 
                                                   request.getIdempotencyKey());
        
        JsonNode responseJson = Json.parse(responseBody);
        SupplierReturnResponse response = Json.fromJson(responseJson, SupplierReturnResponse.class);
        
        if (!response.isSuccess()) {
            throw new InventoryClientException(500, 
                "Inventory Service failed to process supplier return: " + response.getError());
        }
        
        return response;
    }
    
    // ========== Helper Methods ==========
    
    private String inventoryServiceUrl() {
        HealthService instance = resolver.resolve(serviceName)
                .orElseThrow(() -> new InventoryClientException(503,
                        "No healthy Inventory Service instance is available"));
        return ConsulServiceResolver.baseUrl(instance);
    }
    
    private String makeInternalHttpPost(
            String urlString, String requestBody, int branchId, String requestId) throws Exception {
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
            throw new InventoryClientException(503, "Inventory Service is unavailable: " + e.getMessage());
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
