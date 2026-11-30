package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import models.common.ErrorResponse;
import models.transferReceive.TransferReceive;
import models.transferReceive.TransferReceiveRequest;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import security.BranchContext.BranchContextException;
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
            BranchContext context = InventoryBranchSupport.context(request);
            context.requireRole("WH", "AD");
            Long currentBranchId = (long) context.requireBranchForWrite();
            Long userId = (long) context.userId();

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

        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (NumberFormatException ex) {
            return badRequest(Json.toJson(
                    new ErrorResponse("INVALID_RECEIVE_REQUEST", "ID phiếu nhận không hợp lệ", Collections.emptyMap())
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