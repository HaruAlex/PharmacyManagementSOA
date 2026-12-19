package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import models.internal.*;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import play.Logger;
import repositories.idempotency.IdempotencyRecord;
import repositories.idempotency.IdempotencyRepository;
import services.PurchaseReceiptService;
import services.SupplierReturnService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.Optional;

/**
 * Internal API Controller cho Purchase Service.
 * 
 * Endpoints này KHÔNG được expose qua API Gateway.
 * Chỉ dành cho service-to-service communication.
 * 
 * Security: Yêu cầu X-Service-Token header để authenticate.
 */
@Singleton
public class InternalInventoryController extends Controller {
    
    private static final Logger.ALogger logger = Logger.of(InternalInventoryController.class);
    private static final ObjectMapper mapper = new ObjectMapper();
    
    private final PurchaseReceiptService receiptService;
    private final SupplierReturnService returnService;
    private final IdempotencyRepository idempotencyRepo;
    private final String serviceToken;
    
    @Inject
    public InternalInventoryController(
            PurchaseReceiptService receiptService,
            SupplierReturnService returnService,
            IdempotencyRepository idempotencyRepo,
            com.typesafe.config.Config config) {
        this.receiptService = receiptService;
        this.returnService = returnService;
        this.idempotencyRepo = idempotencyRepo;
        this.serviceToken = config.getString("internal.service-token");
    }
    
