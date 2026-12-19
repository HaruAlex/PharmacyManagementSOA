package clients;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import integration.consul.ConsulServiceDiscovery;
import models.reports.*;
import play.libs.ws.WSClient;
import play.libs.ws.WSRequest;
import play.libs.ws.WSResponse;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

/**
 * SalesReportClient - HTTP client for Sales Service internal report APIs.
 * 
 * Provides methods to fetch aggregated sales data without querying sales schema directly.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class SalesReportClient {
    
    private final WSClient wsClient;
    private final ConsulServiceDiscovery consul;
    private final String serviceToken;
    private final int timeoutMs;
    private final ObjectMapper objectMapper;
    
    @Inject
    public SalesReportClient(
            WSClient wsClient,
            ConsulServiceDiscovery consul,
            com.typesafe.config.Config config) {
        this.wsClient = wsClient;
        this.consul = consul;
        this.serviceToken = config.hasPath("sales.service-token") 
            ? config.getString("sales.service-token") 
            : null;
        this.timeoutMs = config.hasPath("sales.timeout-ms") 
            ? config.getInt("sales.timeout-ms") 
            : 5000;
        this.objectMapper = new ObjectMapper();
    }
    
    /**
     * Get drug sales aggregation.
     * 
     * @param fromDate Start date (inclusive)
     * @param toDate End date (inclusive)
     * @param branchId Optional branch filter
     * @return List of drug sales aggregations
     */
    public CompletionStage<List<DrugSalesAggregation>> getDrugSales(
            LocalDate fromDate,
            LocalDate toDate,
            Long branchId) {
        
        return consul.discoverService("sales-service")
            .thenCompose(baseUrl -> {
                StringBuilder url = new StringBuilder(baseUrl)
                    .append("/internal/v1/reports/drug-sales")
                    .append("?from=").append(fromDate.toString())
                    .append("&to=").append(toDate.toString());
                
                if (branchId != null) {
                    url.append("&branchId=").append(branchId);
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
                new TypeReference<List<DrugSalesAggregation>>() {},
                "getDrugSales"
            ));
    }
    
    /**
     * Get prescription aggregation.
     * 
     * @param fromDate Start date (inclusive)
     * @param toDate End date (inclusive)
     * @param branchId Optional branch filter
     * @return List of prescription aggregations
     */
    public CompletionStage<List<PrescriptionAggregation>> getPrescriptions(
            LocalDate fromDate,
            LocalDate toDate,
            Long branchId) {
        
        return consul.discoverService("sales-service")
            .thenCompose(baseUrl -> {
                StringBuilder url = new StringBuilder(baseUrl)
                    .append("/internal/v1/reports/prescriptions")
                    .append("?from=").append(fromDate.toString())
                    .append("&to=").append(toDate.toString());
                
                if (branchId != null) {
                    url.append("&branchId=").append(branchId);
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
                new TypeReference<List<PrescriptionAggregation>>() {},
                "getPrescriptions"
            ));
    }
    
    /**
     * Get revenue aggregation.
     * 
     * @param fromDate Start date (inclusive)
     * @param toDate End date (inclusive)
     * @param branchId Optional branch filter
     * @param groupBy Grouping (day, month, quarter, year)
     * @param paymentMethod Optional payment method filter
     * @return List of revenue aggregations
     */
    public CompletionStage<List<RevenueAggregation>> getRevenue(
            LocalDate fromDate,
            LocalDate toDate,
            Long branchId,
            String groupBy,
            String paymentMethod) {
        
        return consul.discoverService("sales-service")
            .thenCompose(baseUrl -> {
                StringBuilder url = new StringBuilder(baseUrl)
                    .append("/internal/v1/reports/revenue")
                    .append("?from=").append(fromDate.toString())
                    .append("&to=").append(toDate.toString());
                
                if (branchId != null) {
                    url.append("&branchId=").append(branchId);
                }
                
                if (groupBy != null) {
                    url.append("&groupBy=").append(groupBy);
                }
                
                if (paymentMethod != null) {
                    url.append("&paymentMethod=").append(paymentMethod);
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
                new TypeReference<List<RevenueAggregation>>() {},
                "getRevenue"
            ));
    }
    
    /**
     * Get sales KPIs aggregation.
     * 
     * @param fromDate Start date (inclusive)
     * @param toDate End date (inclusive)
     * @param branchId Optional branch filter
     * @return List of sales KPI aggregations
     */
    public CompletionStage<List<SalesKpiAggregation>> getSalesKpis(
            LocalDate fromDate,
            LocalDate toDate,
            Long branchId) {
        
        return consul.discoverService("sales-service")
            .thenCompose(baseUrl -> {
                StringBuilder url = new StringBuilder(baseUrl)
                    .append("/internal/v1/reports/sales-kpis")
                    .append("?from=").append(fromDate.toString())
                    .append("&to=").append(toDate.toString());
                
                if (branchId != null) {
                    url.append("&branchId=").append(branchId);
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
                new TypeReference<List<SalesKpiAggregation>>() {},
                "getSalesKpis"
            ));
    }
    
    /**
     * Get profit aggregation.
     * 
     * @param fromDate Start date (inclusive)
     * @param toDate End date (inclusive)
     * @param branchId Optional branch filter
     * @param groupByDrugGroup If true, group by drug group; else by drug
     * @return List of invoice detail aggregations (with profit data)
     */
    public CompletionStage<List<InvoiceDetailAggregation>> getProfit(
            LocalDate fromDate,
            LocalDate toDate,
            Long branchId,
            boolean groupByDrugGroup) {
        
        return consul.discoverService("sales-service")
            .thenCompose(baseUrl -> {
                StringBuilder url = new StringBuilder(baseUrl)
                    .append("/internal/v1/reports/profit")
                    .append("?from=").append(fromDate.toString())
                    .append("&to=").append(toDate.toString());
                
                if (branchId != null) {
                    url.append("&branchId=").append(branchId);
                }
                
                url.append("&groupBy=").append(groupByDrugGroup ? "group" : "drug");
                
                WSRequest request = wsClient.url(url.toString())
                    .setRequestTimeout(java.time.Duration.ofMillis(timeoutMs));
                
                if (serviceToken != null) {
                    request = request.addHeader("X-Service-Token", serviceToken);
                }
                
                return request.get();
            })
            .thenApply(response -> parseResponse(
                response,
                new TypeReference<List<InvoiceDetailAggregation>>() {},
                "getProfit"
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
                    "Failed to parse response from Sales Service " + method + ": " + e.getMessage(),
                    status,
                    e
                );
            }
        } else {
            String errorMsg = "Sales Service " + method + " returned status " + status;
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
