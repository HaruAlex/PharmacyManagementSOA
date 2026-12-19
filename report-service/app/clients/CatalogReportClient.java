package clients;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import integration.consul.ConsulServiceDiscovery;
import models.reports.BranchAggregation;
import models.reports.DrugAggregation;
import play.libs.ws.WSClient;
import play.libs.ws.WSRequest;
import play.libs.ws.WSResponse;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.stream.Collectors;

/**
 * CatalogReportClient - HTTP client for Catalog Service internal report APIs.
 * 
 * Provides methods to fetch aggregated catalog data without querying catalog schema directly.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class CatalogReportClient {
    
    private final WSClient wsClient;
    private final ConsulServiceDiscovery consul;
    private final String serviceToken;
    private final int timeoutMs;
    private final ObjectMapper objectMapper;
    
    @Inject
    public CatalogReportClient(
            WSClient wsClient,
            ConsulServiceDiscovery consul,
            com.typesafe.config.Config config) {
        this.wsClient = wsClient;
        this.consul = consul;
        this.serviceToken = config.hasPath("catalog.service-token") 
            ? config.getString("catalog.service-token") 
            : null;
        this.timeoutMs = config.hasPath("catalog.timeout-ms") 
            ? config.getInt("catalog.timeout-ms") 
            : 5000;
        this.objectMapper = new ObjectMapper();
    }
    
    /**
     * Get branch aggregation.
     * 
     * @param branchId Optional branch filter (null = all branches)
     * @return List of branch aggregations
     */
    public CompletionStage<List<BranchAggregation>> getBranches(Long branchId) {
        return consul.discoverService("catalog-service")
            .thenCompose(baseUrl -> {
                StringBuilder url = new StringBuilder(baseUrl)
                    .append("/internal/v1/reports/branches");
                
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
                new TypeReference<List<BranchAggregation>>() {},
                "getBranches"
            ));
    }
    
    /**
     * Get drug aggregation.
     * 
     * @param drugIds Optional list of drug IDs (null = all active drugs)
     * @return List of drug aggregations
     */
    public CompletionStage<List<DrugAggregation>> getDrugs(List<Long> drugIds) {
        return consul.discoverService("catalog-service")
            .thenCompose(baseUrl -> {
                StringBuilder url = new StringBuilder(baseUrl)
                    .append("/internal/v1/reports/drugs");
                
                if (drugIds != null && !drugIds.isEmpty()) {
                    String drugIdsStr = drugIds.stream()
                        .map(String::valueOf)
                        .collect(Collectors.joining(","));
                    url.append("?drugIds=").append(drugIdsStr);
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
                new TypeReference<List<DrugAggregation>>() {},
                "getDrugs"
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
                    "Failed to parse response from Catalog Service " + method + ": " + e.getMessage(),
                    status,
                    e
                );
            }
        } else {
            String errorMsg = "Catalog Service " + method + " returned status " + status;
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
