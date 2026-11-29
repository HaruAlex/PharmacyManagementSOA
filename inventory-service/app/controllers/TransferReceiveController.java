package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import exceptions.BusinessException;
import models.ErrorResponse;
import models.TransferReceive;
import models.TransferReceiveRequest;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.TransferReceiveService;

import javax.inject.Inject;
import java.util.Collections;

/**
 * Controller tiếp nhận API xác nhận nhận hàng chuyển kho (BE-32).
 */
public class TransferReceiveController extends Controller {

    private final TransferReceiveService transferReceiveService;

    @Inject
    public TransferReceiveController(TransferReceiveService transferReceiveService) {
        this.transferReceiveService = transferReceiveService;
    }

    /**
     * Endpoint: POST /api/v1/inventory/transfers/:id/receive
     * Trả về kết quả TransferReceive dưới dạng JSON.
     */
    public Result receive(Http.Request request, Long id) {
        try {
            // Lấy ID chi nhánh đang làm việc từ header X-Branch-Id
            String branchHeader = request.header("X-Branch-Id").orElse(null);
            if (branchHeader == null || branchHeader.isBlank()) {
                return badRequest(Json.toJson(
                        new ErrorResponse("MISSING_HEADER", "Thiếu header X-Branch-Id", Collections.emptyMap())
                ));
            }
            Long currentBranchId = Long.parseLong(branchHeader.trim());

            // Lấy ID nhân viên thực hiện từ header X-User-Id (Gateway truyền xuống từ JWT)
            Long userId = request.header("X-User-Id")
                    .map(String::trim)
                    .map(Long::parseLong)
                    .orElse(1L);

            // Chuyển đổi body JSON sang TransferReceiveRequest
            JsonNode json = request.body().asJson();
            if (json == null) {
                return badRequest(Json.toJson(
                        new ErrorResponse("INVALID_JSON", "Request body phải là định dạng JSON", Collections.emptyMap())
                ));
            }

            TransferReceiveRequest dto = Json.fromJson(json, TransferReceiveRequest.class);
            TransferReceive result = transferReceiveService.confirmReceive(id, currentBranchId, userId, dto);

            return ok(Json.toJson(result));

        } catch (NumberFormatException ex) {
            return badRequest(Json.toJson(
                    new ErrorResponse("INVALID_HEADER_FORMAT", "X-Branch-Id hoặc X-User-Id phải là số nguyên hợp lệ", Collections.emptyMap())
            ));
        } catch (BusinessException ex) {
            return status(ex.getHttpStatus(), Json.toJson(
                    new ErrorResponse(ex.getErrorCode(), ex.getMessage(), ex.getDetails())
            ));
        } catch (Exception ex) {
            return internalServerError(Json.toJson(
                    new ErrorResponse("INTERNAL_ERROR", "Lỗi hệ thống khi xác nhận nhận hàng chuyển kho", Collections.emptyMap())
            ));
        }
    }
}