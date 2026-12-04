package services;

import models.stockTransfers.ApproveStockTransferRequestPayload;
import models.stockTransfers.ApproveStockTransferRequestResult;
import models.stockTransfers.StockTransferRequestDto;
import models.stockTransfers.StockTransferRequestItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import play.libs.concurrent.HttpExecutionContext;
import repositories.StockTransferRequestRepository;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit test cho luồng duyệt yêu cầu bổ sung hàng và sinh phiếu chuyển kho (BE-71).
 * Sử dụng Mockito giả lập StockTransferRequestRepository để chạy độc lập khi chưa có DB.
 */
class StockTransferRequestApprovalTest {

    private StockTransferRequestRepository requestRepository;
    private StockTransferRequestService requestService;

    @BeforeEach
    void setUp() {
        // Khởi tạo mock repository và execution context chạy đồng bộ trên 1 luồng cho test
        requestRepository = mock(StockTransferRequestRepository.class);
        HttpExecutionContext ec = new HttpExecutionContext(Runnable::run);
        requestService = new StockTransferRequestService(requestRepository, ec);
    }

    /**
     * Tạo dữ liệu mẫu cho một phiếu yêu cầu bổ sung hàng hợp lệ ở trạng thái REQUESTED.
     */
    private StockTransferRequestDto createSampleRequestedDto() {
        StockTransferRequestDto dto = new StockTransferRequestDto();
        dto.id = 10L;
        dto.requestCode = "TRQ-20261204140000";
        dto.requestingBranchId = 2;
        dto.sourceBranchId = 1;
        dto.status = "REQUESTED";
        dto.note = "Yêu cầu bổ sung đợt 1";

        StockTransferRequestItem item = new StockTransferRequestItem();
        item.setId(100L);
        item.setRequestId(10L);
        item.setDrugId(5);
        item.setLotId(20);
        item.setRequestedQuantity(30);

        dto.items = List.of(item);
        return dto;
    }

