package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import models.common.ErrorResponse;
import models.stockTransfers.ApproveStockTransferRequestPayload;
import models.stockTransfers.CreateStockTransferRequestPayload;
import models.stockTransfers.StockTransferRequestItem;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext.BranchContextException;
import services.StockTransferRequestService;

import javax.inject.Inject;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Controller xử lý các endpoint Yêu cầu bổ sung hàng (Stock Transfer Requests - BE-70):
 * - POST /api/v1/inventory/transfer-requests
 * - GET  /api/v1/inventory/transfer-requests
 * - GET  /api/v1/inventory/transfer-requests/:id
 * - POST /api/v1/inventory/transfer-requests/:id/reject
 */
public class StockTransferRequestController extends Controller {

    // Chỉ Nhân viên kho (WH) và Admin (AD) được phép thao tác yêu cầu bổ sung hàng
    private static final Set<String> ALLOWED_ROLES = Set.of("WH", "AD");
    private final StockTransferRequestService requestService;

    @Inject
    public StockTransferRequestController(StockTransferRequestService requestService) {
        this.requestService = requestService;
    }

    /**
     * Tạo mới phiếu yêu cầu bổ sung hàng cho chi nhánh hiện hành (X-Branch-Id).
     */
    public CompletionStage<Result> createRequest(Http.Request request) {
        Result authError = validateRoleAndBranch(request);
        if (authError != null) {
            return CompletableFuture.completedFuture(authError);
        }

        int requestingBranchId = Integer.parseInt(request.header("X-Branch-Id").get().trim());
        JsonNode body = request.body().asJson();
        if (body == null || body.isNull()) {
            return CompletableFuture.completedFuture(
                    badRequest(Json.toJson(new ErrorResponse(
                            "INVALID_PAYLOAD",
                            "Thiếu dữ liệu JSON yêu cầu bổ sung hàng",
                            Collections.emptyMap()
                    )))
            );
        }

        try {
            CreateStockTransferRequestPayload payload = parseCreatePayload(body);
            int userId = resolveUserId(request, payload.createdBy);

            return requestService.createRequest(
                            requestingBranchId,
                            payload.sourceBranchId,
                            payload.note,
                            userId,
                            payload.items
                    )
                    .thenApply(created -> created(Json.toJson(created)))
                    .exceptionally(this::handleException);
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                    badRequest(Json.toJson(new ErrorResponse(
                            "INVALID_PARAMETER",
                            e.getMessage(),
                            Collections.emptyMap()
                    )))
            );
        }
    }

    /**
     * Tra cứu danh sách yêu cầu bổ sung hàng có phân trang.
     */
    public CompletionStage<Result> listRequests(
            Http.Request request,
            Integer sourceBranchId,
            String status,
            int page,
            int size,
            String sort
    ) {
        Result authError = validateRoleAndBranch(request);
        if (authError != null) {
            return CompletableFuture.completedFuture(authError);
        }

        int branchId = Integer.parseInt(request.header("X-Branch-Id").get().trim());
        try {
            return requestService.listRequests(branchId, sourceBranchId, status, page, size, sort)
                    .thenApply(paged -> ok(Json.toJson(paged)))
                    .exceptionally(this::handleException);
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                    badRequest(Json.toJson(new ErrorResponse(
                            "INVALID_PARAMETER",
                            e.getMessage(),
                            Collections.emptyMap()
                    )))
            );
        }
    }

    /**
     * Xem chi tiết một yêu cầu bổ sung hàng theo ID.
     */
    public CompletionStage<Result> getRequestById(Http.Request request, long id) {
        Result authError = validateRoleAndBranch(request);
        if (authError != null) {
            return CompletableFuture.completedFuture(authError);
        }

        try {
            return requestService.getRequestById(id)
                    .thenApply(opt -> opt
                            .filter(dto -> {
                                int branchId = Math.toIntExact(InventoryBranchSupport.requireWriteBranch(request));
                                return (dto.requestingBranchId != null && dto.requestingBranchId == branchId)
                                        || (dto.sourceBranchId != null && dto.sourceBranchId == branchId);
                            })
                            .<Result>map(dto -> ok(Json.toJson(dto)))
                            .orElseGet(() -> notFound(Json.toJson(new ErrorResponse(
                                    "TRANSFER_REQUEST_NOT_FOUND",
                                    "Không tìm thấy yêu cầu bổ sung hàng với id = " + id,
                                    Collections.emptyMap()
                            )))))
                    .exceptionally(this::handleException);
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                    badRequest(Json.toJson(new ErrorResponse(
                            "INVALID_PARAMETER",
                            e.getMessage(),
                            Collections.emptyMap()
                    )))
            );
        }
    }

    /**
     * Từ chối yêu cầu bổ sung hàng (chuyển trạng thái sang REJECTED).
     */
    public CompletionStage<Result> rejectRequest(Http.Request request, long id) {
        Result authError = validateRoleAndBranch(request);
        if (authError != null) {
            return CompletableFuture.completedFuture(authError);
        }

        int branchId = Integer.parseInt(request.header("X-Branch-Id").get().trim());
        String reason = null;
        JsonNode body = request.body().asJson();
        if (body != null && body.hasNonNull("reason")) {
            reason = body.get("reason").asText();
        }

        try {
            return requestService.rejectRequest(branchId, id, reason)
                    .thenApply(opt -> opt
                            .<Result>map(dto -> ok(Json.toJson(dto)))
                            .orElseGet(() -> notFound(Json.toJson(new ErrorResponse(
                                    "TRANSFER_REQUEST_NOT_FOUND",
                                    "Không tìm thấy yêu cầu bổ sung hàng với id = " + id,
                                    Collections.emptyMap()
                            )))))
                    .exceptionally(this::handleException);
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                    badRequest(Json.toJson(new ErrorResponse(
                            "INVALID_PARAMETER",
                            e.getMessage(),
                            Collections.emptyMap()
                    )))
            );
        }
    }

    /**
     * Duyệt yêu cầu tại chi nhánh nguồn, sinh phiếu IN_TRANSIT và xuất tồn trong một transaction.
     */
    public CompletionStage<Result> approveRequest(Http.Request request, long id) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            int branchId = Math.toIntExact(InventoryBranchSupport.requireWriteBranch(request));
            int userId = Math.toIntExact(InventoryBranchSupport.actorId(request));
            JsonNode body = request.body().asJson();
            ApproveStockTransferRequestPayload payload = new ApproveStockTransferRequestPayload();
            if (body != null && !body.isNull()) {
                if (body.hasNonNull("sourceBranchId")) {
                    payload.sourceBranchId = body.get("sourceBranchId").asInt();
                }
                if (body.hasNonNull("note")) {
                    payload.note = body.get("note").asText();
                }
                if (body.has("items") && body.get("items").isArray()) {
                    payload.items = new ArrayList<>();
                    for (JsonNode node : body.get("items")) {
                        ApproveStockTransferRequestPayload.ApprovedItemInput input =
                                new ApproveStockTransferRequestPayload.ApprovedItemInput();
                        if (node.hasNonNull("requestItemId")) {
                            input.requestItemId = node.get("requestItemId").asLong();
                        }
                        if (node.hasNonNull("drugId")) {
                            input.drugId = node.get("drugId").asInt();
                        }
                        if (node.hasNonNull("lotId")) {
                            input.lotId = node.get("lotId").asInt();
                        }
                        if (node.hasNonNull("approvedQuantity")) {
                            input.approvedQuantity = node.get("approvedQuantity").asInt();
                        }
                        payload.items.add(input);
                    }
                }
                InventoryBranchSupport.verifyBodyActor(body, "userId", userId);
            }
            return requestService.approveRequestAndCreateTransfer(branchId, id, userId, payload)
                    .thenApply(result -> ok(Json.toJson(result)))
                    .exceptionally(this::handleException);
        } catch (BranchContextException e) {
            return CompletableFuture.completedFuture(InventoryBranchSupport.error(request, e));
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(badRequest(Json.toJson(new ErrorResponse(
                    "INVALID_PARAMETER", e.getMessage(), Collections.emptyMap()))));
        }
    }

    private CreateStockTransferRequestPayload parseCreatePayload(JsonNode body) {
        CreateStockTransferRequestPayload payload = new CreateStockTransferRequestPayload();
        if (body.hasNonNull("sourceBranchId")) {
            payload.sourceBranchId = body.get("sourceBranchId").asInt();
        }
        if (body.hasNonNull("note")) {
            payload.note = body.get("note").asText();
        }
        if (body.hasNonNull("createdBy")) {
            payload.createdBy = body.get("createdBy").asInt();
        }

        List<StockTransferRequestItem> items = new ArrayList<>();
        if (body.has("items") && body.get("items").isArray()) {
            for (JsonNode node : body.get("items")) {
                StockTransferRequestItem item = new StockTransferRequestItem();
                if (node.hasNonNull("drugId")) {
                    item.setDrugId(node.get("drugId").asInt());
                }
                if (node.hasNonNull("lotId")) {
                    item.setLotId(node.get("lotId").asInt());
                }
                if (node.hasNonNull("requestedQuantity")) {
                    item.setRequestedQuantity(node.get("requestedQuantity").asInt());
                } else if (node.hasNonNull("quantity")) {
                    // Hỗ trợ alias "quantity" nếu client gửi tên trường này
                    item.setRequestedQuantity(node.get("quantity").asInt());
                }
                items.add(item);
            }
        }
        payload.items = items;
        return payload;
    }

    private Result validateRoleAndBranch(Http.Request request) {
        Optional<String> roleOpt = request.header("X-User-Role");
        if (roleOpt.isEmpty() || !ALLOWED_ROLES.contains(roleOpt.get().trim().toUpperCase())) {
            return forbidden(Json.toJson(new ErrorResponse(
                    "FORBIDDEN",
                    "Chỉ Nhân viên kho (WH) hoặc Admin (AD) mới được thao tác yêu cầu bổ sung hàng",
                    Collections.emptyMap()
            )));
        }

        Optional<String> branchOpt = request.header("X-Branch-Id");
        if (branchOpt.isEmpty() || branchOpt.get().isBlank()) {
            return badRequest(Json.toJson(new ErrorResponse(
                    "MISSING_BRANCH_ID",
                    "Thiếu header X-Branch-Id cho chi nhánh hiện hành",
                    Collections.emptyMap()
            )));
        }

        try {
            int branchId = Integer.parseInt(branchOpt.get().trim());
            if (branchId <= 0) {
                return badRequest(Json.toJson(new ErrorResponse(
                        "INVALID_BRANCH_ID",
                        "Header X-Branch-Id phải lớn hơn 0",
                        Map.of("X-Branch-Id", branchOpt.get())
                )));
            }
        } catch (NumberFormatException e) {
            return badRequest(Json.toJson(new ErrorResponse(
                    "INVALID_BRANCH_ID",
                    "Header X-Branch-Id phải là số nguyên hợp lệ",
                    Map.of("X-Branch-Id", branchOpt.get())
            )));
        }

        return null;
    }

    private int resolveUserId(Http.Request request, Integer bodyUserId) {
        int actorId = Math.toIntExact(InventoryBranchSupport.actorId(request));
        if (bodyUserId != null && bodyUserId != actorId) {
            throw new IllegalArgumentException("createdBy must match the authenticated user");
        }
        return actorId;
    }

    private Result handleException(Throwable ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        if (cause instanceof IllegalArgumentException || cause instanceof IllegalStateException) {
            return badRequest(Json.toJson(new ErrorResponse(
                    "INVALID_PARAMETER",
                    cause.getMessage(),
                    Collections.emptyMap()
            )));
        }
        return internalServerError(Json.toJson(new ErrorResponse(
                "INTERNAL_ERROR",
                "Lỗi hệ thống khi xử lý yêu cầu bổ sung hàng",
                Collections.emptyMap()
        )));
    }
}