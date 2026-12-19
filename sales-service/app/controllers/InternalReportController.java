package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.typesafe.config.Config;
import models.reports.*;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.SalesReportService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

/**
 * InternalReportController - Internal API for aggregated sales reporting data.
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
    
    private final SalesReportService salesReportService;
    private final String serviceToken;
    
    @Inject
    public InternalReportController(
            SalesReportService salesReportService,
            Config config) {
        this.salesReportService = salesReportService;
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
     * GET /internal/v1/reports/drug-sales
     * 
     * Get drug sales aggregation for a period.
     * 
     * Query Parameters:
     * - from: Start date (yyyy-MM-dd, required)
     * - to: End date (yyyy-MM-dd, required)
     * - branchId: Branch filter (optional)
     * 
     * Response: Array of DrugSalesAggregation
     */
    public Result drugSales(Http.Request request) {
        Optional<Result> authResult = authenticate(request);
        if (authResult.isPresent()) {
            return authResult.get();
        }
        
        try {
            String fromStr = request.queryString("from").orElse(null);
            String toStr = request.queryString("to").orElse(null);
            String branchIdStr = request.queryString("branchId").orElse(null);
            
            if (fromStr == null || toStr == null) {
                return badRequest(Json.toJson(
                    new ErrorResponse("Missing required parameters: from, to")
                ));
            }
            
            LocalDate fromDate = LocalDate.parse(fromStr);
            LocalDate toDate = LocalDate.parse(toStr);
            Long branchId = branchIdStr != null ? Long.parseLong(branchIdStr) : null;
            
            List<DrugSalesAggregation> results = 
                salesReportService.getDrugSalesAggregation(fromDate, toDate, branchId);
            
            return ok(Json.toJson(results));
            
        } catch (DateTimeParseException e) {
            return badRequest(Json.toJson(
                new ErrorResponse("Invalid date format. Use yyyy-MM-dd")
            ));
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
     * GET /internal/v1/reports/prescriptions
     * 
     * Get prescription journal aggregation for a period.
     * 
     * Query Parameters:
     * - from: Start date (yyyy-MM-dd, required)
     * - to: End date (yyyy-MM-dd, required)
     * - branchId: Branch filter (optional)
     * 
     * Response: Array of PrescriptionAggregation
     */
    public Result prescriptions(Http.Request request) {
        Optional<Result> authResult = authenticate(request);
        if (authResult.isPresent()) {
            return authResult.get();
        }
        
        try {
            String fromStr = request.queryString("from").orElse(null);
            String toStr = request.queryString("to").orElse(null);
            String branchIdStr = request.queryString("branchId").orElse(null);
            
            if (fromStr == null || toStr == null) {
                return badRequest(Json.toJson(
                    new ErrorResponse("Missing required parameters: from, to")
                ));
            }
            
            LocalDate fromDate = LocalDate.parse(fromStr);
            LocalDate toDate = LocalDate.parse(toStr);
            Long branchId = branchIdStr != null ? Long.parseLong(branchIdStr) : null;
            
            List<PrescriptionAggregation> results = 
                salesReportService.getPrescriptionAggregation(fromDate, toDate, branchId);
            
            return ok(Json.toJson(results));
            
        } catch (DateTimeParseException e) {
            return badRequest(Json.toJson(
                new ErrorResponse("Invalid date format. Use yyyy-MM-dd")
            ));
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
     * GET /internal/v1/reports/revenue
     * 
     * Get revenue aggregation by period, branch, employee, payment method.
     * 
     * Query Parameters:
     * - from: Start date (yyyy-MM-dd, required)
     * - to: End date (yyyy-MM-dd, required)
     * - branchId: Branch filter (optional)
     * - groupBy: Grouping (day, month, quarter, year, default: day)
     * - paymentMethod: Payment method filter (optional)
     * 
     * Response: Array of RevenueAggregation
     */
    public Result revenue(Http.Request request) {
        Optional<Result> authResult = authenticate(request);
        if (authResult.isPresent()) {
            return authResult.get();
        }
        
        try {
            String fromStr = request.queryString("from").orElse(null);
            String toStr = request.queryString("to").orElse(null);
            String branchIdStr = request.queryString("branchId").orElse(null);
            String groupBy = request.queryString("groupBy").orElse("day");
            String paymentMethod = request.queryString("paymentMethod").orElse(null);
            
            if (fromStr == null || toStr == null) {
                return badRequest(Json.toJson(
                    new ErrorResponse("Missing required parameters: from, to")
                ));
            }
            
            LocalDate fromDate = LocalDate.parse(fromStr);
            LocalDate toDate = LocalDate.parse(toStr);
            Long branchId = branchIdStr != null ? Long.parseLong(branchIdStr) : null;
            
            List<RevenueAggregation> results = 
                salesReportService.getRevenueAggregation(
                    fromDate, toDate, branchId, groupBy, paymentMethod
                );
            
            return ok(Json.toJson(results));
            
        } catch (DateTimeParseException e) {
            return badRequest(Json.toJson(
                new ErrorResponse("Invalid date format. Use yyyy-MM-dd")
            ));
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
     * GET /internal/v1/reports/sales-kpis
     * 
     * Get sales KPIs aggregation by branch.
     * 
     * Query Parameters:
     * - from: Start date (yyyy-MM-dd, required)
     * - to: End date (yyyy-MM-dd, required)
     * - branchId: Branch filter (optional)
     * 
     * Response: Array of SalesKpiAggregation
     */
    public Result salesKpis(Http.Request request) {
        Optional<Result> authResult = authenticate(request);
        if (authResult.isPresent()) {
            return authResult.get();
        }
        
        try {
            String fromStr = request.queryString("from").orElse(null);
            String toStr = request.queryString("to").orElse(null);
            String branchIdStr = request.queryString("branchId").orElse(null);
            
            if (fromStr == null || toStr == null) {
                return badRequest(Json.toJson(
                    new ErrorResponse("Missing required parameters: from, to")
                ));
            }
            
            LocalDate fromDate = LocalDate.parse(fromStr);
            LocalDate toDate = LocalDate.parse(toStr);
            Long branchId = branchIdStr != null ? Long.parseLong(branchIdStr) : null;
            
            List<SalesKpiAggregation> results = 
                salesReportService.getSalesKpiAggregation(fromDate, toDate, branchId);
            
            return ok(Json.toJson(results));
            
        } catch (DateTimeParseException e) {
            return badRequest(Json.toJson(
                new ErrorResponse("Invalid date format. Use yyyy-MM-dd")
            ));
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
     * GET /internal/v1/reports/profit
     * 
     * Get profit aggregation by drug or drug group.
     * 
     * Query Parameters:
     * - from: Start date (yyyy-MM-dd, required)
     * - to: End date (yyyy-MM-dd, required)
     * - branchId: Branch filter (optional)
     * - groupBy: "group" for drug group, "drug" for individual drugs (default: drug)
     * 
     * Response: Array of InvoiceDetailAggregation
     */
    public Result profit(Http.Request request) {
        Optional<Result> authResult = authenticate(request);
        if (authResult.isPresent()) {
            return authResult.get();
        }
        
        try {
            String fromStr = request.queryString("from").orElse(null);
            String toStr = request.queryString("to").orElse(null);
            String branchIdStr = request.queryString("branchId").orElse(null);
            String groupBy = request.queryString("groupBy").orElse("drug");
            
            if (fromStr == null || toStr == null) {
                return badRequest(Json.toJson(
                    new ErrorResponse("Missing required parameters: from, to")
                ));
            }
            
            LocalDate fromDate = LocalDate.parse(fromStr);
            LocalDate toDate = LocalDate.parse(toStr);
            Long branchId = branchIdStr != null ? Long.parseLong(branchIdStr) : null;
            boolean groupByDrugGroup = "group".equals(groupBy);
            
            List<InvoiceDetailAggregation> results = 
                salesReportService.getProfitAggregation(
                    fromDate, toDate, branchId, groupByDrugGroup
                );
            
            return ok(Json.toJson(results));
            
        } catch (DateTimeParseException e) {
            return badRequest(Json.toJson(
                new ErrorResponse("Invalid date format. Use yyyy-MM-dd")
            ));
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
        return ok(Json.toJson(new HealthResponse("ok", "Sales Report API is healthy")));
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
