package repositories.reports;

import models.reports.debt.SupplierDebtItem;
import models.reports.debt.SupplierDebtQuery;

import java.util.List;

/**
 * BE-101: Repository interface for Supplier Debt Reports
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public interface SupplierDebtRepository {
    
    /**
     * Find supplier debt aggregated from purchase orders
     * 
     * @param query Filter criteria (supplierId, keyword, minDebt, onlyWithDebt)
     * @return List of supplier debt items
     */
    List<SupplierDebtItem> findSupplierDebt(SupplierDebtQuery query);
}
