package models.stockByLot;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Model đại diện cho thông tin tồn kho của một lô thuốc cụ thể (Stock By Lot).
 */
public class StockLot {

    private Long lotId;
    private Long branchId;
    private Long drugId;
    private String branchName;

    // Mã lô thuốc (ví dụ: LOT-2026-01)
    private String lotNumber;

    // Mã thuốc thuộc lô này (ví dụ: MED-01)
    private String medicineId;

    // Tên thuốc để tiện hiển thị/tìm kiếm
    private String medicineName;

    // Đơn vị tính (ví dụ: Hop, Vi, Chai)
    private String unit;

    // Số lượng tồn hiện tại của riêng lô này
    private BigDecimal quantity;

    // Ngưỡng cảnh báo sắp hết hàng theo mức cấu hình của lô/thuốc
    private BigDecimal minStockThreshold;

    // Ngày hết hạn của lô thuốc
    private LocalDate expiryDate;
    private LocalDate manufactureDate;
    private BigDecimal unitCostBase;
    private boolean blocked;

    // Thời điểm cập nhật lô gần nhất (UTC)
    private Instant updatedAt;

    public StockLot() {
    }

    public StockLot(
            String lotNumber,
            String medicineId,
            String medicineName,
            String unit,
            int quantity,
            int minStockThreshold,
            LocalDate expiryDate,
            Instant updatedAt
    ) {
        this(lotNumber, medicineId, medicineName, unit, BigDecimal.valueOf(quantity),
                BigDecimal.valueOf(minStockThreshold), expiryDate, updatedAt);
    }

    public StockLot(
            String lotNumber,
            String medicineId,
            String medicineName,
            String unit,
            BigDecimal quantity,
            BigDecimal minStockThreshold,
            LocalDate expiryDate,
            Instant updatedAt
    ) {
        this.lotNumber = lotNumber;
        this.medicineId = medicineId;
        this.medicineName = medicineName;
        this.unit = unit;
        this.quantity = quantity;
        this.minStockThreshold = minStockThreshold;
        this.expiryDate = expiryDate;
        this.updatedAt = updatedAt;
    }

    public StockLot(
            Long lotId,
            Long branchId,
            String lotNumber,
            String medicineId,
            String medicineName,
            String unit,
            int quantity,
            int minStockThreshold,
            LocalDate expiryDate,
            Instant updatedAt
    ) {
        this(lotNumber, medicineId, medicineName, unit, quantity, minStockThreshold, expiryDate, updatedAt);
        this.lotId = lotId;
        this.branchId = branchId;
    }

    public StockLot(
            Long lotId,
            Long branchId,
            String lotNumber,
            String medicineId,
            String medicineName,
            String unit,
            BigDecimal quantity,
            BigDecimal minStockThreshold,
            LocalDate expiryDate,
            Instant updatedAt
    ) {
        this(lotNumber, medicineId, medicineName, unit, quantity, minStockThreshold, expiryDate, updatedAt);
        this.lotId = lotId;
        this.branchId = branchId;
    }

    public Long getLotId() {
        return lotId;
    }

    public void setLotId(Long lotId) {
        this.lotId = lotId;
    }

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public Long getDrugId() {
        return drugId;
    }

    public void setDrugId(Long drugId) {
        this.drugId = drugId;
    }

    public String getBranchName() {
        return branchName;
    }

    public void setBranchName(String branchName) {
        this.branchName = branchName;
    }

    public String getLotNumber() {
        return lotNumber;
    }

    public void setLotNumber(String lotNumber) {
        this.lotNumber = lotNumber;
    }

    public String getMedicineId() {
        return medicineId;
    }

    public void setMedicineId(String medicineId) {
        this.medicineId = medicineId;
    }

    public String getMedicineName() {
        return medicineName;
    }

    public void setMedicineName(String medicineName) {
        this.medicineName = medicineName;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getMinStockThreshold() {
        return minStockThreshold;
    }

    public void setMinStockThreshold(BigDecimal minStockThreshold) {
        this.minStockThreshold = minStockThreshold;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }

    public LocalDate getManufactureDate() {
        return manufactureDate;
    }

    public void setManufactureDate(LocalDate manufactureDate) {
        this.manufactureDate = manufactureDate;
    }

    public BigDecimal getUnitCostBase() {
        return unitCostBase;
    }

    public void setUnitCostBase(BigDecimal unitCostBase) {
        this.unitCostBase = unitCostBase;
    }

    public boolean isBlocked() {
        return blocked;
    }

    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * Kiểm tra lô có tồn kho thấp hơn hoặc bằng ngưỡng tối thiểu hay không.
     */
    public boolean isLowStock() {
        return quantity.compareTo(minStockThreshold) <= 0;
    }

    /**
     * Kiểm tra lô đã hết hạn tính theo ngày hiện tại hay chưa.
     */
    public boolean isExpired(LocalDate referenceDate) {
        return expiryDate != null && !expiryDate.isAfter(referenceDate);
    }
}