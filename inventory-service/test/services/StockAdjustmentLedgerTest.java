package services;

import models.adjustments.StockAdjustment;
import models.adjustments.StockAdjustmentCreateRequest;
import models.adjustments.StockAdjustmentItemRequest;
import models.adjustments.StockAdjustmentLedgerResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.adjustments.InMemoryStockAdjustmentRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * [BE-73] Unit test cho luồng tạo phiếu điều chỉnh tồn có lý do
 * và lưu vết biến động qua Adjustment record + Stock Ledger.
 */
class StockAdjustmentLedgerTest {

    private InMemoryStockAdjustmentRepository repository;
    private StockAdjustmentService adjustmentService;

    @BeforeEach
    void setUp() {
        // Khởi tạo repository in-memory có sẵn dữ liệu lô mẫu khi chưa có DB thật
        repository = new InMemoryStockAdjustmentRepository();
        adjustmentService = new StockAdjustmentService(repository);
    }

    /**
     * Tạo payload mẫu cho phiếu điều chỉnh có lý do.
     */
    private StockAdjustmentCreateRequest buildValidRequest(String headerReason, String itemReason, int deltaQty) {
        StockAdjustmentItemRequest line = new StockAdjustmentItemRequest();
        line.setDrugId(101L);
        line.setLotId(201L);
        line.setLotNumber("LOT-PARACETAMOL-01");
        line.setAdjustmentQuantity(deltaQty);
        line.setReason(itemReason);

        StockAdjustmentCreateRequest req = new StockAdjustmentCreateRequest();
        req.setBranchId(1L);
        req.setCreatedBy(15L);
        req.setReason(headerReason);
        req.setNote("Kiểm tra đối chiếu cuối ca");
        req.setItems(List.of(line));
        return req;
    }

    @Test
    void createAdjustmentWithLedger_validReason_doesNotRecordMovementBeforeApproval() {
        // Tồn ban đầu của lô 201 tại chi nhánh 1 là 120; giảm 20 -> tồn dự kiến sau điều chỉnh là 100
        StockAdjustmentCreateRequest req = buildValidRequest("Hao hụt vận chuyển", "Vỡ 20 vỉ khi bốc dỡ", -20);

        StockAdjustmentLedgerResponse result = adjustmentService.createAdjustmentWithLedger(req, 1L, 15L);

        assertNotNull(result);

        // 1. Kiểm tra Adjustment record
        StockAdjustment adjustment = result.getAdjustment();
        assertNotNull(adjustment);
        assertNotNull(adjustment.getId());
        assertNotNull(adjustment.getAdjustmentCode());
        assertTrue(adjustment.getAdjustmentCode().startsWith("DC-"));
        assertEquals(1L, adjustment.getBranchId());
        assertEquals(15L, adjustment.getCreatedBy());
        assertEquals("Hao hụt vận chuyển", adjustment.getReason());
        assertEquals(StockAdjustment.STATUS_PENDING, adjustment.getStatus());
        assertEquals(1, adjustment.getItems().size());
        assertEquals(120, adjustment.getItems().get(0).getBeforeQuantity());
        assertEquals(-20, adjustment.getItems().get(0).getAdjustmentQuantity());
        assertEquals(100, adjustment.getItems().get(0).getAfterQuantity());
        assertEquals("Vỡ 20 vỉ khi bốc dỡ", adjustment.getItems().get(0).getReason());

        // Phiếu đang chờ duyệt chưa làm thay đổi tồn và chưa ghi movement thật.
        List<StockAdjustmentLedgerResponse.StockLedgerRecord> ledgers = result.getLedgerEntries();
        assertNotNull(ledgers);
        assertTrue(ledgers.isEmpty());
        assertTrue(repository.getLedgerEntries().isEmpty());

        // Truy vấn theo adjustmentId cũng chỉ trả movement đã duyệt.
        List<StockAdjustmentLedgerResponse.StockLedgerRecord> queried =
                adjustmentService.getLedgerByAdjustmentId(adjustment.getId());
        assertTrue(queried.isEmpty());
    }

    @Test
    void createAdjustmentWithLedger_missingReason_throwsIllegalArgumentException() {
        StockAdjustmentCreateRequest reqNullReason = buildValidRequest(null, null, 10);
        assertThrows(IllegalArgumentException.class,
                () -> adjustmentService.createAdjustmentWithLedger(reqNullReason, 1L, 15L));

        StockAdjustmentCreateRequest reqBlankReason = buildValidRequest("   ", null, 10);
        assertThrows(IllegalArgumentException.class,
                () -> adjustmentService.createAdjustmentWithLedger(reqBlankReason, 1L, 15L));

        // Không có movement nào được tạo khi thiếu lý do.
        assertTrue(repository.getLedgerEntries().isEmpty());
    }

    @Test
    void createAdjustmentWithLedger_zeroQuantity_throwsIllegalArgumentException() {
        StockAdjustmentCreateRequest req = buildValidRequest("Điều chỉnh sai lệch", null, 0);

        assertThrows(IllegalArgumentException.class,
                () -> adjustmentService.createAdjustmentWithLedger(req, 1L, 15L));
    }

    @Test
    void createAdjustmentWithLedger_negativeAfterQuantity_throwsIllegalArgumentException() {
        // Lô 201 chỉ có 120 tồn, giảm 150 sẽ bị âm (-30)
        StockAdjustmentCreateRequest req = buildValidRequest("Xuất hủy lô hỏng", null, -150);

        assertThrows(IllegalArgumentException.class,
                () -> adjustmentService.createAdjustmentWithLedger(req, 1L, 15L));
    }

    @Test
    void getLedgerByAdjustmentId_invalidId_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> adjustmentService.getLedgerByAdjustmentId(0L));
        assertThrows(IllegalArgumentException.class, () -> adjustmentService.getLedgerByAdjustmentId(-5L));
        assertThrows(IllegalArgumentException.class, () -> adjustmentService.getLedgerByAdjustmentId(null));
    }
}