package controllers;

import models.common.ErrorResponse;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import security.BranchContext.BranchContextException;
import services.StockLedgerService;

import javax.inject.Inject;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Controller xử lý API tra cứu thẻ kho và truy vết biến động (FR-KH-03 / BE-68).
 * Kiểm tra vai trò RBAC, header X-Branch-Id, tham số phân trang và định dạng lỗi chuẩn.
 */
public class StockLedgerController extends Controller {

    // Chỉ cho phép vai trò Nhân viên kho (WH) và Admin (AD) tra cứu thẻ kho
    private static final Set<String> ALLOWED_ROLES = Set.of("WH", "AD");
    private final StockLedgerService ledgerService;

    @Inject
    public StockLedgerController(StockLedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    /**
     * GET /api/v1/inventory/ledger
     * Lọc theo drugId, lotId, type, from, to và phân trang theo page, size, sort.
     */
    public CompletionStage<Result> getLedger(
            Http.Request request,
            Integer drugId,
            Integer lotId,
            String type,
            String from,
            String to,
            int page,
            int size,
            String sort
    ) {
        try {
            BranchContext context = InventoryBranchSupport.context(request);
            context.requireRole("WH", "AD");
            Integer branchId = context.readScope();
            if (page < 1 || size < 1 || size > 100) {
                return CompletableFuture.completedFuture(
                        badRequest(Json.toJson(new ErrorResponse(
                                "INVALID_PAGINATION",
                                "Tham số page >= 1 và 1 <= size <= 100",
                                Map.of("page", page, "size", size)
                        )))
                );
            }
            return ledgerService.getStockLedger(branchId, drugId, lotId, type, from, to, page, size, sort)
                    .thenApply(pagedResult -> ok(Json.toJson(pagedResult)))
                    .exceptionally(ex -> {
                        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                        if (cause instanceof IllegalArgumentException) {
                            return badRequest(Json.toJson(new ErrorResponse(
                                    "INVALID_PARAMETER",
                                    cause.getMessage(),
                                    Collections.emptyMap()
                            )));
                        }
                        return internalServerError(Json.toJson(new ErrorResponse(
                                "INTERNAL_ERROR",
                                "Lỗi hệ thống khi truy xuất thẻ kho",
                                Collections.emptyMap()
                        )));
                    });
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
}