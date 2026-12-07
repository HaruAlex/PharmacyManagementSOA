package repositories.reports;

import java.util.List;
import models.reports.expiry.DrugBatchStock;

/**
 * Giao dien lay danh sach lo thuoc ton kho de danh gia het han / can date.
 */
public interface ExpiryReportRepository {
    List<DrugBatchStock> findAllBatches();
}