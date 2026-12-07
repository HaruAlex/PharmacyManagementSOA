package services;

import models.common.PagedResponse;
import models.stockTransfers.StockTransferRequestDto;
import models.stockTransfers.StockTransferRequestEntity;
import models.stockTransfers.StockTransferRequestItem;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import play.libs.concurrent.HttpExecutionContext;
import repositories.StockTransferRequestRepository;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Bộ unit test kiểm thử nghiệp vụ Yêu cầu bổ sung hàng (Stock Transfer Requests - BE-70).
 * Sử dụng Mockito để giả lập StockTransferRequestRepository, chạy ổn định khi chưa có DB thật.
 */
public class StockTransferRequestServiceTest {

    private StockTransferRequestRepository requestRepository;
    private StockTransferRequestService requestService;

    @Before
    public void setUp() {
        // Khởi tạo mock repository và HttpExecutionContext chạy trên executor đơn luồng cho test
        requestRepository = mock(StockTransferRequestRepository.class);
        HttpExecutionContext ec = new HttpExecutionContext(Executors.newSingleThreadExecutor());
        requestService = new StockTransferRequestService(requestRepository, ec);
    }

    /**
     * Tạo nhanh một dòng thuốc mẫu hợp lệ cho các test case.
     */
    private StockTransferRequestItem sampleItem(int drugId, Integer lotId, int requestedQuantity) {
        StockTransferRequestItem item = new StockTransferRequestItem();
        item.setDrugId(drugId);
        item.setLotId(lotId);
        item.setRequestedQuantity(requestedQuantity);
        return item;
    }

    @Test
    public void createRequest_validInput_createsRequestedEntityAndReturnsDto() throws Exception {
        // Giả lập DB sinh ra ID = 101 khi lưu phiếu yêu cầu bổ sung hàng
        when(requestRepository.insertRequest(any(StockTransferRequestEntity.class))).thenReturn(101L);

        List<StockTransferRequestItem> items = List.of(sampleItem(5, 20, 45));
        StockTransferRequestDto result = requestService
                .createRequest(2, 1, "Bổ sung thuốc cho chi nhánh 2", 7, items)
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);

        assertNotNull(result);
        assertEquals(Long.valueOf(101L), result.id);
        assertNotNull(result.requestCode);
        assertTrue("Mã phiếu phải bắt đầu bằng TRQ-", result.requestCode.startsWith("TRQ-"));
        assertEquals(Integer.valueOf(2), result.requestingBranchId);
        assertEquals(Integer.valueOf(1), result.sourceBranchId);
        assertEquals("REQUESTED", result.status);
        assertEquals("Bổ sung thuốc cho chi nhánh 2", result.note);
        assertEquals(Integer.valueOf(7), result.createdBy);
        assertEquals(1, result.items.size());

