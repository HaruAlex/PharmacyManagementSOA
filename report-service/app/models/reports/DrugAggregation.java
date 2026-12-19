package models.reports;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Drug Aggregation - Drug information for reporting.
 * 
 * Used by Report Service for drug sales and prescription reporting.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class DrugAggregation {
    
    @JsonProperty("drugId")
    public final Long drugId;
    
    @JsonProperty("drugCode")
    public final String drugCode;
    
    @JsonProperty("drugName")
    public final String drugName;
    
    @JsonProperty("drugGroupId")
    public final Long drugGroupId;
    
    @JsonProperty("groupName")
    public final String groupName;
    
    @JsonProperty("controlledDrug")
    public final Boolean controlledDrug;
    
    @JsonProperty("prescriptionRequired")
    public final Boolean prescriptionRequired;
    
    /**
     * Constructor for drug aggregation.
     */
    public DrugAggregation(
            Long drugId,
            String drugCode,
            String drugName,
            Long drugGroupId,
            String groupName,
            Boolean controlledDrug,
            Boolean prescriptionRequired) {
        this.drugId = drugId;
        this.drugCode = drugCode;
        this.drugName = drugName;
        this.drugGroupId = drugGroupId;
        this.groupName = groupName;
        this.controlledDrug = controlledDrug;
        this.prescriptionRequired = prescriptionRequired;
    }
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public DrugAggregation() {
        this(null, null, null, null, null, false, false);
    }
}
