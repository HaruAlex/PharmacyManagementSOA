package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import models.common.ErrorResponse;
import models.stockTransfers.StockTransferItem;
import clients.CatalogBranchClient;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import security.BranchContext.BranchContextException;
import services.StockTransferService;

import javax.inject.Inject;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Tầng Controller xử lý các endpoint API chuyển kho (BE-31 / Stock Transfers):
 * - POST /api/v1/inventory/transfers
 * - GET  /api/v1/inventory/transfers
 * - GET  /api/v1/inventory/transfers/:id
 */
public class StockTransferController extends Controller {

    // Chỉ Nhân viên kho (WH) và Admin (AD) được phép thao tác chuyển kho
    private final StockTransferService transferService;
    private final CatalogBranchClient catalogBranchClient;

    @Inject
    public StockTransferController(
            StockTransferService transferService,
            CatalogBranchClient catalogBranchClient) {
        this.transferService = transferService;
        this.catalogBranchClient = catalogBranchClient;
    }

    /**
     * POST /api/v1/inventory/transfers
     * Body JSON mẫu:
     * {
     *   "targetBranchId": 3,
     *   "note": "Điều chuyển bổ sung tồn kho",
     *   "createdBy": 2,
     *   "items": [ { "drugId": 1, "lotId": 10, "quantity": 20 } ]
     * }
     */
    public CompletionStage<Result> createTransfer(Http.Request request) {
        try {
            BranchContext context = InventoryBranchSupport.context(request);
            context.requireRole("WH", "AD");
            int sourceBranchId = context.requireBranchForWrite();
            int userId = context.userId();

            JsonNode body = request.body().asJson();
            if (body == null || !body.isObject() || !body.has("targetBranchId")) {
                return CompletableFuture.completedFuture(
                        badRequest(Json.toJson(new ErrorResponse(
                                "INVALID_PAYLOAD",
                                "Thiếu dữ liệu JSON hoặc trường targetBranchId",
                                Collections.emptyMap()
                        )))
                );
            }
            InventoryBranchSupport.verifyBodyBranch(body, sourceBranchId);
            InventoryBranchSupport.verifyBodyBranch(body, "sourceBranchId", sourceBranchId);
            int targetBranchId = positiveInt(body.get("targetBranchId"), "targetBranchId");
            if (targetBranchId == sourceBranchId) {
                return CompletableFuture.completedFuture(
                        badRequest(Json.toJson(new ErrorResponse(
                                "INVALID_TARGET_BRANCH",
                                "Target branch must differ from the source branch",
                                Collections.emptyMap()
                        )))
                );
            }
            InventoryBranchSupport.verifyBodyActor(body, "createdBy", userId);
            String note = body.hasNonNull("note") ? body.get("note").asText() : null;

            List<StockTransferItem> items = new ArrayList<>();
            if (body.has("items") && body.get("items").isArray()) {
                for (JsonNode node : body.get("items")) {
                    if (!node.isObject()) {
                        throw new IllegalArgumentException("Each transfer item must be an object");
                    }
                    StockTransferItem item = new StockTransferItem();
                    if (node.hasNonNull("drugId")) item.setDrugId(positiveInt(node.get("drugId"), "drugId"));
                    if (node.hasNonNull("lotId")) item.setLotId(positiveInt(node.get("lotId"), "lotId"));
                    if (node.hasNonNull("quantity")) item.setQuantity(positiveInt(node.get("quantity"), "quantity"));
                    items.add(item);
                }
            }

            return catalogBranchClient.isActiveTransferTarget(targetBranchId, request)
                    .thenCompose(isActive -> {
                        if (!isActive) {
                            return CompletableFuture.completedFuture(
                                    badRequest(Json.toJson(new ErrorResponse(
                                            "INVALID_TARGET_BRANCH",
                                            "Target branch must exist, be active, and differ from the source branch",
                                            Collections.emptyMap()
                                    )))
                            );
                        }
                        return transferService.createTransfer(sourceBranchId, targetBranchId, note, userId, items)
                                .thenApply(created -> created(Json.toJson(created)));
                    })
                    .exceptionally(this::handleException);
        } catch (BranchContextException e) {
            return CompletableFuture.completedFuture(InventoryBranchSupport.error(request, e));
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
     * GET /api/v1/inventory/transfers
     * Trả về danh sách phiếu chuyển kho (Stock Transfers) có phân trang.
     */
    public CompletionStage<Result> listTransfers(
            Http.Request request,
            Integer targetBranchId,
            String status,
            int page,
            int size,
            String sort
    ) {
        try {
            BranchContext context = InventoryBranchSupport.context(request);
            context.requireRole("WH", "AD");
            Long branchScope = InventoryBranchSupport.readScope(request);
            if (targetBranchId != null && targetBranchId < 1) {
                throw new IllegalArgumentException("targetBranchId must be a positive integer");
            }
            if (page < 1 || size < 1 || size > 100) {
                return CompletableFuture.completedFuture(
                        badRequest(Json.toJson(new ErrorResponse(
                                "INVALID_PAGINATION",
                                "Tham số page >= 1 và 1 <= size <= 100",
                                Map.of("page", page, "size", size)
                        )))
                );
            }
            Integer scopedBranchId = branchScope == null ? null : Math.toIntExact(branchScope);
            return transferService.listTransfers(scopedBranchId, targetBranchId, status, page, size, sort)
                    .thenApply(paged -> ok(Json.toJson(paged)))
                    .exceptionally(this::handleException);
        } catch (BranchContextException e) {
            return CompletableFuture.completedFuture(InventoryBranchSupport.error(request, e));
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
     * GET /api/v1/inventory/transfers/:id
     * Trả về chi tiết một phiếu chuyển kho theo ID.
     */
    public CompletionStage<Result> getTransferById(Http.Request request, long id) {
        try {
            BranchContext context = InventoryBranchSupport.context(request);
            context.requireRole("WH", "AD");
            Long branchScope = InventoryBranchSupport.readScope(request);
            Integer scopedBranchId = branchScope == null ? null : Math.toIntExact(branchScope);
            return transferService.getTransferById(id, scopedBranchId)
                    .thenApply(opt -> opt
                            .<Result>map(dto -> ok(Json.toJson(dto)))
                            .orElseGet(() -> notFound(Json.toJson(new ErrorResponse(
                                    "TRANSFER_NOT_FOUND",
                                    "Không tìm thấy phiếu chuyển kho với id = " + id,
                                    Collections.emptyMap()
                            )))))
                    .exceptionally(this::handleException);
        } catch (BranchContextException e) {
            return CompletableFuture.completedFuture(InventoryBranchSupport.error(request, e));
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

    public CompletionStage<Result> updateTransfer(Http.Request request, long id) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            JsonNode body = request.body().asJson();
            if (body == null) {
                return CompletableFuture.completedFuture(
                        badRequest(Json.toJson(new ErrorResponse(
                                "INVALID_PAYLOAD", "Body JSON không hợp lệ", Collections.emptyMap()))));
            }
            String note = body.hasNonNull("note") ? body.get("note").asText()
                    : (body.hasNonNull("reason") ? body.get("reason").asText() : null);
            return transferService.updateTransfer(id, Math.toIntExact(branchId), note)
                    .thenApply(updated -> updated
                            ? ok(Json.toJson(Map.of("success", true)))
                            : notFound(Json.toJson(new ErrorResponse(
                                    "TRANSFER_NOT_FOUND",
                                    "Không tìm thấy phiếu chuyển kho đang vận chuyển",
                                    Collections.emptyMap()))))
                    .exceptionally(this::handleException);
        } catch (BranchContextException e) {
            return CompletableFuture.completedFuture(InventoryBranchSupport.error(request, e));
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                    badRequest(Json.toJson(new ErrorResponse(
                            "INVALID_PARAMETER", e.getMessage(), Collections.emptyMap()))));
        }
    }

    public CompletionStage<Result> cancelTransfer(Http.Request request, long id) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            int actorId = Math.toIntExact(InventoryBranchSupport.actorId(request));
            return transferService.cancelTransfer(id, Math.toIntExact(branchId), actorId)
                    .thenApply(cancelled -> cancelled
                            ? ok(Json.toJson(Map.of("success", true)))
                            : notFound(Json.toJson(new ErrorResponse(
                                    "TRANSFER_NOT_FOUND",
                                    "Không tìm thấy phiếu chuyển kho đang vận chuyển",
                                    Collections.emptyMap()))))
                    .exceptionally(this::handleException);
        } catch (BranchContextException e) {
            return CompletableFuture.completedFuture(InventoryBranchSupport.error(request, e));
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                    badRequest(Json.toJson(new ErrorResponse(
                            "INVALID_PARAMETER", e.getMessage(), Collections.emptyMap()))));
        }
    }

    private int positiveInt(JsonNode value, String field) {
        if (value == null || !value.isIntegralNumber() || !value.canConvertToInt() || value.intValue() <= 0) {
            throw new IllegalArgumentException(field + " must be a positive integer");
        }
        return value.intValue();
    }

    private Result handleException(Throwable ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        if (cause instanceof IllegalArgumentException) {
            return badRequest(Json.toJson(new ErrorResponse(
                    "INVALID_PARAMETER",
                    cause.getMessage(),
                    Collections.emptyMap()
            )));
        }
        if (cause instanceof IllegalStateException) {
            return status(502, Json.toJson(new ErrorResponse(
                    "CATALOG_LOOKUP_FAILED",
                    "Could not validate the target branch with Catalog",
                    Collections.emptyMap()
            )));
        }
        return internalServerError(Json.toJson(new ErrorResponse(
                "INTERNAL_ERROR",
                "Lỗi hệ thống khi xử lý phiếu chuyển kho",
                Collections.emptyMap()
        )));
    }
}