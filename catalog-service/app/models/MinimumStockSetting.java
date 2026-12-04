package models;

import java.math.BigDecimal;

/** Ngưỡng tồn tối thiểu của một thuốc tại chi nhánh, tính theo đơn vị cơ sở. */
public class MinimumStockSetting {
    private Long branchId;
    private String branchName;
    private Long drugId;
    private String drugCode;
    private String drugName;
    private BigDecimal minimumStock;

    public Long getBranchId() { return branchId; }
    public void setBranchId(Long branchId) { this.branchId = branchId; }
    public String getBranchName() { return branchName; }
    public void setBranchName(String branchName) { this.branchName = branchName; }
    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }
    public String getDrugCode() { return drugCode; }
    public void setDrugCode(String drugCode) { this.drugCode = drugCode; }
    public String getDrugName() { return drugName; }
    public void setDrugName(String drugName) { this.drugName = drugName; }
    public BigDecimal getMinimumStock() { return minimumStock; }
    public void setMinimumStock(BigDecimal minimumStock) { this.minimumStock = minimumStock; }
}
