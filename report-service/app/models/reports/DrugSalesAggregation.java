package models.reports;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/**
 * Drug Sales Aggregation - Aggregated sales data for a drug in a period.
 * 
 * Used by Report Service to get drug sales statistics without querying sales schema directly.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class DrugSalesAggregation {
    
    @JsonProperty("drugId")
    public final Long drugId;
    
    @JsonProperty("quantitySold")
    public final BigDecimal quantitySold;
    
    @JsonProperty("revenue")
    public final BigDecimal revenue;
    
    /**
     * Constructor for drug sales aggregation.
     * 
     * @param drugId The drug ID
     * @param quantitySold Total quantity sold in base unit (sum of QuantityBase)
     * @param revenue Total revenue (sum of LineTotal for COMPLETED invoices)
     */
    public DrugSalesAggregation(
            Long drugId,
            BigDecimal quantitySold,
            BigDecimal revenue) {
        this.drugId = drugId;
        this.quantitySold = quantitySold;
        this.revenue = revenue;
    }
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public DrugSalesAggregation() {
        this(null, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
