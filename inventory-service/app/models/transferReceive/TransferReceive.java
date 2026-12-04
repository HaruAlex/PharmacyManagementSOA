package models.transferReceive;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Đối tượng kết quả bàn giao BE-32: Transfer Receive (FR-KH-05 / UC-KH-03).
 * Đại diện cho lần xác nhận nhận hàng của một phiếu chuyển kho tại chi nhánh đích.
 */
public class TransferReceive {
    // Trạng thái nhận hàng khi số lượng thực nhận khớp toàn bộ số lượng xuất
    public static final String STATUS_RECEIVED = "DA_NHAN";
    // Trạng thái nhận hàng khi có ít nhất một dòng nhận ít hơn số lượng xuất
    public static final String STATUS_RECEIVED_PARTIAL = "NHAN_THIEU";

    private Long id;                         // ID bản ghi xác nhận nhận hàng
    private Long transferId;                 // ID phiếu chuyển kho gốc
    private String transferCode;             // Mã phiếu chuyển kho (VD: CK-20261129-001)
    private Long fromBranchId;               // Chi nhánh xuất hàng
    private Long toBranchId;                 // Chi nhánh nhận hàng
    private String status;                   // Trạng thái sau khi nhận: DA_NHAN hoặc NHAN_THIEU
    private String discrepancyReason;        // Lý do chênh lệch (bắt buộc khi nhận thiếu)
    private String note;                     // Ghi chú bổ sung khi nhận hàng
    private Long receivedBy;                 // ID người dùng thực hiện xác nhận nhận hàng
    private LocalDateTime receivedAt;        // Thời điểm xác nhận nhận hàng
    private List<TransferReceiveItem> items; // Danh sách chi tiết đối chiếu từng lô thuốc

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getTransferId() { return transferId; }
    public void setTransferId(Long transferId) { this.transferId = transferId; }

    public String getTransferCode() { return transferCode; }
    public void setTransferCode(String transferCode) { this.transferCode = transferCode; }

    public Long getFromBranchId() { return fromBranchId; }
    public void setFromBranchId(Long fromBranchId) { this.fromBranchId = fromBranchId; }

    public Long getToBranchId() { return toBranchId; }
    public void setToBranchId(Long toBranchId) { this.toBranchId = toBranchId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDiscrepancyReason() { return discrepancyReason; }
    public void setDiscrepancyReason(String discrepancyReason) { this.discrepancyReason = discrepancyReason; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public Long getReceivedBy() { return receivedBy; }
    public void setReceivedBy(Long receivedBy) { this.receivedBy = receivedBy; }

    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime receivedAt) { this.receivedAt = receivedAt; }

    public List<TransferReceiveItem> getItems() { return items; }
    public void setItems(List<TransferReceiveItem> items) { this.items = items; }
}