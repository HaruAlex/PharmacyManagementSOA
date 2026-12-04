package models.fefo;

/**
 * Dòng thuốc cần trừ tồn FEFO hoặc hoàn tồn gửi từ Sales Service (BE-37).
 */
public class FefoItemRequest {

    private Long drugId;
    // Số lượng thuốc cần trừ (khi deduct) hoặc hoàn lại (khi restore)
    private int quantity;

    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
}