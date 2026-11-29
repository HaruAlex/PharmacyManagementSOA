package models;

/**
 * DTO nhận dữ liệu từng dòng lô thuốc thực nhận từ request JSON.
 */
public class TransferReceiveItemRequest {
    private Long transferItemId;  // ID dòng chi tiết trong phiếu chuyển kho gốc
    private Long lotId;           // ID lô thuốc được chuyển
    private int quantityReceived; // Số lượng thực nhận tại chi nhánh đích

    public TransferReceiveItemRequest() {}

    public TransferReceiveItemRequest(Long transferItemId, Long lotId, int quantityReceived) {
        this.transferItemId = transferItemId;
        this.lotId = lotId;
        this.quantityReceived = quantityReceived;
    }

    public Long getTransferItemId() { return transferItemId; }
    public void setTransferItemId(Long transferItemId) { this.transferItemId = transferItemId; }

    public Long getLotId() { return lotId; }
    public void setLotId(Long lotId) { this.lotId = lotId; }

    public int getQuantityReceived() { return quantityReceived; }
    public void setQuantityReceived(int quantityReceived) { this.quantityReceived = quantityReceived; }
}