package models.reports.inventory;

/**
 * Kết quả báo cáo từng thuốc/lô: Tồn đầu kỳ, Nhập, Xuất, Tồn cuối kỳ.
 */
public class InventoryReportItem {
    private final Integer branchId;
    private final String branchName;
    private final Long drugId;
    private final String drugCode;
    private final String drugName;
    private final String unit;
    private final String lotNumber;
    private final long openingStock;
    private final long inboundStock;
    private final long outboundStock;
    private final long closingStock;

    public InventoryReportItem(
            Integer branchId,
            String branchName,
            Long drugId,
            String drugCode,
            String drugName,
            String unit,
            String lotNumber,
            long openingStock,
            long inboundStock,
            long outboundStock,
            long closingStock
    ) {
        this.branchId = branchId;
        this.branchName = branchName;
        this.drugId = drugId;
        this.drugCode = drugCode;
        this.drugName = drugName;
        this.unit = unit;
        this.lotNumber = lotNumber;
        this.openingStock = openingStock;
        this.inboundStock = inboundStock;
        this.outboundStock = outboundStock;
        this.closingStock = closingStock;
    }

    public Integer getBranchId() { return branchId; }
    public String getBranchName() { return branchName; }
    public Long getDrugId() { return drugId; }
    public String getDrugCode() { return drugCode; }
    public String getDrugName() { return drugName; }
    public String getUnit() { return unit; }
    public String getLotNumber() { return lotNumber; }
    public long getOpeningStock() { return openingStock; }
    public long getInboundStock() { return inboundStock; }
    public long getOutboundStock() { return outboundStock; }
    public long getClosingStock() { return closingStock; }
}