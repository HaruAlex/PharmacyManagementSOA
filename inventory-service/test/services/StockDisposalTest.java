package services;

import models.disposals.Disposal;
import models.disposals.DisposalCreateRequest;
import models.disposals.DisposalDetail;
import models.disposals.DisposalResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import repositories.disposals.DisposalRepository;
import repositories.disposals.InMemoryDisposalRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * [BE-74] Unit test cho nghiệp vụ tạo phiếu hủy thuốc hết hạn hoặc hư hỏng
 * và kết quả bàn giao gồm Disposals + DisposalDetails.
 */
class StockDisposalTest {

    private InMemoryDisposalRepository repository;
    private StockDisposalService disposalService;
    private DisposalRepository mockedRepository;
    private StockDisposalService serviceWithMock;

    @BeforeEach
    void setUp() {
        // Khởi tạo repository in-memory có sẵn dữ liệu lô mẫu (LOT-EXP-01: 60, LOT-DMG-02: 40)
        repository = new InMemoryDisposalRepository();
        disposalService = new StockDisposalService(repository);

        // Khởi tạo mock repository trực tiếp bằng Mockito.mock để không phụ thuộc MockitoExtension
        mockedRepository = Mockito.mock(DisposalRepository.class);
        serviceWithMock = new StockDisposalService(mockedRepository);
    }

    /**
     * Tạo payload mẫu cho phiếu hủy thuốc hết hạn hoặc hư hỏng.
     */
    private DisposalCreateRequest buildRequest(
            String headerReason,
            Long lotId,
            String lotNumber,
            int quantity,
            String detailReason
    ) {
        DisposalCreateRequest.DisposalDetailRequest line = new DisposalCreateRequest.DisposalDetailRequest();
        line.setDrugId(101L);
        line.setLotId(lotId);
        line.setLotNumber(lotNumber);
        line.setQuantity(quantity);
        line.setDisposalReason(detailReason);
        line.setNote("Biên bản hủy lô thuốc");

        DisposalCreateRequest req = new DisposalCreateRequest();
        req.setBranchId(1L);
        req.setCreatedBy(20L);
        req.setReason(headerReason);
        req.setNote("Hủy định kỳ cuối tháng");
        req.setDetails(List.of(line));
        return req;
    }

    @Test
    void createDisposal_expiredOrDamagedValidRequest_returnsDisposalAndDetailsAndUpdatesStock() {
        // Lô 301 tại chi nhánh 1 có tồn ban đầu 60; hủy 15 do hết hạn -> tồn còn 45
        DisposalCreateRequest req = buildRequest(
                "Hủy thuốc hết hạn và hư hỏng",
                301L,
                "LOT-EXP-01",
                15,
                DisposalDetail.REASON_EXPIRED
        );

        DisposalResult result = disposalService.createDisposal(req);

        assertNotNull(result);

        // 1. Kiểm tra phiếu hủy (Disposals)
        Disposal disposal = result.getDisposal();
        assertNotNull(disposal);
        assertNotNull(disposal.getId());
        assertNotNull(disposal.getDisposalCode());
        assertTrue(disposal.getDisposalCode().startsWith("HUY-"));
        assertEquals(1L, disposal.getBranchId());
        assertEquals(20L, disposal.getCreatedBy());
        assertEquals("Hủy thuốc hết hạn và hư hỏng", disposal.getReason());
        assertEquals(Disposal.STATUS_COMPLETED, disposal.getStatus());
        assertEquals(15, disposal.getTotalQuantity());
        assertNotNull(disposal.getCreatedAt());

        // 2. Kiểm tra danh sách chi tiết hủy (DisposalDetails)
        List<DisposalDetail> details = result.getDetails();
        assertNotNull(details);
        assertEquals(1, details.size());

        DisposalDetail detail = details.get(0);
        assertNotNull(detail.getId());
        assertEquals(disposal.getId(), detail.getDisposalId());
        assertEquals(101L, detail.getDrugId());
        assertEquals(301L, detail.getLotId());
        assertEquals("LOT-EXP-01", detail.getLotNumber());
        assertEquals(60, detail.getBeforeQuantity());
        assertEquals(15, detail.getQuantity());
        assertEquals(45, detail.getAfterQuantity());
        assertEquals(DisposalDetail.REASON_EXPIRED, detail.getDisposalReason());
        assertNotNull(detail.getCreatedAt());

        // 3. Kiểm tra tồn kho lô thuốc trong repository đã được trừ đúng
        DisposalRepository.LotStockSnapshot updatedStock = repository.findLotStock(1L, 301L).orElseThrow();
        assertEquals(45, updatedStock.currentQuantity);
    }

    @Test
    void createDisposal_missingReason_throwsIllegalArgumentException() {
        DisposalCreateRequest nullReasonReq = buildRequest(null, 301L, "LOT-EXP-01", 5, DisposalDetail.REASON_EXPIRED);
        assertThrows(IllegalArgumentException.class, () -> disposalService.createDisposal(nullReasonReq));

        DisposalCreateRequest blankReasonReq = buildRequest("   ", 301L, "LOT-EXP-01", 5, DisposalDetail.REASON_DAMAGED);
        assertThrows(IllegalArgumentException.class, () -> disposalService.createDisposal(blankReasonReq));

        // Tồn kho lô 301 vẫn giữ nguyên 60
        assertEquals(60, repository.findLotStock(1L, 301L).orElseThrow().currentQuantity);
    }

    @Test
    void createDisposal_nonPositiveQuantity_throwsIllegalArgumentException() {
        DisposalCreateRequest zeroQtyReq = buildRequest(DisposalDetail.REASON_DAMAGED, 302L, "LOT-DMG-02", 0, null);
        assertThrows(IllegalArgumentException.class, () -> disposalService.createDisposal(zeroQtyReq));

        DisposalCreateRequest negativeQtyReq = buildRequest(DisposalDetail.REASON_DAMAGED, 302L, "LOT-DMG-02", -5, null);
        assertThrows(IllegalArgumentException.class, () -> disposalService.createDisposal(negativeQtyReq));
    }

    @Test
    void createDisposal_exceedsAvailableStock_throwsIllegalArgumentException() {
        // Lô 302 chỉ có tồn 40, yêu cầu hủy 50 sẽ vượt tồn kho
        DisposalCreateRequest overStockReq = buildRequest(
                DisposalDetail.REASON_DAMAGED,
                302L,
                "LOT-DMG-02",
                50,
                DisposalDetail.REASON_DAMAGED
        );

        assertThrows(IllegalArgumentException.class, () -> disposalService.createDisposal(overStockReq));
        assertEquals(40, repository.findLotStock(1L, 302L).orElseThrow().currentQuantity);
    }

    @Test
    void createDisposal_emptyDetails_doesNotTouchRepository() {
        DisposalCreateRequest emptyReq = new DisposalCreateRequest();
        emptyReq.setBranchId(1L);
        emptyReq.setCreatedBy(20L);
        emptyReq.setReason(DisposalDetail.REASON_EXPIRED);
        emptyReq.setDetails(List.of());

        assertThrows(IllegalArgumentException.class, () -> serviceWithMock.createDisposal(emptyReq));
        verifyNoInteractions(mockedRepository);
    }
}