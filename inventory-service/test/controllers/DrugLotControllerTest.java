package controllers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static play.mvc.Http.Status.BAD_REQUEST;
import static play.mvc.Http.Status.FORBIDDEN;
import static play.mvc.Http.Status.NOT_FOUND;
import static play.mvc.Http.Status.OK;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;
import models.druglot.DrugLotDto;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import repositories.InventoryRepository;
import security.JwtIdentity;
import services.DrugLotService;

import java.util.List;

/**
 * Bộ unit test kiểm thử tầng HTTP của DrugLotController cho tính năng BE-29:
 * - Kiểm tra bắt buộc và hợp lệ của header X-Branch-Id
 * - Truyền và phản hồi header X-Request-Id
 * - Xử lý lỗi tham số phân trang (400 INVALID_PARAMETER)
 * - Trả về chi tiết lô thuốc (200 OK) hoặc không tìm thấy (404 LOT_NOT_FOUND)
 */
public class DrugLotControllerTest {

    // Controller cần kiểm thử.
    private DrugLotController controller;

    /**
     * Khởi tạo controller với DrugLotService trước mỗi test case.
     */
    @Before
    public void setUp() {
        DrugLotService service = new DrugLotService(new InventoryRepository());
        this.controller = new DrugLotController(service);
    }

    /**
     * Kiểm tra thiếu header X-Branch-Id phải trả về HTTP 400 kèm mã lỗi INVALID_BRANCH_HEADER
     * và tự sinh header X-Request-Id.
     */
    @Test
    public void getLots_shouldReturn400WhenBranchHeaderMissing() {
        Http.Request request = authenticated(Helpers.fakeRequest("GET", "/api/drug-lots"), "WH", 5, List.of(1));

        Result result = controller.getLots(request, null, null, 0, 10, null);

        assertEquals(403, result.status());
        assertNotNull(result.header("X-Request-Id").orElse(null));
        assertEquals(true, Helpers.contentAsString(result).contains("BRANCH_REQUIRED"));
    }

    /**
     * Kiểm tra header X-Branch-Id không hợp lệ (ví dụ số âm) phải trả về HTTP 400
     * và giữ nguyên giá trị X-Request-Id gửi lên.
     */
    @Test
    public void getLots_shouldReturn400WhenBranchHeaderIsInvalid() {
        Http.Request request = authenticated(
                Helpers.fakeRequest("GET", "/api/drug-lots")
                        .header("X-Branch-Id", "-5")
                        .header("X-Request-Id", "req-invalid-branch"),
                "WH", 5, List.of(1));

        Result result = controller.getLots(request, null, null, 0, 10, null);

        assertEquals(BAD_REQUEST, result.status());
        assertEquals("req-invalid-branch", result.header("X-Request-Id").orElse(null));
    }

    /**
     * Kiểm tra request hợp lệ trả về HTTP 200, giữ đúng X-Request-Id và chứa dữ liệu lô thuốc.
     */
    @Test
    public void getLots_shouldReturn200WithMatchingRequestId() {
        Http.Request request = authenticated(
                Helpers.fakeRequest("GET", "/api/drug-lots?page=0&size=10&sort=expiryDate")
                        .header("X-Branch-Id", "1")
                        .header("X-Request-Id", "req-be29-ok"),
                "WH", 5, List.of(1));

        Result result = controller.getLots(request, null, null, 0, 10, "expiryDate");

        assertEquals(OK, result.status());
        assertEquals("req-be29-ok", result.header("X-Request-Id").orElse(null));
        assertEquals(true, Helpers.contentAsString(result).contains("LOT-VITC-01"));
    }

    /**
     * Kiểm tra khi service báo IllegalArgumentException do tham số phân trang sai,
     * controller phải trả về HTTP 400 với mã lỗi INVALID_PARAMETER.
     */
    @Test
    public void getLots_shouldReturn400WhenPaginationInvalid() {
        Http.Request request = authenticated(
                Helpers.fakeRequest("GET", "/api/drug-lots?page=0&size=-1")
                        .header("X-Branch-Id", "1"),
                "WH", 5, List.of(1));

        Result result = controller.getLots(request, null, null, 0, -1, null);

        assertEquals(BAD_REQUEST, result.status());
        assertEquals(true, Helpers.contentAsString(result).contains("INVALID_PARAMETER"));
    }

