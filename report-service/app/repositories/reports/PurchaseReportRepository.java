package repositories.reports;

import models.reports.purchase.PurchaseReportItem;
import models.reports.purchase.PurchaseReportQuery;

import java.util.List;

/**
 * BE-100: Repository interface for Purchase Reports
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public interface PurchaseReportRepository {
    
    /**
     * Find purchase orders matching the query criteria
     * 
     * @param query Filter criteria (branchId, supplierId, status, date range)
     * @return List of purchase report items
     */
    List<PurchaseReportItem> findPurchaseOrders(PurchaseReportQuery query);
}
