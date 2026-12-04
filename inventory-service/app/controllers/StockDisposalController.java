package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

public class StockDisposalController extends Controller {

    private final StockDisposalService disposalService;
    private final ObjectMapper objectMapper;

    @Inject
    public StockDisposalController(StockDisposalService disposalService, ObjectMapper objectMapper) {
        this.disposalService = disposalService;
        this.objectMapper = objectMapper;
    }

    public Result create(Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            JsonNode body = request.body().asJson();
            if (body == null || !body.isObject()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            InventoryBranchSupport.verifyBodyBranch(body, branchId);
            InventoryBranchSupport.verifyBodyActor(body, "createdBy", actorId);
            DisposalCreateRequest payload = objectMapper.treeToValue(body, DisposalCreateRequest.class);
            payload.setBranchId(branchId);
            payload.setCreatedBy(actorId);
            DisposalResult result = disposalService.createDisposal(payload);
            return created(Json.toJson(result));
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

    public Result list(Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            Long branchId = InventoryBranchSupport.readScope(request);
            List<Disposal> disposals;
            if (branchId == null) {
                throw new IllegalArgumentException("Cần chọn chi nhánh để tra cứu phiếu hủy");
            }
            disposals = disposalService.getDisposalsByBranch(branchId);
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
            Long branchId = InventoryBranchSupport.readScope(request);
            Optional<Disposal> found = disposalService.getDisposalById(id)
                    .filter(disposal -> branchId == null || branchId.equals(disposal.getBranchId()));
            if (found.isEmpty()) {
                return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy phiếu hủy #" + id);
            }
            return ok(Json.toJson(found.get()));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_PARAMETER", ex.getMessage());
        }
    }

    private Result errorResult(int statusCode, String code, String message) {
        return status(statusCode, Json.toJson(
                new ErrorResponse(code, message, Collections.emptyMap())));
    }
}
