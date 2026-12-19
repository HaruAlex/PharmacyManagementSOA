package models.reports;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/**
 * Sales KPI Aggregation - Aggregated sales KPIs for a branch.
 * 
 * Used by Report Service for branch KPI reporting.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class SalesKpiAggregation {
    
    @JsonProperty("branchId")
    public final Long branchId;
    
    @JsonProperty("completedInvoiceCount")
    public final Long completedInvoiceCount;
    
    @JsonProperty("revenue")
    public final BigDecimal revenue;
    
    @JsonProperty("quantitySold")
    public final BigDecimal quantitySold;
    
    /**
     * Constructor for sales KPI aggregation.
     */
    public SalesKpiAggregation(
            Long branchId,
            Long completedInvoiceCount,
            BigDecimal revenue,
            BigDecimal quantitySold) {
        this.branchId = branchId;
        this.completedInvoiceCount = completedInvoiceCount;
        this.revenue = revenue;
        this.quantitySold = quantitySold;
    }
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public SalesKpiAggregation() {
        this(null, 0L, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