    /**
     * Giải nén exception gốc nếu bị bọc trong CompletionException / ExecutionException.
     */
    private Throwable unwrapException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null && (current instanceof CompletionException || current.getCause() != null && current instanceof java.util.concurrent.ExecutionException)) {
            current = current.getCause();
        }
        return current != null ? current : throwable;
    }

    @Test
    void approveRequestAndCreateTransfer_validRequested_approvesAndGeneratesTransferCode() throws Exception {
        // Chuẩn bị dữ liệu yêu cầu đang chờ duyệt (REQUESTED)
        StockTransferRequestDto currentDto = createSampleRequestedDto();
        when(requestRepository.findById(10L)).thenReturn(Optional.of(currentDto));

        StockTransferRequestDto approvedDto = createSampleRequestedDto();
        approvedDto.status = "APPROVED";
        approvedDto.note = "Yêu cầu bổ sung đợt 1 | Duyệt xuất kho";

        ApproveStockTransferRequestResult mockResult = new ApproveStockTransferRequestResult();
        mockResult.request = approvedDto;
        mockResult.generatedTransferId = 77L;
        mockResult.generatedTransferCode = "STF-20261204141500";

        when(requestRepository.approveAndCreateTransfer(
                eq(1), eq(9), eq(10L), eq(1), anyString(), eq("Duyệt xuất kho"),
                eq(java.util.Map.of(100L, 20))
        )).thenReturn(mockResult);

        ApproveStockTransferRequestPayload payload = new ApproveStockTransferRequestPayload();
        payload.sourceBranchId = 1;
        payload.note = "Duyệt xuất kho";
        ApproveStockTransferRequestPayload.ApprovedItemInput approvedItem =
                new ApproveStockTransferRequestPayload.ApprovedItemInput();
        approvedItem.requestItemId = 100L;
        approvedItem.approvedQuantity = 20;
        payload.items = List.of(approvedItem);

        // Thực thi phương thức duyệt yêu cầu
        ApproveStockTransferRequestResult result = requestService
                .approveRequestAndCreateTransfer(1, 10L, 9, payload)
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);

        // Kiểm tra kết quả trả về
        assertNotNull(result);
        assertNotNull(result.request);
        assertEquals("APPROVED", result.request.status);
        assertEquals(77L, result.generatedTransferId);
        assertNotNull(result.generatedTransferCode);
        assertTrue(result.generatedTransferCode.startsWith("STF-"));

        // Kiểm tra repository được gọi đúng 1 lần với mã phiếu chuyển kho tiền tố STF-
        verify(requestRepository, times(1)).approveAndCreateTransfer(
                eq(1), eq(9), eq(10L), eq(1), startsWith("STF-"), eq("Duyệt xuất kho"),
                eq(java.util.Map.of(100L, 20))
        );
    }

    @Test
    void approveRequestAndCreateTransfer_alreadyApproved_throwsIllegalStateException() throws Exception {
        // Giả lập phiếu đã được duyệt trước đó
        StockTransferRequestDto alreadyApproved = createSampleRequestedDto();
        alreadyApproved.status = "APPROVED";
        when(requestRepository.findById(10L)).thenReturn(Optional.of(alreadyApproved));

        CompletionException ex = assertThrows(
                CompletionException.class,
                () -> requestService.approveRequestAndCreateTransfer(1, 10L, 9, null)
                        .toCompletableFuture()
                        .join()
        );

        Throwable cause = unwrapException(ex);
        assertInstanceOf(IllegalStateException.class, cause);
        assertTrue(cause.getMessage().contains("REQUESTED"));
        verify(requestRepository, never()).approveAndCreateTransfer(
                anyInt(), anyInt(), anyLong(), any(), anyString(), any(), anyMap()
        );
    }

    @Test
    void approveRequestAndCreateTransfer_notFound_throwsIllegalArgumentException() throws Exception {
        // Giả lập không tìm thấy phiếu yêu cầu theo ID
        when(requestRepository.findById(999L)).thenReturn(Optional.empty());

        CompletionException ex = assertThrows(
                CompletionException.class,
                () -> requestService.approveRequestAndCreateTransfer(1, 999L, 9, null)
                        .toCompletableFuture()
                        .join()
        );

        Throwable cause = unwrapException(ex);
        assertInstanceOf(IllegalArgumentException.class, cause);
        assertTrue(cause.getMessage().contains("999"));
    }

    @Test
    void approveRequestAndCreateTransfer_sameSourceAndRequestingBranch_throwsIllegalArgumentException() throws Exception {
        // Chi nhánh nguồn trùng với chi nhánh yêu cầu bổ sung (cùng = 2)
        StockTransferRequestDto currentDto = createSampleRequestedDto();
        currentDto.requestingBranchId = 2;
        currentDto.sourceBranchId = null;
        when(requestRepository.findById(10L)).thenReturn(Optional.of(currentDto));

        ApproveStockTransferRequestPayload payload = new ApproveStockTransferRequestPayload();
        payload.sourceBranchId = 2;

        CompletionException ex = assertThrows(
                CompletionException.class,
                () -> requestService.approveRequestAndCreateTransfer(2, 10L, 9, payload)
                        .toCompletableFuture()
                        .join()
        );

        Throwable cause = unwrapException(ex);
        assertInstanceOf(IllegalArgumentException.class, cause);
        assertTrue(cause.getMessage().contains("khác nhau"));
    }

    @Test
    void approveRequestAndCreateTransfer_emptyItems_throwsIllegalArgumentException() throws Exception {
        // Phiếu yêu cầu không có dòng thuốc nào
        StockTransferRequestDto emptyItemsDto = createSampleRequestedDto();
        emptyItemsDto.items = Collections.emptyList();
        when(requestRepository.findById(10L)).thenReturn(Optional.of(emptyItemsDto));

        CompletionException ex = assertThrows(
                CompletionException.class,
                () -> requestService.approveRequestAndCreateTransfer(1, 10L, 9, null)
                        .toCompletableFuture()
                        .join()
        );

        Throwable cause = unwrapException(ex);
        assertInstanceOf(IllegalArgumentException.class, cause);
        assertTrue(cause.getMessage().contains("dòng thuốc"));
    }

    @Test
    void approveRequestAndCreateTransfer_quantityAboveRequested_isRejected() throws Exception {
        when(requestRepository.findById(10L)).thenReturn(Optional.of(createSampleRequestedDto()));
        ApproveStockTransferRequestPayload payload = new ApproveStockTransferRequestPayload();
        payload.sourceBranchId = 1;
        ApproveStockTransferRequestPayload.ApprovedItemInput input =
                new ApproveStockTransferRequestPayload.ApprovedItemInput();
        input.requestItemId = 100L;
        input.approvedQuantity = 31;
        payload.items = List.of(input);

        CompletionException ex = assertThrows(
                CompletionException.class,
                () -> requestService.approveRequestAndCreateTransfer(1, 10L, 9, payload)
                        .toCompletableFuture().join());

        assertInstanceOf(IllegalArgumentException.class, unwrapException(ex));
        verify(requestRepository, never()).approveAndCreateTransfer(
                anyInt(), anyInt(), anyLong(), any(), anyString(), any(), anyMap());
    }
}