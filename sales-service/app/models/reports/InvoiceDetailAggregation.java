package models.reports;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/**
 * Invoice Detail Aggregation - Aggregated invoice detail data for profit calculation.
 * 
 * Used by Report Service for profit reporting.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class InvoiceDetailAggregation {
    
    @JsonProperty("branchId")
    public final Long branchId;
    
    @JsonProperty("itemId")
    public final Long itemId;
    
    @JsonProperty("itemName")
    public final String itemName;
    
    @JsonProperty("groupName")
    public final String groupName;
    
    @JsonProperty("revenue")
    public final BigDecimal revenue;
    
    @JsonProperty("cost")
    public final BigDecimal cost;
    
    @JsonProperty("profit")
    public final BigDecimal profit;
    
    @JsonProperty("hasIncompleteLines")
    public final Boolean hasIncompleteLines;
    
    /**
     * Constructor for invoice detail aggregation.
     */
    public InvoiceDetailAggregation(
            Long branchId,
            Long itemId,
            String itemName,
            String groupName,
            BigDecimal revenue,
            BigDecimal cost,
            BigDecimal profit,
            Boolean hasIncompleteLines) {
        this.branchId = branchId;
        this.itemId = itemId;
        this.itemName = itemName;
        this.groupName = groupName;
        this.revenue = revenue;
        this.cost = cost;
        this.profit = profit;
        this.hasIncompleteLines = hasIncompleteLines;
    }
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public InvoiceDetailAggregation() {
        this(null, null, null, null, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, false);
    }
}
