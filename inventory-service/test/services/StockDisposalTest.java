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
 * [BE-74] Unit test cho StockDisposalService sau khi bổ sung:
 * - Validate lý do hủy theo enum EXPIRED / DAMAGED
 * - Chặn trùng lotId trong cùng phiếu hủy
 * - Lấy drugId từ snapshot tồn kho và trừ tồn chính xác
 * - Validate tham số của getDisposalById và getDisposalsByBranch
 */
class StockDisposalTest {

    private InMemoryDisposalRepository repository;
    private StockDisposalService disposalService;
    private DisposalRepository mockedRepository;
    private StockDisposalService serviceWithMock;

    @BeforeEach
    void setUp() {
        // Khởi tạo InMemoryDisposalRepository với lô mẫu: LOT 301 (60), LOT 302 (40)
        repository = new InMemoryDisposalRepository();
        disposalService = new StockDisposalService(repository);

        // Khởi tạo mock repository để kiểm tra không gọi xuống DB/repo khi validate lỗi
        mockedRepository = Mockito.mock(DisposalRepository.class);
        serviceWithMock = new StockDisposalService(mockedRepository);
    }

    /**
     * Tạo payload mẫu cho phiếu hủy thuốc.
     */
    private DisposalCreateRequest buildRequest(
            String headerReason,
            Long lotId,
            String lotNumber,
            int quantity,
            String detailReason
    ) {
        DisposalCreateRequest.DisposalDetailRequest line = new DisposalCreateRequest.DisposalDetailRequest();
        line.setDrugId(999L); // Cố tình truyền khác để kiểm tra service lấy drugId từ snapshot
        line.setLotId(lotId);
        line.setLotNumber(lotNumber);
        line.setQuantity(quantity);
        line.setDisposalReason(detailReason);
        line.setNote("Biên bản hủy lô thuốc");

        DisposalCreateRequest req = new DisposalCreateRequest();
        req.setBranchId(1L);
        req.setCreatedBy(20L);
        req.setReason(headerReason);
        req.setNote("Hủy định kỳ");
        req.setDetails(List.of(line));
        return req;
    }

    @Test
    void createDisposal_validExpiredReason_returnsDisposalDetailsAndUpdatesStock() {
        // Lô 301 tại chi nhánh 1 có tồn ban đầu 60; hủy 15 -> tồn còn 45
        DisposalCreateRequest req = buildRequest(
                StockDisposalService.DisposalReason.EXPIRED.name(),
                301L,
                "LOT-EXP-01",
                15,
                StockDisposalService.DisposalReason.EXPIRED.name()
        );

        DisposalResult result = disposalService.createDisposal(req);

        assertNotNull(result);

        // Kiểm tra phiếu hủy (Disposals)
        Disposal disposal = result.getDisposal();
        assertNotNull(disposal);
        assertNotNull(disposal.getId());
        assertNotNull(disposal.getDisposalCode());
        assertTrue(disposal.getDisposalCode().startsWith("HUY-"));
        assertEquals(1L, disposal.getBranchId());
        assertEquals(20L, disposal.getCreatedBy());
        assertEquals("EXPIRED", disposal.getReason());
        assertEquals(Disposal.STATUS_COMPLETED, disposal.getStatus());
        assertEquals(15, disposal.getTotalQuantity());
        assertNotNull(disposal.getCreatedAt());

        // Kiểm tra danh sách chi tiết hủy (DisposalDetails)
        List<DisposalDetail> details = result.getDetails();
        assertNotNull(details);
        assertEquals(1, details.size());

        DisposalDetail detail = details.get(0);
        assertNotNull(detail.getId());
        assertEquals(disposal.getId(), detail.getDisposalId());
        assertEquals(101L, detail.getDrugId()); // Lấy drugId từ snapshot (101L), không lấy 999L từ request
        assertEquals(301L, detail.getLotId());
        assertEquals("LOT-EXP-01", detail.getLotNumber());
        assertEquals(60, detail.getBeforeQuantity());
        assertEquals(15, detail.getQuantity());
        assertEquals(45, detail.getAfterQuantity());
        assertEquals("EXPIRED", detail.getDisposalReason());
        assertNotNull(detail.getCreatedAt());

        // Kiểm tra tồn kho đã cập nhật đúng trong repository
        assertEquals(45, repository.findLotStock(1L, 301L).orElseThrow().currentQuantity);
    }

