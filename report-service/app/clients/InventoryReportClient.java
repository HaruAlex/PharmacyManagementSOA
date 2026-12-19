package clients;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import integration.consul.ConsulServiceDiscovery;
import models.reports.StockByBranchAggregation;
import play.libs.ws.WSClient;
import play.libs.ws.WSRequest;
import play.libs.ws.WSResponse;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;
import java.util.concurrent.CompletionStage;

/**
 * InventoryReportClient - HTTP client for Inventory Service internal report APIs.
 * 
 * Provides methods to fetch aggregated inventory data without querying inventory schema directly.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class InventoryReportClient {
    
    private final WSClient wsClient;
    private final ConsulServiceDiscovery consul;
    private final String serviceToken;
    private final int timeoutMs;
    private final ObjectMapper objectMapper;
    
    @Inject
    public InventoryReportClient(
            WSClient wsClient,
            ConsulServiceDiscovery consul,
            com.typesafe.config.Config config) {
        this.wsClient = wsClient;
        this.consul = consul;
        this.serviceToken = config.hasPath("inventory.service-token") 
            ? config.getString("inventory.service-token") 
            : null;
        this.timeoutMs = config.hasPath("inventory.timeout-ms") 
            ? config.getInt("inventory.timeout-ms") 
            : 5000;
        this.objectMapper = new ObjectMapper();
    }
    
    /**
     * Get stock by branch aggregation.
     * 
     * @param branchId Optional branch filter (null = all branches)
     * @return List of stock by branch aggregations
     */
    public CompletionStage<List<StockByBranchAggregation>> getStockByBranch(Long branchId) {
        return consul.discoverService("inventory-service")
            .thenCompose(baseUrl -> {
                StringBuilder url = new StringBuilder(baseUrl)
                    .append("/internal/v1/reports/stock-by-branch");
                
                if (branchId != null) {
                    url.append("?branchId=").append(branchId);
                }
                
                WSRequest request = wsClient.url(url.toString())
                    .setRequestTimeout(java.time.Duration.ofMillis(timeoutMs));
                
                if (serviceToken != null) {
                    request = request.addHeader("X-Service-Token", serviceToken);
                }
                
                return request.get();
            })
            .thenApply(response -> parseResponse(
                response,
                new TypeReference<List<StockByBranchAggregation>>() {},
                "getStockByBranch"
            ));
    }
    
    /**
     * Parse HTTP response and convert to typed list.
     */
    private <T> T parseResponse(WSResponse response, TypeReference<T> typeRef, String method) {
        int status = response.getStatus();
        
        if (status == 200) {
            try {
                JsonNode json = response.asJson();
                return objectMapper.convertValue(json, typeRef);
            } catch (Exception e) {
                throw new ReportClientException(
                    "Failed to parse response from Inventory Service " + method + ": " + e.getMessage(),
                    status,
                    e
                );
            }
        } else {
            String errorMsg = "Inventory Service " + method + " returned status " + status;
            try {
                JsonNode json = response.asJson();
                if (json.has("error")) {
                    errorMsg += ": " + json.get("error").asText();
                }
            } catch (Exception ignored) {
                // If can't parse error, use default message
            }
            throw new ReportClientException(errorMsg, status);
        }
    }
}
