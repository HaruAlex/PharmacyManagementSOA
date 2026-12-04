package services;

import models.adjustments.StockAdjustment;
import models.adjustments.StockAdjustmentActionRequest;
import models.adjustments.StockAdjustmentCreateRequest;
import models.adjustments.StockAdjustmentItemRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.adjustments.InMemoryStockAdjustmentRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit test cho StockAdjustmentService (BE-34 — Điều chỉnh tồn kho) bằng JUnit 5.
 */
public class StockAdjustmentServiceTest {

    // Repository in-memory chứa dữ liệu tồn kho seed và lưu các phiếu điều chỉnh
    private InMemoryStockAdjustmentRepository repository;
    // Service nghiệp vụ điều chỉnh tồn kho cần kiểm thử
    private StockAdjustmentService service;

    /**
     * Khởi tạo lại repository và service trước mỗi test case.
     */
    @BeforeEach
    void setUp() {
        repository = new InMemoryStockAdjustmentRepository();
        service = new StockAdjustmentService(repository);
    }

    /**
     * Kiểm tra tạo phiếu điều chỉnh hợp lệ: sinh mã DC-..., trạng thái CHO_DUYET
     * và tính đúng tồn trước/sau điều chỉnh.
     */
    @Test
    void createAdjustment_shouldCreatePendingAdjustmentWithCalculatedQuantities() {
        StockAdjustmentItemRequest itemReq = new StockAdjustmentItemRequest();
        itemReq.setDrugId(101L);
        itemReq.setLotId(201L);
        itemReq.setAdjustmentQuantity(-15);
        itemReq.setReason("Hàng hỏng nhẹ trong kho");

        StockAdjustmentCreateRequest req = new StockAdjustmentCreateRequest();
        req.setBranchId(1L);
        req.setCreatedBy(10L);
        req.setReason("Kiểm tra đột xuất");
        req.setItems(List.of(itemReq));

        StockAdjustment created = service.createAdjustment(req, 1L, 10L);

        assertNotNull(created.getId());
        assertTrue(created.getAdjustmentCode().startsWith("DC-"));
        assertEquals(StockAdjustment.STATUS_PENDING, created.getStatus());
        assertEquals(120, created.getItems().get(0).getBeforeQuantity());
        assertEquals(-15, created.getItems().get(0).getAdjustmentQuantity());
        assertEquals(105, created.getItems().get(0).getAfterQuantity());
        assertEquals(120, repository.findBranchLotStock(1L, 201L).orElseThrow().currentQuantity);
    }

    /**
     * Kiểm tra duyệt phiếu điều chỉnh: cập nhật tồn kho thực tế và ghi ledger.
     */
    @Test
    void approveAdjustment_shouldUpdateStockAndRecordLedger() {
        StockAdjustmentItemRequest itemReq = new StockAdjustmentItemRequest();
        itemReq.setDrugId(101L);
        itemReq.setLotId(201L);
        itemReq.setAdjustmentQuantity(20);

        StockAdjustmentCreateRequest req = new StockAdjustmentCreateRequest();
        req.setBranchId(1L);
        req.setCreatedBy(10L);
        req.setItems(List.of(itemReq));

        StockAdjustment created = service.createAdjustment(req, 1L, 10L);

        StockAdjustmentActionRequest approveReq = new StockAdjustmentActionRequest();
        approveReq.setActorId(99L);

        StockAdjustment approved = service.approveAdjustment(created.getId(), 1L, approveReq, 99L);

        assertEquals(StockAdjustment.STATUS_APPROVED, approved.getStatus());
        assertEquals(99L, approved.getApprovedBy());
        assertEquals(140, repository.findBranchLotStock(1L, 201L).orElseThrow().currentQuantity);
        assertEquals(1, repository.getLedgerEntries().size());
        assertEquals(1, service.getLedgerByAdjustmentId(created.getId()).size());
    }

    /**
     * Kiểm tra chặn tạo phiếu khi điều chỉnh làm tồn kho lô bị âm.
     */
    @Test
    void createAdjustment_shouldThrowWhenResultQuantityIsNegative() {
        StockAdjustmentItemRequest itemReq = new StockAdjustmentItemRequest();
        itemReq.setDrugId(101L);
        itemReq.setLotId(201L);
        itemReq.setAdjustmentQuantity(-150);

        StockAdjustmentCreateRequest req = new StockAdjustmentCreateRequest();
        req.setBranchId(1L);
        req.setCreatedBy(10L);
        req.setItems(List.of(itemReq));

        assertThrows(IllegalArgumentException.class, () -> service.createAdjustment(req, 1L, 10L));
    }

    /**
     * Kiểm tra hủy phiếu đang chờ duyệt và không thay đổi tồn kho.
     */
    @Test
    void cancelAdjustment_shouldSetCancelledWithoutChangingStock() {
        StockAdjustmentItemRequest itemReq = new StockAdjustmentItemRequest();
        itemReq.setDrugId(101L);
        itemReq.setLotId(201L);
        itemReq.setAdjustmentQuantity(-10);

        StockAdjustmentCreateRequest req = new StockAdjustmentCreateRequest();
        req.setBranchId(1L);
        req.setCreatedBy(10L);
        req.setItems(List.of(itemReq));

        StockAdjustment created = service.createAdjustment(req, 1L, 10L);

        StockAdjustmentActionRequest cancelReq = new StockAdjustmentActionRequest();
        cancelReq.setActorId(10L);
        cancelReq.setReason("Nhập nhầm lô");

        StockAdjustment cancelled = service.cancelAdjustment(created.getId(), 1L, cancelReq);

        assertEquals(StockAdjustment.STATUS_CANCELLED, cancelled.getStatus());
        assertEquals("Nhập nhầm lô", cancelled.getNote());
        assertEquals(120, repository.findBranchLotStock(1L, 201L).orElseThrow().currentQuantity);
    }

    /**
     * Kiểm tra không cho duyệt lại phiếu đã ở trạng thái DA_HUY.
     */
    @Test
    void approveAdjustment_shouldThrowWhenAlreadyCancelled() {
        StockAdjustmentItemRequest itemReq = new StockAdjustmentItemRequest();
        itemReq.setDrugId(101L);
        itemReq.setLotId(201L);
        itemReq.setAdjustmentQuantity(5);

        StockAdjustmentCreateRequest req = new StockAdjustmentCreateRequest();
        req.setBranchId(1L);
        req.setCreatedBy(10L);
        req.setItems(List.of(itemReq));

        StockAdjustment created = service.createAdjustment(req, 1L, 10L);
        service.cancelAdjustment(created.getId(), 1L, new StockAdjustmentActionRequest());

        assertThrows(IllegalStateException.class,
                () -> service.approveAdjustment(created.getId(), 1L, new StockAdjustmentActionRequest(), 10L));
    }
}