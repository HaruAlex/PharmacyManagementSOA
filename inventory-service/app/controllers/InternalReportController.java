package controllers;

import com.typesafe.config.Config;
import models.reports.StockByBranchAggregation;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.InventoryReportService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;
import java.util.Optional;

/**
 * InternalReportController - Internal API for aggregated inventory reporting data.
 * 
 * These endpoints are INTERNAL ONLY and should be accessed only by Report Service
 * with valid service token authentication.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class InternalReportController extends Controller {
    
    private final InventoryReportService inventoryReportService;
    private final String serviceToken;
    
    @Inject
    public InternalReportController(
            InventoryReportService inventoryReportService,
            Config config) {
        this.inventoryReportService = inventoryReportService;
        String reportToken = config.hasPath("report.service-token")
            ? config.getString("report.service-token")
            : null;
        if (reportToken != null && !reportToken.trim().isEmpty()) {
            this.serviceToken = reportToken;
        } else {
            this.serviceToken = config.hasPath("internal.service-token")
                ? config.getString("internal.service-token")
                : null;
        }
    }
    
    /**
     * Authenticate internal service requests.
     */
    private Optional<Result> authenticate(Http.Request request) {
        if (serviceToken == null || serviceToken.trim().isEmpty()) {
            return Optional.of(
                unauthorized(Json.toJson(new ErrorResponse("Service token not configured")))
            );
        }
        
        Optional<String> tokenHeader = request.header("X-Service-Token");
        if (tokenHeader.isEmpty() || !serviceToken.equals(tokenHeader.get())) {
            return Optional.of(
                unauthorized(Json.toJson(new ErrorResponse("Invalid service token")))
            );
        }
        
        return Optional.empty();
    }
    
    /**
     * GET /internal/v1/reports/stock-by-branch
     * 
     * Get stock aggregation by branch.
     * 
     * Query Parameters:
     * - branchId: Branch filter (optional, if omitted returns all branches)
     * 
     * Response: Array of StockByBranchAggregation
     */
    public Result stockByBranch(Http.Request request) {
        Optional<Result> authResult = authenticate(request);
        if (authResult.isPresent()) {
            return authResult.get();
        }
        
        try {
            String branchIdStr = request.queryString("branchId").orElse(null);
            Long branchId = branchIdStr != null ? Long.parseLong(branchIdStr) : null;
            
            List<StockByBranchAggregation> results = 
                inventoryReportService.getStockByBranchAggregation(branchId);
            
            return ok(Json.toJson(results));
            
        } catch (NumberFormatException e) {
            return badRequest(Json.toJson(
                new ErrorResponse("Invalid branchId format")
            ));
        } catch (Exception e) {
            return internalServerError(Json.toJson(
                new ErrorResponse("Internal error: " + e.getMessage())
            ));
        }
    }
    
    /**
     * GET /internal/v1/reports/health
     * 
     * Health check endpoint.
     */
    public Result health(Http.Request request) {
        return ok(Json.toJson(new HealthResponse("ok", "Inventory Report API is healthy")));
    }
    
    /**
     * Error response model.
     */
    public static class ErrorResponse {
        public final String error;
        
        public ErrorResponse(String error) {
            this.error = error;
        }
    }
    
    /**
     * Health response model.
     */
    public static class HealthResponse {
        public final String status;
        public final String message;
        
        public HealthResponse(String status, String message) {
            this.status = status;
            this.message = message;
        }
    }
}