    /**
     * POST /internal/v1/inventory/receipts
     * 
     * Nhận hàng từ Purchase Service.
     * Request phải có:
     * - Header: Idempotency-Key
     * - Header: X-Service-Token
     * - Body: PurchaseReceiptRequest
     */
    public Result receiveGoods(Http.Request request) {
        try {
            // 1. Authenticate service
            if (!authenticateService(request)) {
                logger.warn("Unauthorized access attempt to /internal/v1/inventory/receipts");
                return unauthorized(Json.toJson(errorResponse("Unauthorized", "Invalid service token")));
            }
            
            // 2. Extract idempotency key
            Optional<String> idempotencyKey = request.header("Idempotency-Key");
            if (!idempotencyKey.isPresent() || idempotencyKey.get().trim().isEmpty()) {
                return badRequest(Json.toJson(errorResponse("MISSING_IDEMPOTENCY_KEY", 
                    "Idempotency-Key header is required")));
            }
            
            String key = idempotencyKey.get().trim();
            String endpoint = "/internal/v1/inventory/receipts";
            String method = "POST";
            
            // 3. Parse request body
            JsonNode json = request.body().asJson();
            if (json == null) {
                return badRequest(Json.toJson(errorResponse("INVALID_JSON", "Request body must be JSON")));
            }
            
            String requestBody = json.toString();
            PurchaseReceiptRequest receiptRequest;
            
            try {
                receiptRequest = mapper.readValue(requestBody, PurchaseReceiptRequest.class);
            } catch (Exception e) {
                logger.error("Failed to parse PurchaseReceiptRequest: {}", e.getMessage());
                return badRequest(Json.toJson(errorResponse("INVALID_REQUEST", 
                    "Invalid request format: " + e.getMessage())));
            }
            
            // 4. Check idempotency - has this request been processed before?
            Optional<IdempotencyRecord> existing = idempotencyRepo.get(key);
            if (existing.isPresent()) {
                IdempotencyRecord record = existing.get();
                
                if (record.isCompleted()) {
                    // Request already processed successfully - return cached response
                    logger.info("Returning cached response for idempotency key: {}", key);
                    return status(record.getResponseStatusCode(), record.getResponseBody())
                            .as("application/json");
                }
                
                if (record.isProcessing()) {
                    // Request is currently being processed by another thread/instance
                    logger.warn("Duplicate request detected (processing): {}", key);
                    return status(409, Json.toJson(errorResponse("PROCESSING", 
                        "Request is currently being processed")));
                }
                
                if (record.isFailed()) {
                    // Previous attempt failed - allow retry
                    logger.info("Retrying failed request: {}", key);
                    // Fall through to process again
                }
            }
            
            // 5. Start processing (atomic check-and-set)
            Optional<IdempotencyRecord> started = idempotencyRepo.startProcessing(
                key, endpoint, method, requestBody);
            
            if (!started.isPresent()) {
                // Another thread/instance already started processing
                logger.warn("Concurrent request detected for key: {}", key);
                return status(409, Json.toJson(errorResponse("DUPLICATE_REQUEST", 
                    "Request is being processed by another instance")));
            }
            
            // 6. Process the request
            PurchaseReceiptResponse response;
            try {
                logger.info("Processing purchase receipt: receiptId={}, idempotencyKey={}", 
                    receiptRequest.getReceiptId(), key);
                
                // Validate request
                receiptRequest.validate();
                
                // Process business logic
                response = receiptService.receiveGoods(receiptRequest);
                
                // 7. Mark as completed
                String responseBody = mapper.writeValueAsString(response);
                idempotencyRepo.markCompleted(key, responseBody, 200);
                
                logger.info("Successfully processed purchase receipt: receiptId={}, lotsCreated={}", 
                    receiptRequest.getReceiptId(), 
                    response.getLotsCreated() != null ? response.getLotsCreated().size() : 0);
                
                return ok(Json.toJson(response));
                
            } catch (IllegalArgumentException e) {
                // Validation error
                logger.warn("Validation error for receiptId={}: {}", 
                    receiptRequest.getReceiptId(), e.getMessage());
                
                PurchaseReceiptResponse errorResponse = PurchaseReceiptResponse.failure(
                    receiptRequest.getReceiptId(), e.getMessage());
                
                String errorBody = mapper.writeValueAsString(errorResponse);
                idempotencyRepo.markFailed(key, e.getMessage());
                
                return badRequest(Json.toJson(errorResponse));
                
            } catch (Exception e) {
                // Business logic error
                logger.error("Failed to process purchase receipt: receiptId={}, error={}", 
                    receiptRequest.getReceiptId(), e.getMessage(), e);
                
                PurchaseReceiptResponse errorResponse = PurchaseReceiptResponse.failure(
                    receiptRequest.getReceiptId(), e.getMessage());
                
                idempotencyRepo.markFailed(key, e.getMessage());
                
                return internalServerError(Json.toJson(errorResponse));
            }
            
        } catch (Exception e) {
            logger.error("Unexpected error in receiveGoods: {}", e.getMessage(), e);
            return internalServerError(Json.toJson(errorResponse("INTERNAL_ERROR", 
                "An unexpected error occurred")));
        }
    }
    
