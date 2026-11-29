package models;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Model kết quả bàn giao BE-32: Transfer Receive (FR-KH-05 / UC-KH-03).
 * Lưu giữ thông tin xác nhận nhận hàng chuyển kho, trạng thái (DA_NHAN / NHAN_THIEU) và chênh lệch.
 */
public class TransferReceive {
    public static final String STATUS_RECEIVED = "DA_NHAN";           // Đã nhận đủ hàng
    public static final String STATUS_RECEIVED_PARTIAL = "NHAN_THIEU"; // Nhận thiếu so với số xuất

    private Long id;                         // ID bản ghi nhận hàng
    private Long transferId;                 // ID phiếu chuyển kho gốc
    private String transferCode;             // Mã phiếu chuyển kho (VD: CK-20261129-001)
    private Long fromBranchId;               // Chi nhánh xuất hàng
    private Long toBranchId;                 // Chi nhánh nhận hàng
    private String status;                   // Trạng thái sau khi nhận: DA_NHAN hoặc NHAN_THIEU
    private String discrepancyReason;        // Lý do chênh lệch (nếu có)
    private String note;                     // Ghi chú nhận hàng
    private Long receivedBy;                 // ID nhân viên xác nhận nhận hàng
    private LocalDateTime receivedAt;        // Thời điểm xác nhận nhận hàng
    private List<TransferReceiveItem> items; // Danh sách chi tiết đối chiếu từng lô

    public TransferReceive() {}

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