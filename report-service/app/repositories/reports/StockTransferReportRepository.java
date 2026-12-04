package repositories.reports;

import java.util.List;
import models.reports.transfer.StockTransferRecord;

/**
 * Giao dien truy xuat danh sach phieu chuyen kho phuc vu bao cao BE-103.
 */
public interface StockTransferReportRepository {
    List<StockTransferRecord> findAllTransfers();
}