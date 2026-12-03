package repositories;

import models.stockTransfers.ReceiveTransferRequest;
import models.stockTransfers.ReceiveTransferResponse;
import services.StockLedgerService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.*;
import java.util.*;

/**
 * Repository cập nhật kết quả nhận hàng chuyển kho (số thực nhận, thiếu/hỏng, lý do)
 * trên PhieuChuyenKho, ChiTietChuyenKho, TonKhoLo và ghi thẻ kho qua StockLedgerService.
 */
@Singleton
public class StockTransferReceiveRepository {

    private final StockTransferRepository transferRepository;

    @Inject
    public StockTransferReceiveRepository(StockTransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    /**
     * Thực thi ghi nhận nhận hàng và chênh lệch trong cùng một Connection/Transaction.
     */
    public ReceiveTransferResponse recordReceiptDiscrepancy(
            int branchId,
            long transferId,
            int userId,
            ReceiveTransferRequest request,
            StockLedgerService ledgerService
    ) throws SQLException {
        try (Connection conn = transferRepository.getDatabase().getConnection()) {
            boolean prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                // 1. Đọc thông tin phiếu chuyển kho và kiểm tra chi nhánh nhận + trạng thái
                TransferHeader header = lockAndLoadHeader(conn, transferId);
                if (header == null) {
                    throw new NoSuchElementException("Không tìm thấy phiếu chuyển kho với id = " + transferId);
                }
                if (header.targetBranchId != branchId) {
                    throw new IllegalArgumentException(
                            "Phiếu chuyển kho #" + transferId + " không thuộc chi nhánh nhận X-Branch-Id = " + branchId
                    );
                }
                if ("RECEIVED".equalsIgnoreCase(header.status) || "DISCREPANCY".equalsIgnoreCase(header.status)
                        || "CANCELLED".equalsIgnoreCase(header.status)) {
                    throw new IllegalStateException(
                            "Phiếu chuyển kho đang ở trạng thái " + header.status + ", không thể ghi nhận nhận hàng thêm"
                    );
                }

                // 2. Đọc các dòng chi tiết của phiếu chuyển kho để đối chiếu số lượng chuyển
                Map<String, TransferLine> expectedLines = loadTransferLines(conn, transferId);
                if (expectedLines.isEmpty()) {
                    throw new IllegalStateException("Phiếu chuyển kho #" + transferId + " không có dòng chi tiết");
                }

                ReceiveTransferResponse response = new ReceiveTransferResponse();
                response.transferId = header.id;
                response.transferCode = header.transferCode;
                response.sourceBranchId = header.sourceBranchId;
                response.targetBranchId = header.targetBranchId;
                response.note = request.note != null ? request.note : header.note;

                boolean anyDiscrepancy = false;

                String updateLineSql = "UPDATE ChiTietChuyenKho " +
                        "SET so_thuc_nhan = ?, so_luong_thieu = ?, so_luong_hong = ?, ly_do_chenh_lech = ? " +
                        "WHERE id = ? AND phieu_chuyen_id = ?";

                try (PreparedStatement linePs = conn.prepareStatement(updateLineSql)) {
                    for (ReceiveTransferRequest.ItemDiscrepancy item : request.items) {
                        String key = item.drugId + ":" + item.lotId;
                        TransferLine line = expectedLines.get(key);
                        if (line == null) {
                            throw new IllegalArgumentException(
                                    "Dòng thuốc/lô (drugId=" + item.drugId + ", lotId=" + item.lotId +
                                            ") không tồn tại trong phiếu chuyển kho #" + transferId
                            );
                        }

                        int received = item.receivedQuantity;
                        int missing = item.missingQuantity;
                        int damaged = item.damagedQuantity;
                        int totalAccounted = received + missing + damaged;

                        // Tổng số thực nhận + thiếu + hỏng phải khớp số lượng chuyển của dòng
                        if (totalAccounted != line.transferredQuantity) {
                            throw new IllegalArgumentException(
                                    "Tổng số thực nhận (" + received + ") + thiếu (" + missing + ") + hỏng (" + damaged +
                                            ") phải bằng số lượng chuyển (" + line.transferredQuantity + ") cho lotId=" + item.lotId
                            );
                        }

                        boolean itemDiscrepancy = missing > 0 || damaged > 0;
                        if (itemDiscrepancy) {
                            anyDiscrepancy = true;
                        }

                        // Cập nhật chi tiết phiếu chuyển kho
                        linePs.setInt(1, received);
                        linePs.setInt(2, missing);
                        linePs.setInt(3, damaged);
                        linePs.setString(4, item.reason != null ? item.reason.trim() : null);
                        linePs.setLong(5, line.id);
                        linePs.setLong(6, transferId);
                        linePs.addBatch();

                        // Cộng tồn kho tại chi nhánh nhận theo số thực nhận hợp lệ
                        int balanceAfter = transferRepository.getLotStock(conn, branchId, item.drugId, item.lotId);
                        if (received > 0) {
                            balanceAfter = transferRepository.upsertLotStock(
                                    conn, branchId, item.drugId, item.lotId, received
                            );

                            String ledgerNote = buildLedgerNote(header.transferCode, received, missing, damaged, item.reason);
                            ledgerService.recordMovement(
                                    conn,
                                    branchId,
                                    item.drugId,
                                    item.lotId,
                                    "CHUYEN_NHAN",
                                    received,
                                    balanceAfter,
                                    null,
                                    "TRANSFER",
                                    transferId,
                                    header.transferCode,
                                    ledgerNote,
                                    userId
                            );
                        }

                        // Nếu có hàng hỏng phát hiện khi nhận, ghi nhận biến động HUY để truy vết rõ ràng
                        if (damaged > 0) {
                            balanceAfter = transferRepository.upsertLotStock(
                                    conn, branchId, item.drugId, item.lotId, -damaged
                            );
                            ledgerService.recordMovement(
                                    conn,
                                    branchId,
                                    item.drugId,
                                    item.lotId,
                                    "HUY",
                                    -damaged,
                                    balanceAfter,
                                    null,
                                    "TRANSFER",
                                    transferId,
                                    header.transferCode,
                                    "Hàng hỏng khi nhận chuyển kho (" + header.transferCode + "): " + item.reason.trim(),
                                    userId
                            );
                        }

                        ReceiveTransferResponse.ReceivedItemSummary summary = new ReceiveTransferResponse.ReceivedItemSummary();
                        summary.transferItemId = line.id;
                        summary.drugId = item.drugId;
                        summary.lotId = item.lotId;
                        summary.lotNumber = line.lotNumber;
                        summary.transferredQuantity = line.transferredQuantity;
                        summary.receivedQuantity = received;
                        summary.missingQuantity = missing;
                        summary.damagedQuantity = damaged;
                        summary.reason = item.reason != null ? item.reason.trim() : null;
                        summary.targetBalanceAfter = balanceAfter;
                        response.items.add(summary);
                    }
                    linePs.executeBatch();
                }

                // 3. Cập nhật trạng thái và ghi chú phiếu chuyển kho
                String newStatus = anyDiscrepancy ? "DISCREPANCY" : "RECEIVED";
                String updateHeaderSql = "UPDATE PhieuChuyenKho SET trang_thai = ?, ghi_chu = ? WHERE id = ?";
                try (PreparedStatement headerPs = conn.prepareStatement(updateHeaderSql)) {
                    headerPs.setString(1, newStatus);
                    headerPs.setString(2, response.note);
                    headerPs.setLong(3, transferId);
                    headerPs.executeUpdate();
                }

                response.status = newStatus;
                response.hasDiscrepancy = anyDiscrepancy;

                conn.commit();
                conn.setAutoCommit(prevAutoCommit);
                return response;
            } catch (Exception ex) {
                try {
                    conn.rollback();
                    conn.setAutoCommit(prevAutoCommit);
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof RuntimeException) {
                    throw (RuntimeException) ex;
                }
                if (ex instanceof SQLException) {
                    throw (SQLException) ex;
                }
                throw new RuntimeException("Lỗi khi ghi nhận chênh lệch nhận hàng chuyển kho", ex);
            }
        }
    }

