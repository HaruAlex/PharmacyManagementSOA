package controllers;

import com.typesafe.config.Config;
import models.reports.BranchAggregation;
import models.reports.DrugAggregation;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.CatalogReportService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * InternalReportController - Internal API for aggregated catalog reporting data.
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
    
    private final CatalogReportService catalogReportService;
    private final String serviceToken;
    
    @Inject
    public InternalReportController(
            CatalogReportService catalogReportService,
            Config config) {
        this.catalogReportService = catalogReportService;
        this.serviceToken = config.hasPath("internal.service-token") 
            ? config.getString("internal.service-token") 
            : null;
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
     * GET /internal/v1/reports/branches
     * 
     * Get branch aggregation.
     * 
     * Query Parameters:
     * - branchId: Branch filter (optional, if omitted returns all branches)
     * 
     * Response: Array of BranchAggregation
     */
    public Result branches(Http.Request request) {
        Optional<Result> authResult = authenticate(request);
        if (authResult.isPresent()) {
            return authResult.get();
        }
        
        try {
            String branchIdStr = request.queryString("branchId").orElse(null);
            Long branchId = branchIdStr != null ? Long.parseLong(branchIdStr) : null;
            
            List<BranchAggregation> results = 
                catalogReportService.getBranchAggregation(branchId);
            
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
     * GET /internal/v1/reports/drugs
     * 
     * Get drug aggregation.
     * 
     * Query Parameters:
     * - drugIds: Comma-separated drug IDs (optional, if omitted returns all active drugs)
     * 
     * Response: Array of DrugAggregation
     */
    public Result drugs(Http.Request request) {
        Optional<Result> authResult = authenticate(request);
        if (authResult.isPresent()) {
            return authResult.get();
        }
        
        try {
            String drugIdsStr = request.queryString("drugIds").orElse(null);
            List<Long> drugIds = null;
            
            if (drugIdsStr != null && !drugIdsStr.trim().isEmpty()) {
                drugIds = Arrays.stream(drugIdsStr.split(","))
                    .map(String::trim)
                    .map(Long::parseLong)
                    .collect(Collectors.toList());
            }
            
            List<DrugAggregation> results = 
                catalogReportService.getDrugAggregation(drugIds);
            
            return ok(Json.toJson(results));
            
        } catch (NumberFormatException e) {
            return badRequest(Json.toJson(
                new ErrorResponse("Invalid drugIds format")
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
        return ok(Json.toJson(new HealthResponse("ok", "Catalog Report API is healthy")));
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
