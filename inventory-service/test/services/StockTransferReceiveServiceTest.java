package services;

import models.stockTransfers.ReceiveTransferRequest;
import models.stockTransfers.ReceiveTransferResponse;
import org.junit.Before;
import org.junit.Test;
import play.libs.concurrent.HttpExecutionContext;
import repositories.StockTransferReceiveRepository;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit Test cho StockTransferReceiveService (BE-69).
 * Kiểm thử kiểm tra số thực nhận, số thiếu/hỏng, bắt buộc nhập lý do chênh lệch
 * và gọi ghi nhận giao dịch qua StockTransferReceiveRepository.
 */
public class StockTransferReceiveServiceTest {

    private StockTransferReceiveRepository mockReceiveRepo;
    private StockLedgerService mockLedgerService;
    private HttpExecutionContext mockEc;
    private StockTransferReceiveService service;

    @Before
    public void setUp() {
        mockReceiveRepo = mock(StockTransferReceiveRepository.class);
        mockLedgerService = mock(StockLedgerService.class);
        mockEc = mock(HttpExecutionContext.class);

        // Chạy đồng bộ trên luồng test để kiểm soát bất đồng bộ ổn định
        when(mockEc.current()).thenReturn((Executor) Runnable::run);

        service = new StockTransferReceiveService(mockReceiveRepo, mockLedgerService, mockEc);
    }

    /**
     * Nhận hàng có chênh lệch (thiếu và hỏng) nhưng có đầy đủ lý do hợp lệ:
     * trả về kết quả bàn giao gồm số thực nhận, thiếu/hỏng, lý do và trạng thái DISCREPANCY.
     */
    @Test
    public void receiveWithDiscrepancy_shouldSucceed_whenDiscrepancyHasReason() throws Exception {
        ReceiveTransferRequest request = new ReceiveTransferRequest();
        request.note = "Kiểm nhận lô hàng tại chi nhánh nhận";

        ReceiveTransferRequest.ItemDiscrepancy item = new ReceiveTransferRequest.ItemDiscrepancy();
        item.drugId = 1;
        item.lotId = 10;
        item.receivedQuantity = 15;
        item.missingQuantity = 3;
        item.damagedQuantity = 2;
        item.reason = "Thiếu 3 hộp và hỏng 2 hộp do va đập khi vận chuyển";
        request.items = List.of(item);

        ReceiveTransferResponse expected = new ReceiveTransferResponse();
        expected.transferId = 101L;
        expected.transferCode = "TF-202612030001";
        expected.sourceBranchId = 1;
        expected.targetBranchId = 2;
        expected.status = "DISCREPANCY";
        expected.hasDiscrepancy = true;

        when(mockReceiveRepo.recordReceiptDiscrepancy(
                eq(2), eq(101L), eq(5), eq(request), eq(mockLedgerService)
        )).thenReturn(expected);

        CompletionStage<ReceiveTransferResponse> stage =
                service.receiveWithDiscrepancy(2, 101L, 5, request);
        ReceiveTransferResponse result = stage.toCompletableFuture().get();

        assertNotNull(result);
        assertEquals(Long.valueOf(101L), result.transferId);
        assertEquals("DISCREPANCY", result.status);
        assertTrue(result.hasDiscrepancy);
        verify(mockReceiveRepo, times(1))
                .recordReceiptDiscrepancy(eq(2), eq(101L), eq(5), eq(request), eq(mockLedgerService));
    }

    /**
     * Nhận hàng đủ số lượng (không thiếu, không hỏng), không cần lý do vẫn hợp lệ.
     */
    @Test
    public void receiveWithDiscrepancy_shouldSucceed_whenNoDiscrepancyWithoutReason() throws Exception {
        ReceiveTransferRequest request = new ReceiveTransferRequest();
        ReceiveTransferRequest.ItemDiscrepancy item = new ReceiveTransferRequest.ItemDiscrepancy();
        item.drugId = 1;
        item.lotId = 10;
        item.receivedQuantity = 20;
        item.missingQuantity = 0;
        item.damagedQuantity = 0;
        item.reason = null;
        request.items = List.of(item);

        ReceiveTransferResponse expected = new ReceiveTransferResponse();
        expected.transferId = 102L;
        expected.status = "RECEIVED";
        expected.hasDiscrepancy = false;

        when(mockReceiveRepo.recordReceiptDiscrepancy(
                eq(2), eq(102L), eq(5), eq(request), eq(mockLedgerService)
        )).thenReturn(expected);

        ReceiveTransferResponse result = service
                .receiveWithDiscrepancy(2, 102L, 5, request)
                .toCompletableFuture().get();

        assertEquals("RECEIVED", result.status);
        assertFalse(result.hasDiscrepancy);
    }

