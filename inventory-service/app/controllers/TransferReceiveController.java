package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import models.common.ErrorResponse;
import models.transferReceive.TransferReceive;
import models.transferReceive.TransferReceiveRequest;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.TransferReceiveService;

import javax.inject.Inject;
import java.util.Collections;

/**
 * Controller tiếp nhận HTTP request cho BE-32:
 * POST /api/v1/inventory/transfers/:id/receive
 */
public class TransferReceiveController extends Controller {

    private final TransferReceiveService transferReceiveService;

    @Inject
    public TransferReceiveController(TransferReceiveService transferReceiveService) {
        this.transferReceiveService = transferReceiveService;
    }

    /**
     * Xử lý xác nhận nhận hàng chuyển kho và trả về đối tượng TransferReceive dạng JSON.
     */
    public Result receive(Http.Request request, Long id) {
        try {
            // Lấy ID chi nhánh hiện hành từ header X-Branch-Id
            String branchHeader = request.header("X-Branch-Id").orElse(null);
            if (branchHeader == null || branchHeader.isBlank()) {
                return badRequest(Json.toJson(
                        new ErrorResponse("MISSING_HEADER", "Thiếu header X-Branch-Id", Collections.emptyMap())
                ));
            }
            Long currentBranchId = Long.parseLong(branchHeader.trim());

            // Lấy ID người dùng từ header X-User-Id (mặc định 1L nếu chạy test trực tiếp không qua Gateway)
            Long userId = request.header("X-User-Id")
                    .map(String::trim)
                    .map(Long::parseLong)
                    .orElse(1L);

            // Kiểm tra và chuyển đổi JSON body sang TransferReceiveRequest
            JsonNode json = request.body().asJson();
            if (json == null) {
                return badRequest(Json.toJson(
                        new ErrorResponse("INVALID_JSON", "Request body phải là JSON hợp lệ", Collections.emptyMap())
                ));
            }

            TransferReceiveRequest dto = Json.fromJson(json, TransferReceiveRequest.class);
            TransferReceive result = transferReceiveService.confirmReceive(id, currentBranchId, userId, dto);

            // Trả về HTTP 200 OK kèm kết quả TransferReceive
            return ok(Json.toJson(result));

        } catch (NumberFormatException ex) {
            // Lỗi định dạng số ở header X-Branch-Id hoặc X-User-Id
            return badRequest(Json.toJson(
                    new ErrorResponse("INVALID_HEADER_FORMAT", "X-Branch-Id hoặc X-User-Id không hợp lệ", Collections.emptyMap())
            ));
        } catch (IllegalArgumentException ex) {
            // Lỗi dữ liệu đầu vào, sai chi nhánh hoặc thiếu lý do chênh lệch -> HTTP 400
            return badRequest(Json.toJson(
                    new ErrorResponse("INVALID_RECEIVE_REQUEST", ex.getMessage(), Collections.emptyMap())
            ));
        } catch (IllegalStateException ex) {
            // Xung đột trạng thái phiếu (đã nhận rồi hoặc không ở trạng thái DANG_CHUYEN) -> HTTP 409
            return status(409, Json.toJson(
                    new ErrorResponse("INVALID_RECEIVE_STATE", ex.getMessage(), Collections.emptyMap())
            ));
        } catch (Exception ex) {
            // Lỗi hệ thống ngoài dự kiến -> HTTP 500
            return internalServerError(Json.toJson(
                    new ErrorResponse("INTERNAL_ERROR", "Lỗi hệ thống khi xác nhận nhận hàng chuyển kho", Collections.emptyMap())
            ));
        }
    }
}