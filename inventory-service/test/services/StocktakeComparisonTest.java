package services;

import models.stocktakes.Stocktake;
import models.stocktakes.StocktakeComparisonResponse;
import models.stocktakes.StocktakeCompleteRequest;
import models.stocktakes.StocktakeItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.stocktakes.StocktakeRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit test cho luồng BE-72: Hoàn thiện kiểm kê và so sánh tồn thực tế
 * (systemQuantity / actualQuantity) trên StocktakeService.
 */
class StocktakeComparisonTest {

    private StocktakeRepository stocktakeRepository;
    private StocktakeService stocktakeService;

    @BeforeEach
    void setUp() {
        // Khởi tạo mock StocktakeRepository để kiểm thử độc lập từng nhánh logic
        stocktakeRepository = mock(StocktakeRepository.class);
        stocktakeService = new StocktakeService(stocktakeRepository);
        when(stocktakeRepository.save(any(Stocktake.class))).thenAnswer(inv -> inv.getArgument(0));
        doCallRealMethod().when(stocktakeRepository).completeAtomically(any(Stocktake.class), any());
    }

    /**
     * Tạo phiếu kiểm kê mẫu đang ở trạng thái DANG_KIEM_KE.
     */
    private Stocktake createInProgressStocktake(Long id, Long branchId, List<StocktakeItem> items) {
        Stocktake stocktake = new Stocktake();
        stocktake.setId(id);
        stocktake.setStocktakeCode("KK-20261204-001");
        stocktake.setBranchId(branchId);
        stocktake.setStatus(Stocktake.STATUS_IN_PROGRESS);
        stocktake.setCreatedBy(10L);
        stocktake.setCreatedAt(Instant.now());
        stocktake.setItems(items);
        return stocktake;
    }

    /**
     * Tạo một dòng chi tiết kiểm kê với tồn sổ sách và số lượng đếm thực tế.
     */
    private StocktakeItem createItem(Long id, Long drugId, Long lotId, String lotNumber, int systemQty, Integer countedQty, String reason) {
        StocktakeItem item = new StocktakeItem();
        item.setId(id);
        item.setDrugId(drugId);
        item.setLotId(lotId);
        item.setLotNumber(lotNumber);
        item.setSystemQuantity(systemQty);
        item.setCountedQuantity(countedQty);
        item.setReason(reason);
        return item;
    }

    @Test
    void completeAndCompare_mixedDiscrepancies_calculatesComparisonAndAdjustsStock() {
        // Dòng 1: KHOP (100 vs 100)
        StocktakeItem matchedItem = createItem(1L, 101L, 201L, "LOT-01", 100, 100, null);
        // Dòng 2: THIEU (80 vs 65 -> chênh lệch -15)
        StocktakeItem shortageItem = createItem(2L, 102L, 202L, "LOT-02", 80, 65, "Hao hụt quầy");
        // Dòng 3: THUA (50 vs 62 -> chênh lệch +12)
        StocktakeItem surplusItem = createItem(3L, 103L, 203L, "LOT-03", 50, 62, "Đếm dư lô mới");

        Stocktake stocktake = createInProgressStocktake(1L, 1L, List.of(matchedItem, shortageItem, surplusItem));
        when(stocktakeRepository.findById(1L)).thenReturn(Optional.of(stocktake));
        when(stocktakeRepository.adjustBranchLotStock(1L, 102L, 202L, 65)).thenReturn(65);
        when(stocktakeRepository.adjustBranchLotStock(1L, 103L, 203L, 62)).thenReturn(62);

        StocktakeCompleteRequest request = new StocktakeCompleteRequest();
        request.setCompletedBy(25L);
        request.setNote("Chốt kiểm kê cuối ngày");

        StocktakeComparisonResponse response = stocktakeService.completeAndCompare(1L, request);

        // Kiểm tra thông tin tổng hợp phiếu kiểm kê
        assertNotNull(response);
        assertEquals(1L, response.getStocktakeId());
        assertEquals("KK-20261204-001", response.getStocktakeCode());
        assertEquals(1L, response.getBranchId());
        assertEquals(Stocktake.STATUS_COMPLETED, response.getStatus());
        assertEquals(25L, response.getCompletedBy());
        assertNotNull(response.getCompletedAt());

        // Kiểm tra thống kê số lượng và chênh lệch toàn phiếu (tổng sys = 230, tổng act = 227, lệch = -3)
        assertEquals(3, response.getTotalItems());
        assertEquals(1, response.getMatchedItems());
        assertEquals(2, response.getDiscrepantItems());
        assertEquals(230, response.getTotalSystemQuantity());
        assertEquals(227, response.getTotalActualQuantity());
        assertEquals(-3, response.getTotalDiscrepancy());

        // Kiểm tra từng dòng so sánh systemQuantity / actualQuantity
        assertEquals(3, response.getItems().size());

        StocktakeComparisonResponse.StocktakeComparisonItem line0 = response.getItems().get(0);
        assertEquals(100, line0.getSystemQuantity());
        assertEquals(100, line0.getActualQuantity());
        assertEquals(0, line0.getDiscrepancy());
        assertEquals("KHOP", line0.getComparisonStatus());

        StocktakeComparisonResponse.StocktakeComparisonItem line1 = response.getItems().get(1);
        assertEquals(80, line1.getSystemQuantity());
        assertEquals(65, line1.getActualQuantity());
        assertEquals(-15, line1.getDiscrepancy());
        assertEquals("THIEU", line1.getComparisonStatus());

        StocktakeComparisonResponse.StocktakeComparisonItem line2 = response.getItems().get(2);
        assertEquals(50, line2.getSystemQuantity());
        assertEquals(62, line2.getActualQuantity());
        assertEquals(12, line2.getDiscrepancy());
        assertEquals("THUA", line2.getComparisonStatus());

        // Chỉ 2 dòng lệch tồn mới điều chỉnh kho và ghi thẻ kho
        verify(stocktakeRepository, times(1)).adjustBranchLotStock(1L, 102L, 202L, 65);
        verify(stocktakeRepository, times(1)).adjustBranchLotStock(1L, 103L, 203L, 62);
        verify(stocktakeRepository, never()).adjustBranchLotStock(eq(1L), eq(101L), eq(201L), anyInt());
        verify(stocktakeRepository, times(1)).recordStocktakeLedger(1L, 102L, 202L, 1L, -15, 65, 25L, "Hao hụt quầy");
        verify(stocktakeRepository, times(1)).recordStocktakeLedger(1L, 103L, 203L, 1L, 12, 62, 25L, "Đếm dư lô mới");
        verify(stocktakeRepository, times(1)).save(any(Stocktake.class));
    }