    @Test
    void createDisposal_invalidOrMissingReason_throwsIllegalArgumentException() {
        DisposalCreateRequest invalidReasonReq = buildRequest(
                "KHONG_HOP_LE",
                301L,
                "LOT-EXP-01",
                10,
                null
        );
        assertThrows(IllegalArgumentException.class, () -> disposalService.createDisposal(invalidReasonReq));

        DisposalCreateRequest blankReasonReq = buildRequest(
                "   ",
                301L,
                "LOT-EXP-01",
                10,
                null
        );
        assertThrows(IllegalArgumentException.class, () -> disposalService.createDisposal(blankReasonReq));

        assertEquals(60, repository.findLotStock(1L, 301L).orElseThrow().currentQuantity);
    }

    @Test
    void createDisposal_duplicateLotId_throwsIllegalArgumentException() {
        DisposalCreateRequest.DisposalDetailRequest line1 = new DisposalCreateRequest.DisposalDetailRequest();
        line1.setLotId(301L);
        line1.setQuantity(10);

        DisposalCreateRequest.DisposalDetailRequest line2 = new DisposalCreateRequest.DisposalDetailRequest();
        line2.setLotId(301L);
        line2.setQuantity(5);

        DisposalCreateRequest dupReq = new DisposalCreateRequest();
        dupReq.setBranchId(1L);
        dupReq.setCreatedBy(20L);
        dupReq.setReason(StockDisposalService.DisposalReason.DAMAGED.name());
        dupReq.setDetails(List.of(line1, line2));

        assertThrows(IllegalArgumentException.class, () -> disposalService.createDisposal(dupReq));
        assertEquals(60, repository.findLotStock(1L, 301L).orElseThrow().currentQuantity);
    }

    @Test
    void createDisposal_nonPositiveOrExceedStock_throwsIllegalArgumentException() {
        DisposalCreateRequest zeroQtyReq = buildRequest(
                StockDisposalService.DisposalReason.DAMAGED.name(),
                302L,
                "LOT-DMG-02",
                0,
                null
        );
        assertThrows(IllegalArgumentException.class, () -> disposalService.createDisposal(zeroQtyReq));

        // Lô 302 chỉ có 40 tồn, hủy 50 vượt tồn kho
        DisposalCreateRequest overStockReq = buildRequest(
                StockDisposalService.DisposalReason.DAMAGED.name(),
                302L,
                "LOT-DMG-02",
                50,
                null
        );
        assertThrows(IllegalArgumentException.class, () -> disposalService.createDisposal(overStockReq));
        assertEquals(40, repository.findLotStock(1L, 302L).orElseThrow().currentQuantity);
    }

    @Test
    void commitDisposalWithStaleLotDoesNotPartiallyUpdateStock() {
        Disposal disposal = new Disposal();
        disposal.setBranchId(1L);
        disposal.setCreatedBy(20L);
        disposal.setDetails(List.of(
                disposalDetail(301L, 60, 10, 50),
                disposalDetail(302L, 39, 10, 29)));

        assertThrows(IllegalStateException.class, () -> repository.commitDisposal(disposal));
        assertEquals(60, repository.findLotStock(1L, 301L).orElseThrow().currentQuantity);
        assertEquals(40, repository.findLotStock(1L, 302L).orElseThrow().currentQuantity);
        assertTrue(repository.findByBranchId(1L).isEmpty());
    }

    private DisposalDetail disposalDetail(Long lotId, int before, int quantity, int after) {
        DisposalDetail detail = new DisposalDetail();
        detail.setLotId(lotId);
        detail.setBeforeQuantity(before);
        detail.setQuantity(quantity);
        detail.setAfterQuantity(after);
        detail.setDisposalReason("DAMAGED");
        return detail;
    }

    @Test
    void getters_invalidIds_throwIllegalArgumentExceptionAndDoNotTouchRepository() {
        assertThrows(IllegalArgumentException.class, () -> serviceWithMock.getDisposalById(null));
        assertThrows(IllegalArgumentException.class, () -> serviceWithMock.getDisposalById(0L));
        assertThrows(IllegalArgumentException.class, () -> serviceWithMock.getDisposalsByBranch(-1L));
        verifyNoInteractions(mockedRepository);
    }
}