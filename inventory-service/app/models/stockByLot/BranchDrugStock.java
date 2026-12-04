package models.stockByLot;

import java.math.BigDecimal;

/** Số liệu tồn tổng hợp hiển thị khi tra cứu khả năng cung ứng tại chi nhánh khác. */
public class BranchDrugStock {
    private Long branchId;
    private String branchName;
    private Long drugId;
    private String drugCode;
    private String drugName;
    private String baseUnitCode;
    private String baseUnitName;
    private BigDecimal onHandQuantity;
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
    public String getBaseUnitCode() { return baseUnitCode; }
    public void setBaseUnitCode(String baseUnitCode) { this.baseUnitCode = baseUnitCode; }
    public String getBaseUnitName() { return baseUnitName; }
    public void setBaseUnitName(String baseUnitName) { this.baseUnitName = baseUnitName; }
    public BigDecimal getOnHandQuantity() { return onHandQuantity; }
    public void setOnHandQuantity(BigDecimal onHandQuantity) { this.onHandQuantity = onHandQuantity; }
    public BigDecimal getMinimumStock() { return minimumStock; }
    public void setMinimumStock(BigDecimal minimumStock) { this.minimumStock = minimumStock; }

    /** Cho biết chi nhánh còn số lượng tồn dương hay không. */
    public boolean isInStock() {
        return onHandQuantity != null && onHandQuantity.signum() > 0;
    }

    /** So sánh với ngưỡng tồn đã cấu hình; bằng ngưỡng cũng được xem là sắp hết hàng. */
    public boolean isLowStock() {
        return minimumStock != null && minimumStock.signum() > 0
                && onHandQuantity != null && onHandQuantity.compareTo(minimumStock) <= 0;
    }
}
