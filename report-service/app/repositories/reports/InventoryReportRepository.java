package repositories.reports;

import java.util.List;
import models.reports.StockLedgerEntry;

/**
 * Hợp đồng truy xuất dữ liệu biến động tồn kho phục vụ báo cáo.
 */
public interface InventoryReportRepository {
    List<StockLedgerEntry> findAllMovements();
}