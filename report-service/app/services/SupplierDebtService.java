package services;

import models.reports.debt.*;
import repositories.reports.SupplierDebtRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * BE-101: Service for Supplier Debt Report generation
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class SupplierDebtService {
    
    private final SupplierDebtRepository repository;
    
    @Inject
    public SupplierDebtService(SupplierDebtRepository repository) {
        this.repository = repository;
    }
    
    /**
     * Generate supplier debt report with aggregated summary
     * 
     * @param query Filter criteria
     * @return Supplier debt report response with summary and items
     */
    public SupplierDebtResponse generateReport(SupplierDebtQuery query) {
        // Fetch supplier debt from repository
        List<SupplierDebtItem> items = repository.findSupplierDebt(query);
        
        // Calculate summary
        SupplierDebtSummary summary = calculateSummary(items);
        
        // Build response
        return new SupplierDebtResponse(
                Instant.now(), // asOfDate
                Instant.now(), // generatedAt
                summary,
                items
        );
    }
    
    /**
     * Calculate summary totals from supplier debt items
     */
    private SupplierDebtSummary calculateSummary(List<SupplierDebtItem> items) {
        int totalSuppliers = items.size();
        BigDecimal totalPurchased = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalDebt = BigDecimal.ZERO;
        
        for (SupplierDebtItem item : items) {
            totalPurchased = totalPurchased.add(item.getTotalPurchased());
            totalPaid = totalPaid.add(item.getTotalPaid());
            totalDebt = totalDebt.add(item.getCurrentDebt());
        }
        
        return new SupplierDebtSummary(
                totalSuppliers,
                totalPurchased,
                totalPaid,
                totalDebt
        );
    }
}