    private String buildLedgerNote(String code, int received, int missing, int damaged, String reason) {
        StringBuilder sb = new StringBuilder("Nhận chuyển kho ").append(code)
                .append(" (thực nhận=").append(received);
        if (missing > 0) sb.append(", thiếu=").append(missing);
        if (damaged > 0) sb.append(", hỏng=").append(damaged);
        sb.append(")");
        if (reason != null && !reason.isBlank()) {
            sb.append(" - Lý do: ").append(reason.trim());
        }
        return sb.toString();
    }

    private TransferHeader lockAndLoadHeader(Connection conn, long transferId) throws SQLException {
        String sql = "SELECT id, ma_phieu, chi_nhanh_xuat_id, chi_nhanh_nhan_id, trang_thai, ghi_chu " +
                "FROM PhieuChuyenKho WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, transferId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                TransferHeader h = new TransferHeader();
                h.id = rs.getLong("id");
                h.transferCode = rs.getString("ma_phieu");
                h.sourceBranchId = rs.getInt("chi_nhanh_xuat_id");
                h.targetBranchId = rs.getInt("chi_nhanh_nhan_id");
                h.status = rs.getString("trang_thai");
                h.note = rs.getString("ghi_chu");
                return h;
            }
        }
    }

    private Map<String, TransferLine> loadTransferLines(Connection conn, long transferId) throws SQLException {
        String sql = "SELECT c.id, c.drug_id, c.lot_id, l.so_lo, c.so_luong " +
                "FROM ChiTietChuyenKho c LEFT JOIN LoThuoc l ON c.lot_id = l.id " +
                "WHERE c.phieu_chuyen_id = ?";
        Map<String, TransferLine> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, transferId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TransferLine line = new TransferLine();
                    line.id = rs.getLong("id");
                    line.drugId = rs.getInt("drug_id");
                    line.lotId = rs.getInt("lot_id");
                    line.lotNumber = rs.getString("so_lo");
                    line.transferredQuantity = rs.getInt("so_luong");
                    map.put(line.drugId + ":" + line.lotId, line);
                }
            }
        }
        return map;
    }

    private static class TransferHeader {
        long id;
        String transferCode;
        int sourceBranchId;
        int targetBranchId;
        String status;
        String note;
    }

    private static class TransferLine {
        long id;
        int drugId;
        int lotId;
        String lotNumber;
        int transferredQuantity;
    }
}