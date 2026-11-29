package services;

import models.fefo.FefoDeductRequest;
import models.fefo.FefoItemRequest;
import models.fefo.FefoOperationResult;
import models.fefo.FefoRestoreRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.fefo.InMemoryFefoRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit test cho FefoStockService (BE-37 — Trừ tồn FEFO và hoàn tồn cho Sales Service).
 */
public class FefoStockServiceTest {

    // Repository in-memory chứa dữ liệu lô seed và giao dịch trừ/hoàn tồn
    private InMemoryFefoRepository repository;
    // Service nghiệp vụ FEFO cần kiểm thử
    private FefoStockService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryFefoRepository();
        service = new FefoStockService(repository);
    }

    /**
     * Kiểm tra trừ tồn 35 viên thuốc 101 tại chi nhánh 1:
     * - Bỏ qua lô 501 (đã hết hạn)
     * - Trừ hết 20 viên ở lô 502 (hạn +15 ngày)
     * - Trừ tiếp 15 viên ở lô 503 (hạn +120 ngày), còn 45 viên
     */
    @Test
    void deductByFefo_shouldSkipExpiredAndPickEarliestExpiryFirst() {
        FefoItemRequest item = new FefoItemRequest();
        item.setDrugId(101L);
        item.setQuantity(35);

        FefoDeductRequest req = new FefoDeductRequest();
        req.setBranchId(1L);
        req.setReferenceCode("ORD-20261130-001");
        req.setActorId(10L);
        req.setItems(List.of(item));

        FefoOperationResult result = service.deductByFefo(req);

        assertEquals(FefoOperationResult.STATUS_DEDUCTED, result.getStatus());
        assertEquals(2, result.getAllocations().size());
        assertEquals(502L, result.getAllocations().get(0).getLotId());
        assertEquals(20, result.getAllocations().get(0).getQuantity());
        assertEquals(0, result.getAllocations().get(0).getRemainingQuantityAfter());
        assertEquals(503L, result.getAllocations().get(1).getLotId());
        assertEquals(15, result.getAllocations().get(1).getQuantity());
        assertEquals(45, result.getAllocations().get(1).getRemainingQuantityAfter());
    }

    /**
     * Kiểm tra hoàn tồn toàn bộ theo referenceCode khi hủy đơn và chặn hoàn tồn lặp.
     */
    @Test
    void restoreStock_shouldReturnQuantitiesToOriginalLotsAndBlockDuplicateRestore() {
        FefoItemRequest item = new FefoItemRequest();
        item.setDrugId(101L);
        item.setQuantity(35);

        FefoDeductRequest deductReq = new FefoDeductRequest();
        deductReq.setBranchId(1L);
        deductReq.setReferenceCode("ORD-20261130-002");
        deductReq.setActorId(10L);
        deductReq.setItems(List.of(item));
        service.deductByFefo(deductReq);

        FefoRestoreRequest restoreReq = new FefoRestoreRequest();
        restoreReq.setBranchId(1L);
        restoreReq.setReferenceCode("ORD-20261130-002");
        restoreReq.setActorId(11L);
        restoreReq.setReason("Khách hủy đơn");

        FefoOperationResult restored = service.restoreStock(restoreReq);
        assertEquals(FefoOperationResult.STATUS_RESTORED, restored.getStatus());
        assertEquals(20, repository.findLotById(502L).orElseThrow().quantity);
        assertEquals(60, repository.findLotById(503L).orElseThrow().quantity);

        assertThrows(IllegalStateException.class, () -> service.restoreStock(restoreReq));
    }

    /**
     * Kiểm tra báo lỗi khi số lượng yêu cầu vượt tổng tồn hợp lệ theo FEFO (lô hết hạn không tính).
     */
    @Test
    void deductByFefo_shouldThrowWhenInsufficientValidStock() {
        FefoItemRequest item = new FefoItemRequest();
        item.setDrugId(101L);
        item.setQuantity(999);

        FefoDeductRequest req = new FefoDeductRequest();
        req.setBranchId(1L);
        req.setReferenceCode("ORD-20261130-003");
        req.setItems(List.of(item));

        assertThrows(IllegalStateException.class, () -> service.deductByFefo(req));
    }
}