    /**
     * Có số lượng thiếu nhưng để trống lý do -> phải ném IllegalArgumentException.
     */
    @Test(expected = IllegalArgumentException.class)
    public void receiveWithDiscrepancy_shouldThrow_whenMissingQuantityWithoutReason() {
        ReceiveTransferRequest request = new ReceiveTransferRequest();
        ReceiveTransferRequest.ItemDiscrepancy item = new ReceiveTransferRequest.ItemDiscrepancy();
        item.drugId = 1;
        item.lotId = 10;
        item.receivedQuantity = 18;
        item.missingQuantity = 2;
        item.damagedQuantity = 0;
        item.reason = "   ";
        request.items = List.of(item);

        service.receiveWithDiscrepancy(2, 101L, 5, request);
    }

    /**
     * Có số lượng hỏng nhưng thiếu lý do -> phải ném IllegalArgumentException.
     */
    @Test(expected = IllegalArgumentException.class)
    public void receiveWithDiscrepancy_shouldThrow_whenDamagedQuantityWithoutReason() {
        ReceiveTransferRequest request = new ReceiveTransferRequest();
        ReceiveTransferRequest.ItemDiscrepancy item = new ReceiveTransferRequest.ItemDiscrepancy();
        item.drugId = 1;
        item.lotId = 10;
        item.receivedQuantity = 17;
        item.missingQuantity = 0;
        item.damagedQuantity = 3;
        item.reason = "";
        request.items = List.of(item);

        service.receiveWithDiscrepancy(2, 101L, 5, request);
    }

    /**
     * Số lượng âm (thực nhận / thiếu / hỏng < 0) -> phải ném IllegalArgumentException.
     */
    @Test(expected = IllegalArgumentException.class)
    public void receiveWithDiscrepancy_shouldThrow_whenQuantityNegative() {
        ReceiveTransferRequest request = new ReceiveTransferRequest();
        ReceiveTransferRequest.ItemDiscrepancy item = new ReceiveTransferRequest.ItemDiscrepancy();
        item.drugId = 1;
        item.lotId = 10;
        item.receivedQuantity = -1;
        item.missingQuantity = 1;
        item.damagedQuantity = 0;
        item.reason = "Sai số lượng";
        request.items = List.of(item);

        service.receiveWithDiscrepancy(2, 101L, 5, request);
    }

    /**
     * Danh sách dòng nhận hàng rỗng -> phải ném IllegalArgumentException.
     */
    @Test(expected = IllegalArgumentException.class)
    public void receiveWithDiscrepancy_shouldThrow_whenItemsEmpty() {
        ReceiveTransferRequest request = new ReceiveTransferRequest();
        request.items = Collections.emptyList();

        service.receiveWithDiscrepancy(2, 101L, 5, request);
    }

    /**
     * Khi Repository ném lỗi trong giao dịch (VD: tổng số lượng không khớp phiếu chuyển),
     * Future hoàn tất với lỗi tương ứng.
     */
    @Test
    public void receiveWithDiscrepancy_shouldFailFuture_whenRepositoryThrows() throws Exception {
        ReceiveTransferRequest request = new ReceiveTransferRequest();
        ReceiveTransferRequest.ItemDiscrepancy item = new ReceiveTransferRequest.ItemDiscrepancy();
        item.drugId = 1;
        item.lotId = 10;
        item.receivedQuantity = 10;
        item.missingQuantity = 0;
        item.damagedQuantity = 0;
        request.items = List.of(item);

        when(mockReceiveRepo.recordReceiptDiscrepancy(
                eq(2), eq(101L), eq(5), eq(request), eq(mockLedgerService)
        )).thenThrow(new IllegalArgumentException("Tổng số lượng không khớp phiếu chuyển"));

        CompletionStage<ReceiveTransferResponse> stage =
                service.receiveWithDiscrepancy(2, 101L, 5, request);

        try {
            stage.toCompletableFuture().get();
            fail("Phải ném ngoại lệ khi Repository báo lỗi");
        } catch (Exception expected) {
            assertTrue(expected.getCause() instanceof IllegalArgumentException);
        }
    }
}