    /**
     * POST /internal/v1/inventory/supplier-returns
     * 
     * Trả hàng cho nhà cung cấp từ Purchase Service.
     */
    public Result returnToSupplier(Http.Request request) {
        try {
            // 1. Authenticate service
            if (!authenticateService(request)) {
                logger.warn("Unauthorized access attempt to /internal/v1/inventory/supplier-returns");
                return unauthorized(Json.toJson(errorResponse("Unauthorized", "Invalid service token")));
            }
            
            // 2. Extract idempotency key
            Optional<String> idempotencyKey = request.header("Idempotency-Key");
            if (!idempotencyKey.isPresent() || idempotencyKey.get().trim().isEmpty()) {
                return badRequest(Json.toJson(errorResponse("MISSING_IDEMPOTENCY_KEY", 
                    "Idempotency-Key header is required")));
            }
            
            String key = idempotencyKey.get().trim();
            String endpoint = "/internal/v1/inventory/supplier-returns";
            String method = "POST";
            
            // 3. Parse request body
            JsonNode json = request.body().asJson();
            if (json == null) {
                return badRequest(Json.toJson(errorResponse("INVALID_JSON", "Request body must be JSON")));
            }
            
            String requestBody = json.toString();
            SupplierReturnRequest returnRequest;
            
            try {
                returnRequest = mapper.readValue(requestBody, SupplierReturnRequest.class);
            } catch (Exception e) {
                logger.error("Failed to parse SupplierReturnRequest: {}", e.getMessage());
                return badRequest(Json.toJson(errorResponse("INVALID_REQUEST", 
                    "Invalid request format: " + e.getMessage())));
            }
            
            // 4. Check idempotency
            Optional<IdempotencyRecord> existing = idempotencyRepo.get(key);
            if (existing.isPresent()) {
                IdempotencyRecord record = existing.get();
                
                if (record.isCompleted()) {
                    logger.info("Returning cached response for idempotency key: {}", key);
                    return status(record.getResponseStatusCode(), record.getResponseBody())
                            .as("application/json");
                }
                
                if (record.isProcessing()) {
                    logger.warn("Duplicate request detected (processing): {}", key);
                    return status(409, Json.toJson(errorResponse("PROCESSING", 
                        "Request is currently being processed")));
                }
            }
            
            // 5. Start processing
            Optional<IdempotencyRecord> started = idempotencyRepo.startProcessing(
                key, endpoint, method, requestBody);
            
            if (!started.isPresent()) {
                logger.warn("Concurrent request detected for key: {}", key);
                return status(409, Json.toJson(errorResponse("DUPLICATE_REQUEST", 
                    "Request is being processed by another instance")));
            }
            
            // 6. Process the request
            SupplierReturnResponse response;
            try {
                logger.info("Processing supplier return: returnId={}, idempotencyKey={}", 
                    returnRequest.getReturnId(), key);
                
                // Validate request
                returnRequest.validate();
                
                // Process business logic
                response = returnService.returnToSupplier(returnRequest);
                
                // 7. Mark as completed
                String responseBody = mapper.writeValueAsString(response);
                idempotencyRepo.markCompleted(key, responseBody, 200);
                
                logger.info("Successfully processed supplier return: returnId={}, itemsReduced={}", 
                    returnRequest.getReturnId(), 
                    response.getStockReduced() != null ? response.getStockReduced().size() : 0);
                
                return ok(Json.toJson(response));
                
            } catch (IllegalArgumentException e) {
                // Validation error
                logger.warn("Validation error for returnId={}: {}", 
                    returnRequest.getReturnId(), e.getMessage());
                
                SupplierReturnResponse errorResponse = SupplierReturnResponse.failure(
                    returnRequest.getReturnId(), e.getMessage());
                
                idempotencyRepo.markFailed(key, e.getMessage());
                
                return badRequest(Json.toJson(errorResponse));
                
            } catch (Exception e) {
                // Business logic error
                logger.error("Failed to process supplier return: returnId={}, error={}", 
                    returnRequest.getReturnId(), e.getMessage(), e);
                
                SupplierReturnResponse errorResponse = SupplierReturnResponse.failure(
                    returnRequest.getReturnId(), e.getMessage());
                
                idempotencyRepo.markFailed(key, e.getMessage());
                
                return internalServerError(Json.toJson(errorResponse));
            }
            
        } catch (Exception e) {
            logger.error("Unexpected error in returnToSupplier: {}", e.getMessage(), e);
            return internalServerError(Json.toJson(errorResponse("INTERNAL_ERROR", 
                "An unexpected error occurred")));
        }
    }
    
    /**
     * GET /internal/v1/inventory/health
     * 
     * Health check cho internal API.
     */
    public Result health() {
        return ok(Json.newObject()
            .put("status", "UP")
            .put("service", "inventory-internal-api")
            .put("timestamp", System.currentTimeMillis()));
    }
    
    /**
     * Authenticate service request bằng X-Service-Token header.
     */
    private boolean authenticateService(Http.Request request) {
        Optional<String> token = request.header("X-Service-Token");
        return token.isPresent() && serviceToken.equals(token.get());
    }
    
    /**
     * Helper để tạo error response.
     */
    private JsonNode errorResponse(String code, String message) {
        return Json.newObject()
            .put("success", false)
            .put("error", code)
            .put("message", message);
    }
}
