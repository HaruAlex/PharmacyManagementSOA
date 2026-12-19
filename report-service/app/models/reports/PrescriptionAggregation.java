package models.reports;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Prescription Aggregation - Aggregated prescription data with related invoices.
 * 
 * Used by Report Service for prescription journal reporting.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class PrescriptionAggregation {
    
    @JsonProperty("prescriptionId")
    public final Long prescriptionId;
    
    @JsonProperty("prescriptionCode")
    public final String prescriptionCode;
    
    @JsonProperty("customerId")
    public final Long customerId;
    
    @JsonProperty("prescriberName")
    public final String prescriberName;
    
    @JsonProperty("facilityName")
    public final String facilityName;
    
    @JsonProperty("prescriptionDate")
    public final String prescriptionDate;
    
    @JsonProperty("createdBy")
    public final Long createdBy;
    
    @JsonProperty("createdAt")
    public final String createdAt;
    
    @JsonProperty("invoiceCount")
    public final Integer invoiceCount;
    
    @JsonProperty("totalAmount")
    public final BigDecimal totalAmount;
    
    /**
     * List of drug IDs in this prescription (for controlled/prescription drug lookup).
     */
    @JsonProperty("drugIds")
    public final java.util.List<Long> drugIds;
    
    /**
     * Constructor for prescription aggregation.
     */
    public PrescriptionAggregation(
            Long prescriptionId,
            String prescriptionCode,
            Long customerId,
            String prescriberName,
            String facilityName,
            String prescriptionDate,
            Long createdBy,
            String createdAt,
            Integer invoiceCount,
            BigDecimal totalAmount,
            java.util.List<Long> drugIds) {
        this.prescriptionId = prescriptionId;
        this.prescriptionCode = prescriptionCode;
        this.customerId = customerId;
        this.prescriberName = prescriberName;
        this.facilityName = facilityName;
        this.prescriptionDate = prescriptionDate;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.invoiceCount = invoiceCount;
        this.totalAmount = totalAmount;
        this.drugIds = drugIds;
    }
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public PrescriptionAggregation() {
        this(null, null, null, null, null, null, null, null, 0, BigDecimal.ZERO, new java.util.ArrayList<>());
    }
}
