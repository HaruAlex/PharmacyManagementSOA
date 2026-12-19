package models.reports;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Branch Aggregation - Branch information for reporting.
 * 
 * Used by Report Service for branch KPI reporting.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class BranchAggregation {
    
    @JsonProperty("branchId")
    public final Long branchId;
    
    @JsonProperty("branchName")
    public final String branchName;
    
    /**
     * Constructor for branch aggregation.
     */
    public BranchAggregation(
            Long branchId,
            String branchName) {
        this.branchId = branchId;
        this.branchName = branchName;
    }
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public BranchAggregation() {
        this(null, null);
    }
}
