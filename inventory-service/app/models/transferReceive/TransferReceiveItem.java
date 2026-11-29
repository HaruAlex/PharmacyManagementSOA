package models.transferReceive;

/**
 * Chi tiết từng dòng lô thuốc trong kết quả TransferReceive,
 * thể hiện số xuất, số nhận, mức chênh lệch và tồn kho mới tại chi nhánh nhận.
 */
public class TransferReceiveItem {
    private Long transferItemId;   // ID dòng chi tiết trong phiếu chuyển kho gốc
    private Long drugId;           // ID thuốc
    private Long lotId;            // ID lô thuốc
    private int quantityShipped;   // Số lượng đã xuất từ chi nhánh nguồn
    private int quantityReceived;  // Số lượng thực nhận tại chi nhánh đích
    private int discrepancy;       // Chênh lệch thiếu = quantityShipped - quantityReceived
    private int newBranchLotStock; // Tồn kho của lô tại chi nhánh nhận sau khi xử lý nhận hàng

    public Long getTransferItemId() { return transferItemId; }
    public void setTransferItemId(Long transferItemId) { this.transferItemId = transferItemId; }

    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }

    public Long getLotId() { return lotId; }
    public void setLotId(Long lotId) { this.lotId = lotId; }

    public int getQuantityShipped() { return quantityShipped; }
    public void setQuantityShipped(int quantityShipped) { this.quantityShipped = quantityShipped; }

    public int getQuantityReceived() { return quantityReceived; }
    public void setQuantityReceived(int quantityReceived) { this.quantityReceived = quantityReceived; }

    public int getDiscrepancy() { return discrepancy; }
    public void setDiscrepancy(int discrepancy) { this.discrepancy = discrepancy; }

    public int getNewBranchLotStock() { return newBranchLotStock; }
    public void setNewBranchLotStock(int newBranchLotStock) { this.newBranchLotStock = newBranchLotStock; }
}