        // Bắt entity thực tế truyền xuống repository để xác minh trạng thái và chi nhánh
        ArgumentCaptor<StockTransferRequestEntity> captor = ArgumentCaptor.forClass(StockTransferRequestEntity.class);
        verify(requestRepository, times(1)).insertRequest(captor.capture());
        StockTransferRequestEntity savedEntity = captor.getValue();
        assertEquals("REQUESTED", savedEntity.getStatus());
        assertEquals(Integer.valueOf(2), savedEntity.getRequestingBranchId());
        assertEquals(Integer.valueOf(1), savedEntity.getSourceBranchId());
    }

    @Test
    public void createRequest_sameSourceAndRequestingBranch_throwsIllegalArgumentException() {
        List<StockTransferRequestItem> items = List.of(sampleItem(1, null, 10));

        // Chi nhánh nguồn trùng chi nhánh yêu cầu bổ sung -> phải chặn ngay từ tầng service
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> requestService.createRequest(2, 2, "Trùng chi nhánh", 1, items)
        );
        assertTrue(ex.getMessage().contains("khác nhau"));
        verifyNoInteractions(requestRepository);
    }

    @Test
    public void createRequest_emptyItems_throwsIllegalArgumentException() {
        // Danh sách thuốc rỗng -> không cho phép tạo phiếu
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> requestService.createRequest(2, 1, "Thiếu thuốc", 1, Collections.emptyList())
        );
        assertTrue(ex.getMessage().contains("ít nhất 1 dòng thuốc"));
        verifyNoInteractions(requestRepository);
    }

    @Test
    public void createRequest_nonPositiveQuantity_throwsIllegalArgumentException() {
        List<StockTransferRequestItem> items = List.of(sampleItem(1, 3, 0));

        // Số lượng yêu cầu <= 0 -> báo lỗi tham số
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> requestService.createRequest(2, 1, "Số lượng không hợp lệ", 1, items)
        );
        assertTrue(ex.getMessage().contains("lớn hơn 0"));
        verifyNoInteractions(requestRepository);
    }

    @Test
    public void listRequests_validPagingAndSort_returnsPagedResponse() throws Exception {
        StockTransferRequestDto dto = new StockTransferRequestDto();
        dto.id = 12L;
        dto.requestCode = "TRQ-20261203223000";
        dto.requestingBranchId = 2;
        dto.sourceBranchId = 1;
        dto.status = "REQUESTED";

        PagedResponse mockPage = new PagedResponse(List.of(dto), 1, 20, 1L);
        when(requestRepository.findRequests(2, 1, "REQUESTED", 1, 20, "ASC")).thenReturn(mockPage);

        PagedResponse result = requestService
                .listRequests(2, 1, "REQUESTED", 1, 20, "createdAt,asc")
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);

        assertNotNull(result);
        assertNotNull(result.getItems());
        assertEquals(1, result.getItems().size());
        verify(requestRepository, times(1)).findRequests(2, 1, "REQUESTED", 1, 20, "ASC");
    }

    @Test
    public void listRequests_invalidPageSize_throwsIllegalArgumentException() {
        // size vượt quá giới hạn 100 -> báo lỗi ngay
        assertThrows(
                IllegalArgumentException.class,
                () -> requestService.listRequests(2, null, null, 1, 101, null)
        );
        verifyNoInteractions(requestRepository);
    }

    @Test
    public void getRequestById_existingId_returnsOptionalDto() throws Exception {
        StockTransferRequestDto dto = new StockTransferRequestDto();
        dto.id = 55L;
        dto.requestCode = "TRQ-20261203223100";
        dto.status = "REQUESTED";

        when(requestRepository.findById(55L, 2)).thenReturn(Optional.of(dto));

        Optional<StockTransferRequestDto> result = requestService
                .getRequestById(55L, 2)
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);

        assertTrue(result.isPresent());
        assertEquals(Long.valueOf(55L), result.get().id);
        verify(requestRepository).findById(55L, 2);
    }

    @Test
    public void rejectRequest_validRequest_updatesStatusToRejected() throws Exception {
        StockTransferRequestDto rejectedDto = new StockTransferRequestDto();
        rejectedDto.id = 15L;
        rejectedDto.status = "REJECTED";
        rejectedDto.note = "Bổ sung thuốc | Kho nguồn tạm hết hàng";

        when(requestRepository.updateStatus(2, 15L, "REJECTED", "Kho nguồn tạm hết hàng"))
                .thenReturn(Optional.of(rejectedDto));

        Optional<StockTransferRequestDto> result = requestService
                .rejectRequest(2, 15L, "Kho nguồn tạm hết hàng")
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);

        assertTrue(result.isPresent());
        assertEquals("REJECTED", result.get().status);
    }

    @Test
    public void rejectRequest_alreadyProcessed_propagatesIllegalStateException() throws Exception {
        // Giả lập phiếu không còn ở trạng thái REQUESTED
        when(requestRepository.updateStatus(eq(2), eq(15L), eq("REJECTED"), any()))
                .thenThrow(new IllegalStateException("Chỉ có thể cập nhật yêu cầu ở trạng thái REQUESTED"));

        CompletionException ex = assertThrows(
                CompletionException.class,
                () -> requestService.rejectRequest(2, 15L, "Lý do").toCompletableFuture().join()
        );
        assertTrue(ex.getCause() instanceof IllegalStateException);
    }
}