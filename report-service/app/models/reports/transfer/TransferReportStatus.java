package models.reports.transfer;

/**
 * Trang thai phieu chuyen kho trong bao cao BE-103:
 * - IN_TRANSIT: Hang dang chuyen (da xuat kho nguon, chua hoan tat nhan tai kho dich)
 * - DISCREPANCY: Co chenh lech so luong giua so xuat va so thuc nhan
 * - COMPLETED: Da nhan du va khop so luong
 */
public enum TransferReportStatus {
    IN_TRANSIT,
    DISCREPANCY,
    COMPLETED
}