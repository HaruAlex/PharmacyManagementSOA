package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import models.common.ErrorResponse;
import models.stockTransfers.ReceiveTransferRequest;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.StockTransferReceiveService;

import javax.inject.Inject;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Controller xử lý endpoint ghi nhận chênh lệch khi nhận hàng chuyển kho (BE-69).
 */
public class StockTransferReceiveController extends Controller {

    private static final Set<String> ALLOWED_ROLES = Set.of("WH", "AD");
    private final StockTransferReceiveService receiveService;

    @Inject
    public StockTransferReceiveController(StockTransferReceiveService receiveService) {
        this.receiveService = receiveService;
    }

    /**
     * POST /api/v1/inventory/transfers/:id/receive
     * Ghi nhận số thực nhận, số thiếu/hỏng và lý do tại chi nhánh nhận (X-Branch-Id).
     */
    public CompletionStage<Result> receiveTransfer(Http.Request request, long id) {
        Optional<String> roleOpt = request.header("X-User-Role");
        if (roleOpt.isEmpty() || !ALLOWED_ROLES.contains(roleOpt.get().trim().toUpperCase())) {
            return CompletableFuture.completedFuture(
                    forbidden(Json.toJson(new ErrorResponse(
                            "FORBIDDEN",
                            "Chỉ Nhân viên kho (WH) hoặc Admin (AD) mới được ghi nhận nhận hàng chuyển kho",
                            Collections.emptyMap()
                    )))
            );
        }

        Optional<String> branchOpt = request.header("X-Branch-Id");
        if (branchOpt.isEmpty() || branchOpt.get().isBlank()) {
            return CompletableFuture.completedFuture(
                    badRequest(Json.toJson(new ErrorResponse(
                            "MISSING_BRANCH_ID",
                            "Thiếu header X-Branch-Id cho chi nhánh nhận hàng",
                            Collections.emptyMap()
                    )))
            );
        }

        int branchId;
        try {
            branchId = Integer.parseInt(branchOpt.get().trim());
        } catch (NumberFormatException e) {
            return CompletableFuture.completedFuture(
                    badRequest(Json.toJson(new ErrorResponse(
                            "INVALID_BRANCH_ID",
                            "Header X-Branch-Id phải là số nguyên hợp lệ",
                            Map.of("X-Branch-Id", branchOpt.get())
                    )))
            );
        }

        JsonNode body = request.body().asJson();
        if (body == null || body.isNull()) {
            return CompletableFuture.completedFuture(
                    badRequest(Json.toJson(new ErrorResponse(
                            "INVALID_PAYLOAD",
                            "Thiếu dữ liệu JSON ghi nhận nhận hàng chuyển kho",
                            Collections.emptyMap()
                    )))
            );
        }

        ReceiveTransferRequest payload;
        try {
            payload = Json.fromJson(body, ReceiveTransferRequest.class);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(
                    badRequest(Json.toJson(new ErrorResponse(
                            "INVALID_PAYLOAD",
                            "Cấu trúc JSON không hợp lệ",
                            Collections.emptyMap()
                    )))
            );
        }

        try {
            int userId = parseUserId(request);
            return receiveService.receiveWithDiscrepancy(branchId, id, userId, payload)
                    .thenApply(res -> ok(Json.toJson(res)))
                    .exceptionally(ex -> handleException(ex));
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

    private int parseUserId(Http.Request request) {
        Optional<String> headerUser = request.header("X-User-Id");
        if (headerUser.isEmpty() || headerUser.get().isBlank()) {
            throw new IllegalArgumentException("Thiếu header X-User-Id của người thực hiện");
        }
        try {
            int userId = Integer.parseInt(headerUser.get().trim());
            if (userId <= 0) {
                throw new IllegalArgumentException("Header X-User-Id phải là số nguyên dương");
            }
            return userId;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Header X-User-Id phải là số nguyên dương", e);
        }
    }

    private Result handleException(Throwable ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        if (cause instanceof NoSuchElementException) {
            return notFound(Json.toJson(new ErrorResponse(
                    "TRANSFER_NOT_FOUND",
                    cause.getMessage(),
                    Collections.emptyMap()
            )));
        }
        if (cause instanceof IllegalArgumentException || cause instanceof IllegalStateException) {
            return badRequest(Json.toJson(new ErrorResponse(
                    "INVALID_TRANSFER_RECEIVE",
                    cause.getMessage(),
                    Collections.emptyMap()
            )));
        }
        return internalServerError(Json.toJson(new ErrorResponse(
                "INTERNAL_ERROR",
                "Lỗi hệ thống khi ghi nhận chênh lệch nhận hàng chuyển kho",
                Collections.emptyMap()
        )));
    }
}