package services;

import models.stocktakes.Stocktake;
import models.stocktakes.StocktakeCompleteRequest;
import models.stocktakes.StocktakeCreateRequest;
import models.stocktakes.StocktakeItemCountRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.stocktakes.InMemoryStocktakeRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit test cho StocktakeService (BE-33 — Kiểm kê kho) sử dụng JUnit 5.
 */
class StocktakeServiceTest {

    // Repository in-memory mô phỏng dữ liệu tồn kho theo chi nhánh và phiếu kiểm kê
    private InMemoryStocktakeRepository repository;
    // Service nghiệp vụ kiểm kê kho cần kiểm thử
    private StocktakeService service;

    /**
     * Khởi tạo lại repository và dữ liệu tồn kho mẫu trước mỗi test case.
     */
    @BeforeEach
    void setUp() {
        repository = new InMemoryStocktakeRepository();
        repository.seedBranchStock(1L, 101L, 201L, "LOT-201", 100);
        service = new StocktakeService(repository);
    }

    /**
     * Kiểm tra tạo phiếu kiểm kê mới: sinh mã phiếu KK-..., trạng thái DANG_KIEM_KE và chụp tồn kho.
     */
    @Test
    void createStocktake_shouldSnapshotBranchLotsAndSetInProgress() {
        StocktakeCreateRequest req = new StocktakeCreateRequest();
        req.setBranchId(1L);
        req.setCreatedBy(10L);
        req.setNote("Kiểm kê định kỳ cuối tháng");

        Stocktake created = service.createStocktake(req, 1L, 10L);

        assertNotNull(created.getId());
        assertTrue(created.getStocktakeCode().startsWith("KK-"));
        assertEquals(Stocktake.STATUS_IN_PROGRESS, created.getStatus());
        assertFalse(created.getItems().isEmpty());
    }

    /**
     * Kiểm tra cập nhật số đếm thực tế và hoàn tất phiếu khi có chênh lệch tồn kho.
     */
    @Test
    void completeStocktake_shouldAdjustStockAndCalculateDiscrepancyWhenCountDiffers() {
        StocktakeItemCountRequest initialItem = new StocktakeItemCountRequest();
        initialItem.setDrugId(101L);
        initialItem.setLotId(201L);

        StocktakeCreateRequest createReq = new StocktakeCreateRequest();
        createReq.setBranchId(1L);
        createReq.setCreatedBy(10L);
        createReq.setItems(List.of(initialItem));

        Stocktake created = service.createStocktake(createReq, 1L, 10L);

        // Đếm thực tế 92 so với tồn hệ thống 100 -> chênh lệch -8
        StocktakeItemCountRequest countReq = new StocktakeItemCountRequest();
        countReq.setLotId(201L);
        countReq.setCountedQuantity(92);
        countReq.setReason("Hao hụt vỡ vỉ");

        service.updateCountedItems(created.getId(), 1L, List.of(countReq));

        StocktakeCompleteRequest completeReq = new StocktakeCompleteRequest();
        completeReq.setCompletedBy(20L);

        Stocktake completed = service.completeStocktake(created.getId(), 1L, completeReq, 20L);

        assertEquals(Stocktake.STATUS_COMPLETED, completed.getStatus());
        assertEquals(-8, completed.getItems().get(0).getDiscrepancy());
        assertEquals(92, repository.findBranchLotSnapshot(1L, 201L).orElseThrow().currentQuantity);
    }

    /**
     * Kiểm tra chặn hoàn tất phiếu nếu còn dòng chưa nhập số lượng đếm thực tế.
     */
    @Test
    void completeStocktake_shouldThrowWhenAnyItemNotCounted() {
        StocktakeItemCountRequest initialItem = new StocktakeItemCountRequest();
        initialItem.setDrugId(101L);
        initialItem.setLotId(201L);

        StocktakeCreateRequest createReq = new StocktakeCreateRequest();
        createReq.setBranchId(1L);
        createReq.setCreatedBy(10L);
        createReq.setItems(List.of(initialItem));

        Stocktake created = service.createStocktake(createReq, 1L, 10L);

        assertThrows(IllegalStateException.class,
                () -> service.completeStocktake(created.getId(), 1L, new StocktakeCompleteRequest(), 10L));
    }
}