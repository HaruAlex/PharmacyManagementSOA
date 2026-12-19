package models.reports;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/**
 * Stock by Branch Aggregation - Aggregated stock data for a branch.
 * 
 * Used by Report Service for branch KPI reporting.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class StockByBranchAggregation {
    
    @JsonProperty("branchId")
    public final Long branchId;
    
    @JsonProperty("currentStockBase")
    public final BigDecimal currentStockBase;
    
    /**
     * Constructor for stock by branch aggregation.
     * 
     * @param branchId The branch ID
     * @param currentStockBase Total current stock in base unit (non-blocked, non-expired)
     */
    public StockByBranchAggregation(
            Long branchId,
            BigDecimal currentStockBase) {
        this.branchId = branchId;
        this.currentStockBase = currentStockBase;
    }
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public StockByBranchAggregation() {
        this(null, BigDecimal.ZERO);
    }
}
