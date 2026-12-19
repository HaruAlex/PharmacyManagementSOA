package models.reports;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/**
 * Revenue Aggregation - Aggregated revenue by period, branch, employee, payment method.
 * 
 * Used by Report Service for revenue reporting.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class RevenueAggregation {
    
    @JsonProperty("period")
    public final String period;
    
    @JsonProperty("branchId")
    public final Long branchId;
    
    @JsonProperty("userId")
    public final Long userId;
    
    @JsonProperty("employeeName")
    public final String employeeName;
    
    @JsonProperty("paymentMethod")
    public final String paymentMethod;
    
    @JsonProperty("invoiceCount")
    public final Long invoiceCount;
    
    @JsonProperty("revenue")
    public final BigDecimal revenue;
    
    /**
     * Constructor for revenue aggregation.
     */
    public RevenueAggregation(
            String period,
            Long branchId,
            Long userId,
            String employeeName,
            String paymentMethod,
            Long invoiceCount,
            BigDecimal revenue) {
        this.period = period;
        this.branchId = branchId;
        this.userId = userId;
        this.employeeName = employeeName;
        this.paymentMethod = paymentMethod;
        this.invoiceCount = invoiceCount;
        this.revenue = revenue;
    }
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public RevenueAggregation() {
        this(null, null, null, null, null, 0L, BigDecimal.ZERO);
    }
}
