package models.stockTransfers;

/**
 * Dòng chi tiết mặt hàng/lô thuốc trong một Yêu cầu bổ sung hàng (Stock Transfer Request - BE-70).
 */
public class StockTransferRequestItem {
    private Long id;
    private Long requestId;           // ID phiếu yêu cầu bổ sung hàng cha
    private Integer drugId;             // Mã thuốc (bắt buộc, > 0)
    private Integer lotId;              // Mã lô thuốc cụ thể nếu có (tùy chọn)
    private String lotNumber;           // Số lô hiển thị khi tra cứu
    private Integer requestedQuantity;  // Số lượng yêu cầu bổ sung theo đơn vị cơ sở (> 0)
    private Integer approvedQuantity;  // Số lượng được duyệt, null khi yêu cầu chưa được xử lý

    public StockTransferRequestItem() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }

    public Integer getDrugId() { return drugId; }
    public void setDrugId(Integer drugId) { this.drugId = drugId; }

    public Integer getLotId() { return lotId; }
    public void setLotId(Integer lotId) { this.lotId = lotId; }

    public String getLotNumber() { return lotNumber; }
    public void setLotNumber(String lotNumber) { this.lotNumber = lotNumber; }

    public Integer getRequestedQuantity() { return requestedQuantity; }
    public void setRequestedQuantity(Integer requestedQuantity) { this.requestedQuantity = requestedQuantity; }

    public Integer getApprovedQuantity() { return approvedQuantity; }
    public void setApprovedQuantity(Integer approvedQuantity) { this.approvedQuantity = approvedQuantity; }
}