    /**
     * Kiểm tra endpoint chi tiết lô thuốc trả về 200 khi ID tồn tại
     * và 404 kèm mã lỗi LOT_NOT_FOUND khi ID không tồn tại.
     */
    @Test
    public void getLotDetail_shouldReturn200WhenExistsAnd404WhenNotFound() {
        Http.Request okRequest = authenticated(
                Helpers.fakeRequest("GET", "/api/drug-lots/1")
                        .header("X-Branch-Id", "1"),
                "WH", 5, List.of(1));
        Result okResult = controller.getLotDetail(okRequest, 1L);
        assertEquals(OK, okResult.status());

        Http.Request notFoundRequest = authenticated(
                Helpers.fakeRequest("GET", "/api/drug-lots/999")
                        .header("X-Branch-Id", "1"),
                "WH", 5, List.of(1));
        Result notFoundResult = controller.getLotDetail(notFoundRequest, 999L);
        assertEquals(NOT_FOUND, notFoundResult.status());
        assertEquals(true, Helpers.contentAsString(notFoundResult).contains("LOT_NOT_FOUND"));
    }

    @Test
    public void changeLotBlockedStatus_shouldUpdateLotInSelectedBranch() {
        DrugLotService service = mock(DrugLotService.class);
        DrugLotDto updatedLot = new DrugLotDto();
        updatedLot.setLotId(1L);
        updatedLot.setBranchId(1L);
        updatedLot.setBlocked(true);
        when(service.updateBlockedStatus(1L, 1L, true)).thenReturn(java.util.Optional.of(updatedLot));
        DrugLotController controller = new DrugLotController(service);
        Http.Request request = authenticated(
                Helpers.fakeRequest("PATCH", "/api/drug-lots/1/status")
                        .header("X-Branch-Id", "1")
                        .bodyJson(Json.parse("{\"blocked\":true}")),
                "WH", 5, List.of(1));

        Result result = controller.changeLotBlockedStatus(request, 1L);

        assertEquals(OK, result.status());
        assertTrue(Helpers.contentAsString(result).contains("\"blocked\":true"));
        verify(service).updateBlockedStatus(1L, 1L, true);
    }

    @Test
    public void changeLotBlockedStatus_shouldRejectRequestWithoutBooleanField() {
        DrugLotController controller = new DrugLotController(mock(DrugLotService.class));
        Http.Request request = authenticated(
                Helpers.fakeRequest("PATCH", "/api/drug-lots/1/status")
                        .header("X-Branch-Id", "1")
                        .bodyJson(Json.parse("{\"status\":\"BLOCKED\"}")),
                "WH", 5, List.of(1));

        Result result = controller.changeLotBlockedStatus(request, 1L);

        assertEquals(BAD_REQUEST, result.status());
        assertTrue(Helpers.contentAsString(result).contains("INVALID_PARAMETER"));
    }

    @Test
    public void changeLotBlockedStatus_shouldRequireWriteBranch() {
        DrugLotController controller = new DrugLotController(mock(DrugLotService.class));
        Http.Request request = authenticated(
                Helpers.fakeRequest("PATCH", "/api/drug-lots/1/status")
                        .bodyJson(Json.parse("{\"blocked\":true}")),
                "WH", 5, List.of(1));

        Result result = controller.changeLotBlockedStatus(request, 1L);

        assertEquals(FORBIDDEN, result.status());
    }

    private Http.Request authenticated(
            Http.RequestBuilder request, String role, int userId, List<Integer> branchIds) {
        return request.build().addAttr(
                JwtIdentity.REQUEST_IDENTITY,
                new JwtIdentity(userId, role, branchIds, null));
    }
}