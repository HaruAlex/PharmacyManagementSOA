package services;

import models.reports.purchase.*;
import repositories.reports.PurchaseReportRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * BE-100: Service for Purchase Report generation
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class PurchaseReportService {
    
    private final PurchaseReportRepository repository;
    
    @Inject
    public PurchaseReportService(PurchaseReportRepository repository) {
        this.repository = repository;
    }
    
    /**
     * Generate purchase report with aggregated summary
     * 
     * @param query Filter criteria
     * @return Purchase report response with summary and items
     */
    public PurchaseReportResponse generateReport(PurchaseReportQuery query) {
        // Fetch purchase orders from repository
        List<PurchaseReportItem> items = repository.findPurchaseOrders(query);
        
        // Calculate summary
        PurchaseReportSummary summary = calculateSummary(items);
        
        // Build response
        return new PurchaseReportResponse(
                query.getBranchId(),
                query.getFromDate(),
                query.getToDate(),
                Instant.now(),
                summary,
                items
        );
    }
    
    /**
     * Calculate summary totals from purchase items
     */
    private PurchaseReportSummary calculateSummary(List<PurchaseReportItem> items) {
        int totalOrders = items.size();
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalDebt = BigDecimal.ZERO;
        
        for (PurchaseReportItem item : items) {
            totalAmount = totalAmount.add(item.getTotalAmount());
            totalPaid = totalPaid.add(item.getPaidAmount());
            totalDebt = totalDebt.add(item.getDebtAmount());
        }
        
        return new PurchaseReportSummary(
                totalOrders,
                totalAmount,
                totalPaid,
                totalDebt
        );
    }
}
