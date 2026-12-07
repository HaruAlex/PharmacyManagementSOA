package models;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Giá mặc định toàn chuỗi và giá ghi đè tùy chọn theo chi nhánh cho một đơn vị thuốc. */
public class DrugPrice {
    private Long drugId;
    private String drugCode;
    private String drugName;
    private Long unitId;
    private String unitCode;
    private String unitName;
    private BigDecimal conversionToBase;
    private boolean baseUnit;
    private boolean saleUnit;
    private boolean defaultUnit;
    private BigDecimal defaultPrice;
    private LocalDate defaultEffectiveFrom;
    private BigDecimal branchPrice;
    private LocalDate branchEffectiveFrom;
    private BigDecimal effectivePrice;
    private String priceSource;

    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }
    public String getDrugCode() { return drugCode; }
    public void setDrugCode(String drugCode) { this.drugCode = drugCode; }
    public String getDrugName() { return drugName; }
    public void setDrugName(String drugName) { this.drugName = drugName; }
    public Long getUnitId() { return unitId; }
    public void setUnitId(Long unitId) { this.unitId = unitId; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }
    public BigDecimal getConversionToBase() { return conversionToBase; }
    public void setConversionToBase(BigDecimal conversionToBase) { this.conversionToBase = conversionToBase; }
    public boolean isBaseUnit() { return baseUnit; }
    public void setBaseUnit(boolean baseUnit) { this.baseUnit = baseUnit; }
    public boolean isSaleUnit() { return saleUnit; }
    public void setSaleUnit(boolean saleUnit) { this.saleUnit = saleUnit; }
    public boolean isDefaultUnit() { return defaultUnit; }
    public void setDefaultUnit(boolean defaultUnit) { this.defaultUnit = defaultUnit; }
    public BigDecimal getDefaultPrice() { return defaultPrice; }
    public void setDefaultPrice(BigDecimal defaultPrice) { this.defaultPrice = defaultPrice; }
    public LocalDate getDefaultEffectiveFrom() { return defaultEffectiveFrom; }
    public void setDefaultEffectiveFrom(LocalDate defaultEffectiveFrom) { this.defaultEffectiveFrom = defaultEffectiveFrom; }
    public BigDecimal getBranchPrice() { return branchPrice; }
    public void setBranchPrice(BigDecimal branchPrice) { this.branchPrice = branchPrice; }
    public LocalDate getBranchEffectiveFrom() { return branchEffectiveFrom; }
    public void setBranchEffectiveFrom(LocalDate branchEffectiveFrom) { this.branchEffectiveFrom = branchEffectiveFrom; }
    public BigDecimal getEffectivePrice() { return effectivePrice; }
    public void setEffectivePrice(BigDecimal effectivePrice) { this.effectivePrice = effectivePrice; }
    public String getPriceSource() { return priceSource; }
    public void setPriceSource(String priceSource) { this.priceSource = priceSource; }
}
