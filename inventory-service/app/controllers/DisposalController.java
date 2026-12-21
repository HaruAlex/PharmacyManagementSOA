package controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import integration.audit.AuditLogClient;
import models.common.ErrorResponse;
import models.disposals.Disposal;
import models.disposals.DisposalCreateRequest;
import models.disposals.DisposalResult;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext.BranchContextException;
import services.StockDisposalService;

import javax.inject.Inject;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public class DisposalController extends Controller {

    private final StockDisposalService disposalService;
    private final ObjectMapper objectMapper;
    private final AuditLogClient auditLogClient;

    @Inject
    public DisposalController(
            StockDisposalService disposalService,
            ObjectMapper objectMapper,
            AuditLogClient auditLogClient) {
        this.disposalService = disposalService;
        this.objectMapper = objectMapper;
        this.auditLogClient = auditLogClient;
    }

    public Result create(Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            InventoryBranchSupport.verifyBodyBranch(body, branchId);
            InventoryBranchSupport.verifyBodyActor(body, "createdBy", actorId);
            DisposalCreateRequest createRequest =
                    objectMapper.treeToValue(body, DisposalCreateRequest.class);
            createRequest.setBranchId(branchId);
            createRequest.setCreatedBy(actorId);
            DisposalResult result = disposalService.createDisposal(createRequest);
            auditLogClient.record(
                    request, "STOCK_DISPOSAL_CREATED", "Disposal", result.getDisposal().getId(), "created");
            return created(Json.toJson(result));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (JsonProcessingException | IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (IllegalStateException ex) {
            return errorResult(CONFLICT, "INVALID_STATE", ex.getMessage());
        } catch (Exception ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    public Result list(Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            Long requestedBranchId = parseLongQuery(request, "branchId");
            Long branchScope = InventoryBranchSupport.readScope(request, requestedBranchId);
            List<Disposal> disposals = disposalService.getDisposalsByBranch(branchScope);
            return ok(Json.toJson(disposals));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    public Result getById(Http.Request request, Long id) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            Optional<Disposal> found = disposalService.getDisposalById(
                    id, InventoryBranchSupport.readScope(request));
            if (found.isEmpty()) {
                return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy phiếu hủy #" + id);
            }

            return ok(Json.toJson(found.get()));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_ID", ex.getMessage());
        }
    }

    public Result approve(Http.Request request, Long id) {
        return transition(request, id, "approve");
    }

    public Result reject(Http.Request request, Long id) {
        return transition(request, id, "reject");
    }

    public Result markDisposed(Http.Request request, Long id) {
        return transition(request, id, "dispose");
    }

    private Result transition(Http.Request request, Long id, String action) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            Disposal disposal;
            if ("approve".equals(action)) {
                disposal = disposalService.approveDisposal(id, branchId, actorId);
            } else if ("reject".equals(action)) {
                disposal = disposalService.cancelDisposal(id, branchId, actorId);
            } else {
                disposal = disposalService.markDisposed(id, branchId, actorId);
            }
            return ok(Json.toJson(disposal));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (IllegalStateException ex) {
            return errorResult(CONFLICT, "INVALID_STATE", ex.getMessage());
        } catch (Exception ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    private Result errorResult(int statusCode, String code, String message) {
        return status(statusCode, Json.toJson(
                new ErrorResponse(code, message, Collections.emptyMap())));
    }

    private Long parseLongQuery(Http.Request request, String paramName) {
        return request.queryString(paramName)
                .map(value -> {
                    try {
                        return Long.parseLong(value);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("Tham số " + paramName + " phải là số nguyên");
                    }
                })
                .orElse(null);
    }
}
