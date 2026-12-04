package services;

import models.alerts.LowStockActionRequest;
import models.alerts.LowStockAlert;
import models.alerts.LowStockThresholdRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.alerts.InMemoryLowStockAlertRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit test cho LowStockAlertService (BE-35 — Cảnh báo tồn tối thiểu) bằng JUnit 5.
 * Chạy độc lập với InMemoryLowStockAlertRepository khi chưa có DB thật.
 */
public class LowStockAlertServiceTest {

    // Repository in-memory chứa dữ liệu tồn kho seed và danh sách cảnh báo
    private InMemoryLowStockAlertRepository repository;
    // Service nghiệp vụ cảnh báo tồn tối thiểu cần kiểm thử
    private LowStockAlertService service;

    /**
     * Khởi tạo lại dữ liệu mẫu trước mỗi test case để test độc lập.
     */
    @BeforeEach
    void setUp() {
        repository = new InMemoryLowStockAlertRepository();
        service = new LowStockAlertService(repository);
    }

    /**
     * Kiểm tra quét tồn kho chi nhánh 1:
     * - Lô 201 (tồn 0, ngưỡng 20) -> HET_HANG, thiếu 20
     * - Lô 202 (tồn 12, ngưỡng 30) -> KHAN_CAP, thiếu 18
     * - Lô 203 (tồn 150, ngưỡng 40) -> không tạo cảnh báo
     */
    @Test
    void scanLowStock_shouldDetectOnlyBelowThresholdLotsWithSeverity() {
        List<LowStockAlert> alerts = service.scanLowStock(1L);

        assertEquals(2, alerts.size());
        assertTrue(alerts.stream().anyMatch(a ->
                a.getLotId().equals(201L)
                        && LowStockAlert.SEVERITY_OUT_OF_STOCK.equals(a.getSeverity())
                        && a.getShortageQuantity() == 20
                        && LowStockAlert.STATUS_OPEN.equals(a.getStatus())));
        assertTrue(alerts.stream().anyMatch(a ->
                a.getLotId().equals(202L)
                        && LowStockAlert.SEVERITY_CRITICAL.equals(a.getSeverity())
                        && a.getShortageQuantity() == 18
                        && LowStockAlert.STATUS_OPEN.equals(a.getStatus())));
    }

    /**
     * Kiểm tra cập nhật ngưỡng tối thiểu và tự động đóng cảnh báo khi tồn kho >= ngưỡng mới.
     */
    @Test
    void updateThreshold_shouldResolveAlertWhenStockMeetsNewThreshold() {
        // Quét ban đầu để tạo cảnh báo mở cho lô 202 (tồn hiện tại = 12)
        service.scanLowStock(1L);
        LowStockAlert lot202Alert = repository.findOpenByBranchAndLot(1L, 202L).orElseThrow();
        assertEquals(LowStockAlert.STATUS_OPEN, lot202Alert.getStatus());

        // Hạ ngưỡng tối thiểu của lô 202 xuống 10 (tồn 12 >= 10 -> cảnh báo tự chuyển DA_XU_LY)
        LowStockThresholdRequest req = new LowStockThresholdRequest();
        req.setBranchId(1L);
        req.setLotId(202L);
        req.setMinThreshold(10);
        req.setUpdatedBy(5L);

        List<LowStockAlert> remainingOpen = service.updateThreshold(req, 1L);

        assertTrue(remainingOpen.stream().noneMatch(a -> a.getLotId().equals(202L)));
        assertEquals(
                LowStockAlert.STATUS_RESOLVED,
                repository.findById(lot202Alert.getId()).orElseThrow().getStatus()
        );
    }

    /**
     * Kiểm tra xử lý cảnh báo (resolve) và không cho resolve lại cảnh báo đã đóng.
     */
    @Test
    void resolveAlert_shouldMarkResolvedAndRejectDuplicateResolve() {
        List<LowStockAlert> alerts = service.scanLowStock(1L);
        LowStockAlert target = alerts.get(0);

        LowStockActionRequest actionReq = new LowStockActionRequest();
        actionReq.setActorId(77L);
        actionReq.setNote("Đã lập phiếu nhập bổ sung");

        LowStockAlert resolved = service.resolveAlert(target.getId(), 1L, actionReq, 77L);

        assertEquals(LowStockAlert.STATUS_RESOLVED, resolved.getStatus());
        assertEquals(77L, resolved.getResolvedBy());
        assertEquals("Đã lập phiếu nhập bổ sung", resolved.getNote());
        assertNotNull(resolved.getResolvedAt());

        // Cảnh báo đã xử lý thì không thể xử lý lại
        assertThrows(
                IllegalStateException.class,
                () -> service.resolveAlert(target.getId(), 1L, new LowStockActionRequest(), 77L)
        );
    }

    /**
     * Kiểm tra bỏ qua cảnh báo (ignore) và chặn cập nhật ngưỡng âm.
     */
    @Test
    void ignoreAlert_andInvalidThreshold_shouldBehaveAsExpected() {
        List<LowStockAlert> alerts = service.scanLowStock(1L);
        LowStockAlert target = alerts.get(0);

        LowStockActionRequest ignoreReq = new LowStockActionRequest();
        ignoreReq.setActorId(12L);
        ignoreReq.setNote("Ngừng kinh doanh lô này");

        LowStockAlert ignored = service.ignoreAlert(target.getId(), 1L, ignoreReq, 12L);
        assertEquals(LowStockAlert.STATUS_IGNORED, ignored.getStatus());

        LowStockThresholdRequest invalidReq = new LowStockThresholdRequest();
        invalidReq.setBranchId(1L);
        invalidReq.setLotId(201L);
        invalidReq.setMinThreshold(-5);

        assertThrows(IllegalArgumentException.class, () -> service.updateThreshold(invalidReq, 1L));
    }
}