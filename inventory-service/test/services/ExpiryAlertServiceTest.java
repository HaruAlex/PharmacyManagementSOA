package services;

import models.alerts.LowStockActionRequest;
import models.expiry.ExpiryAlert;
import models.expiry.ExpiryWindowRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.expiry.InMemoryExpiryAlertRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit test cho ExpiryAlertService (BE-36 — Cảnh báo thuốc cận date) bằng JUnit 5.
 * Sử dụng InMemoryExpiryAlertRepository để chạy độc lập khi chưa nối DB thật.
 */
public class ExpiryAlertServiceTest {

    // Repository in-memory chứa dữ liệu lô thuốc mẫu và danh sách cảnh báo hạn dùng
    private InMemoryExpiryAlertRepository repository;
    // Service nghiệp vụ cảnh báo thuốc cận date cần kiểm thử
    private ExpiryAlertService service;

    /**
     * Khởi tạo lại dữ liệu mẫu trước mỗi test case để đảm bảo tính độc lập.
     */
    @BeforeEach
    void setUp() {
        repository = new InMemoryExpiryAlertRepository();
        service = new ExpiryAlertService(repository);
    }

    /**
     * Kiểm tra quét lô thuốc cận date tại chi nhánh 1:
     * - Lô 301 (-5 ngày) -> DA_HET_HAN
     * - Lô 302 (+12 ngày) -> KHAN_CAP
     * - Lô 303 (+50 ngày) -> SAP_HET_HAN
     * - Lô 304 (+240 ngày) -> ngoài ngưỡng cảnh báo 90 ngày nên không tạo cảnh báo
     */
    @Test
    void scanExpiryAlerts_shouldDetectExpiredCriticalAndWarningLots() {
        List<ExpiryAlert> alerts = service.scanExpiryAlerts(1L);

        assertEquals(3, alerts.size());
        assertTrue(alerts.stream().anyMatch(a ->
                a.getLotId().equals(301L) && ExpiryAlert.SEVERITY_EXPIRED.equals(a.getSeverity())));
        assertTrue(alerts.stream().anyMatch(a ->
                a.getLotId().equals(302L) && ExpiryAlert.SEVERITY_CRITICAL.equals(a.getSeverity())));
        assertTrue(alerts.stream().anyMatch(a ->
                a.getLotId().equals(303L) && ExpiryAlert.SEVERITY_WARNING.equals(a.getSeverity())));
    }

    /**
     * Kiểm tra thu hẹp ngưỡng số ngày cảnh báo sớm (warningDays = 20)
     * làm tự động đóng cảnh báo của lô 303 (+50 ngày).
     */
    @Test
    void updateWarningWindow_shouldCloseAlertOutsideNewWindow() {
        // Quét lần đầu để tạo cảnh báo đang mở cho lô 303
        service.scanExpiryAlerts(1L);
        ExpiryAlert lot303Alert = repository.findOpenByBranchAndLot(1L, 303L).orElseThrow();
        assertEquals(ExpiryAlert.STATUS_OPEN, lot303Alert.getStatus());

        // Cập nhật warningDays = 20 cho lô 303
        ExpiryWindowRequest req = new ExpiryWindowRequest();
        req.setBranchId(1L);
        req.setLotId(303L);
        req.setWarningDays(20);
        req.setUpdatedBy(8L);

        List<ExpiryAlert> openAfterUpdate = service.updateWarningWindow(req);

        assertTrue(openAfterUpdate.stream().noneMatch(a -> a.getLotId().equals(303L)));
        assertEquals(
                ExpiryAlert.STATUS_RESOLVED,
                repository.findById(lot303Alert.getId()).orElseThrow().getStatus()
        );
    }

    /**
     * Kiểm tra xử lý (resolve), bỏ qua (ignore) và chặn thao tác trùng lặp trên cảnh báo đã đóng.
     */
    @Test
    void resolveAndIgnoreExpiryAlerts_shouldUpdateStatusAndRejectDuplicateAction() {
        List<ExpiryAlert> alerts = service.scanExpiryAlerts(1L);
        ExpiryAlert first = alerts.get(0);
        ExpiryAlert second = alerts.get(1);

        // Xử lý cảnh báo đầu tiên
        LowStockActionRequest resolveReq = new LowStockActionRequest();
        resolveReq.setActorId(55L);
        resolveReq.setNote("Đã lập biên bản xuất hủy lô hết hạn");
        ExpiryAlert resolved = service.resolveAlert(first.getId(), 1L, resolveReq);

        assertEquals(ExpiryAlert.STATUS_RESOLVED, resolved.getStatus());
        assertEquals(55L, resolved.getResolvedBy());
        assertNotNull(resolved.getResolvedAt());

        // Không cho phép xử lý lại cảnh báo đã đóng
        assertThrows(
                IllegalStateException.class,
                () -> service.resolveAlert(first.getId(), 1L, new LowStockActionRequest())
        );

        // Bỏ qua cảnh báo thứ hai
        LowStockActionRequest ignoreReq = new LowStockActionRequest();
        ignoreReq.setActorId(56L);
        ignoreReq.setNote("Chờ điều chuyển nội bộ");
        ExpiryAlert ignored = service.ignoreAlert(second.getId(), 1L, ignoreReq);

        assertEquals(ExpiryAlert.STATUS_IGNORED, ignored.getStatus());
    }

    /**
     * Kiểm tra validate khi truyền warningDays không hợp lệ (<= 0).
     */
    @Test
    void updateWarningWindow_shouldThrowWhenWarningDaysInvalid() {
        ExpiryWindowRequest invalidReq = new ExpiryWindowRequest();
        invalidReq.setBranchId(1L);
        invalidReq.setLotId(301L);
        invalidReq.setWarningDays(0);

        assertThrows(IllegalArgumentException.class, () -> service.updateWarningWindow(invalidReq));
    }
}