    @Test
    void completeAndCompare_nullCountedQuantity_defaultsActualQuantityToSystemQuantity() {
        // Khi chưa có dữ liệu đếm thực tế (countedQuantity == null), mặc định lấy bằng systemQuantity
        StocktakeItem uncountedItem = createItem(10L, 105L, 205L, "LOT-05", 40, null, null);
        Stocktake stocktake = createInProgressStocktake(2L, 1L, List.of(uncountedItem));
        when(stocktakeRepository.findById(2L)).thenReturn(Optional.of(stocktake));

        StocktakeComparisonResponse response = stocktakeService.completeAndCompare(2L, null);

        assertEquals(Stocktake.STATUS_COMPLETED, response.getStatus());
        assertEquals(1, response.getTotalItems());
        assertEquals(1, response.getMatchedItems());
        assertEquals(0, response.getDiscrepantItems());
        assertEquals(40, response.getTotalSystemQuantity());
        assertEquals(40, response.getTotalActualQuantity());
        assertEquals(0, response.getTotalDiscrepancy());

        StocktakeComparisonResponse.StocktakeComparisonItem line = response.getItems().get(0);
        assertEquals(40, line.getSystemQuantity());
        assertEquals(40, line.getActualQuantity());
        assertEquals(0, line.getDiscrepancy());
        assertEquals("KHOP", line.getComparisonStatus());

        // Không có chênh lệch nên không gọi điều chỉnh tồn kho
        verify(stocktakeRepository, never()).adjustBranchLotStock(any(), any(), any(), anyInt());
        verify(stocktakeRepository, never()).recordStocktakeLedger(any(), any(), any(), any(), anyInt(), anyInt(), any(), any());
    }

    @Test
    void completeAndCompare_cancelledStocktake_throwsIllegalStateException() {
        Stocktake cancelled = createInProgressStocktake(3L, 1L, List.of());
        cancelled.setStatus(Stocktake.STATUS_CANCELLED);
        when(stocktakeRepository.findById(3L)).thenReturn(Optional.of(cancelled));

        assertThrows(IllegalStateException.class, () -> stocktakeService.completeAndCompare(3L, null));
        verify(stocktakeRepository, never()).save(any());
    }

    @Test
    void completeAndCompare_notFound_throwsIllegalArgumentException() {
        when(stocktakeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> stocktakeService.completeAndCompare(999L, null));
    }
}