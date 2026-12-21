package models.reports.transfer;

/**
 * Transfer status enum for stock transfer reports
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public enum TransferStatus {
    /**
     * Yêu cầu chuyển kho đã được tạo, chờ duyệt
     */
    REQUESTED,
    
    /**
     * Yêu cầu đã được duyệt, chuẩn bị xuất kho
     */
    APPROVED,
    
    /**
     * Yêu cầu bị từ chối
     */
    REJECTED,
    
    /**
     * Hàng đã được xuất khỏi kho nguồn, đang vận chuyển
     */
    SHIPPED,
    
    /**
     * Hàng đã được nhận tại kho đích
     */
    RECEIVED,
    
    /**
     * Phiếu chuyển kho đã bị hủy
     */
    CANCELLED
}
