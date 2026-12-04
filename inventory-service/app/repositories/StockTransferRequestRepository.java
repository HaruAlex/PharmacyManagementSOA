package repositories;

import models.common.PagedResponse;
import models.stockTransfers.ApproveStockTransferRequestResult;
import models.stockTransfers.StockTransferRequestDto;
import models.stockTransfers.StockTransferRequestEntity;
import models.stockTransfers.StockTransferRequestItem;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Repository thao tác SQL Server cho bảng Yêu cầu bổ sung hàng
 * (YeuCauChuyenKho / ChiTietYeuCauChuyenKho) và luồng duyệt sinh phiếu chuyển kho (BE-71).
 * Lưu ý: Tạo yêu cầu bổ sung chưa làm thay đổi TonKhoLo hay BienDongKho.
 */
@Singleton
public class StockTransferRequestRepository {

    private final Database db;

    @Inject
    public StockTransferRequestRepository(Database db) {
        this.db = db;
    }

    /**
     * [BE-70] Lưu phiếu yêu cầu bổ sung hàng và danh sách dòng thuốc trong một transaction.
     */
    public Long insertRequest(StockTransferRequestEntity entity) throws SQLException {
        String headerSql = "INSERT INTO YeuCauChuyenKho (" +
                "ma_yeu_cau, chi_nhanh_yeu_cau_id, chi_nhanh_nguon_id, trang_thai, ghi_chu, nguoi_tao, ngay_tao) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";

        String itemSql = "INSERT INTO ChiTietYeuCauChuyenKho (" +
                "yeu_cau_id, drug_id, lot_id, so_luong_yeu_cau) VALUES (?, ?, ?, ?)";

        try (Connection conn = db.getConnection()) {
            boolean prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                Long requestId;
                try (PreparedStatement ps = conn.prepareStatement(headerSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, entity.getRequestCode());
                    ps.setInt(2, entity.getRequestingBranchId());
                    if (entity.getSourceBranchId() != null) {
                        ps.setInt(3, entity.getSourceBranchId());
                    } else {
                        ps.setNull(3, Types.INTEGER);
                    }
                    ps.setString(4, entity.getStatus());
                    ps.setString(5, entity.getNote());
                    ps.setInt(6, entity.getCreatedBy());
                    ps.setTimestamp(7, Timestamp.valueOf(
                            entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now()
                    ));
                    ps.executeUpdate();

                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (!rs.next()) {
                            throw new SQLException("Không thể lấy ID yêu cầu bổ sung hàng vừa tạo");
                        }
                        requestId = rs.getLong(1);
                        entity.setId(requestId);
                    }
                }

                try (PreparedStatement itemPs = conn.prepareStatement(itemSql)) {
                    for (StockTransferRequestItem item : entity.getItems()) {
                        item.setRequestId(requestId);
                        itemPs.setLong(1, requestId);
                        itemPs.setInt(2, item.getDrugId());
                        if (item.getLotId() != null) {
                            itemPs.setInt(3, item.getLotId());
                        } else {
                            itemPs.setNull(3, Types.INTEGER);
                        }
                        itemPs.setInt(4, item.getRequestedQuantity());
                        itemPs.addBatch();
                    }
                    itemPs.executeBatch();
                }

                conn.commit();
                conn.setAutoCommit(prevAutoCommit);
                return requestId;
            } catch (Exception ex) {
                try {
                    conn.rollback();
                    conn.setAutoCommit(prevAutoCommit);
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof SQLException) {
                    throw (SQLException) ex;
                }
                throw new RuntimeException("Lỗi khi lưu yêu cầu bổ sung hàng", ex);
            }
        }
    }

    /**
     * [BE-70] Truy vấn danh sách yêu cầu bổ sung hàng liên quan tới chi nhánh, có phân trang chuẩn PagedResponse.
     */
    public PagedResponse findRequests(
            int branchId,
            Integer sourceBranchId,
            String status,
            int page,
            int size,
            String sortOrder
    ) throws SQLException {
        // Lấy các yêu cầu do chi nhánh hiện hành gửi đi hoặc dự kiến cấp hàng từ chi nhánh hiện hành
        StringBuilder whereClause = new StringBuilder(
                " WHERE (r.chi_nhanh_yeu_cau_id = ? OR r.chi_nhanh_nguon_id = ?) "
        );
        List<Object> params = new ArrayList<>();
        params.add(branchId);
        params.add(branchId);

        if (sourceBranchId != null) {
            whereClause.append(" AND r.chi_nhanh_nguon_id = ? ");
            params.add(sourceBranchId);
        }
        if (status != null && !status.isBlank()) {
            whereClause.append(" AND r.trang_thai = ? ");
            params.add(status.trim().toUpperCase());
        }

        String direction = "ASC".equalsIgnoreCase(sortOrder) ? "ASC" : "DESC";
        int offset = (page - 1) * size;

        String countSql = "SELECT COUNT(*) FROM YeuCauChuyenKho r " + whereClause;
        String dataSql = "SELECT r.id, r.ma_yeu_cau, r.chi_nhanh_yeu_cau_id, r.chi_nhanh_nguon_id, " +
                "r.trang_thai, r.ghi_chu, r.nguoi_tao, r.ngay_tao " +
                "FROM YeuCauChuyenKho r " + whereClause +
                " ORDER BY r.ngay_tao " + direction + ", r.id " + direction +
                " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = db.getConnection()) {
            long total = 0;
            try (PreparedStatement countPs = conn.prepareStatement(countSql)) {
                setParameters(countPs, params);
                try (ResultSet rs = countPs.executeQuery()) {
                    if (rs.next()) {
                        total = rs.getLong(1);
                    }
                }
            }

            List<StockTransferRequestDto> dtos = new ArrayList<>();
            List<Long> requestIds = new ArrayList<>();

            try (PreparedStatement dataPs = conn.prepareStatement(dataSql)) {
                setParameters(dataPs, params);
                int idx = params.size() + 1;
                dataPs.setInt(idx++, offset);
                dataPs.setInt(idx, size);

                try (ResultSet rs = dataPs.executeQuery()) {
                    while (rs.next()) {
                        StockTransferRequestDto dto = mapRowToDto(rs);
                        dtos.add(dto);
                        requestIds.add(dto.id);
                    }
                }
            }

            if (!requestIds.isEmpty()) {
                Map<Long, List<StockTransferRequestItem>> itemsMap = findItemsByRequestIds(conn, requestIds);
                for (StockTransferRequestDto dto : dtos) {
                    dto.items = itemsMap.getOrDefault(dto.id, Collections.emptyList());
                }
            }

            return new PagedResponse(new ArrayList<>(dtos), page, size, total);
        }
    }

    /**
     * [BE-70] Lấy chi tiết một yêu cầu bổ sung hàng theo ID.
     */
    public Optional<StockTransferRequestDto> findById(long id) throws SQLException {
        String sql = "SELECT id, ma_yeu_cau, chi_nhanh_yeu_cau_id, chi_nhanh_nguon_id, " +
                "trang_thai, ghi_chu, nguoi_tao, ngay_tao " +
                "FROM YeuCauChuyenKho WHERE id = ?";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                StockTransferRequestDto dto = mapRowToDto(rs);
                Map<Long, List<StockTransferRequestItem>> itemsMap = findItemsByRequestIds(conn, List.of(id));
                dto.items = itemsMap.getOrDefault(id, Collections.emptyList());
                return Optional.of(dto);
            }
        }
    }

    /**
     * [BE-70] Cập nhật trạng thái yêu cầu bổ sung hàng (ví dụ: REJECTED / CANCELLED).
     */
    public Optional<StockTransferRequestDto> updateStatus(
            int branchId,
            long id,
            String newStatus,
            String reasonOrNote
    ) throws SQLException {
        String selectSql = "SELECT id, chi_nhanh_yeu_cau_id, chi_nhanh_nguon_id, trang_thai, ghi_chu " +
                "FROM YeuCauChuyenKho WHERE id = ?";
        String updateSql = "UPDATE YeuCauChuyenKho SET trang_thai = ?, ghi_chu = ? WHERE id = ?";

        try (Connection conn = db.getConnection()) {
            boolean prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                String currentStatus;
                int reqBranchId;
                Integer srcBranchId;
                String oldNote;

                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setLong(1, id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            conn.setAutoCommit(prevAutoCommit);
                            return Optional.empty();
                        }
                        reqBranchId = rs.getInt("chi_nhanh_yeu_cau_id");
                        int rawSrc = rs.getInt("chi_nhanh_nguon_id");
                        srcBranchId = rs.wasNull() ? null : rawSrc;
                        currentStatus = rs.getString("trang_thai");
                        oldNote = rs.getString("ghi_chu");
                    }
                }

                // Chỉ chi nhánh yêu cầu hoặc chi nhánh nguồn dự kiến mới được cập nhật trạng thái yêu cầu
                boolean branchInvolved = (reqBranchId == branchId) || (srcBranchId != null && srcBranchId == branchId);
                if (!branchInvolved) {
                    throw new IllegalArgumentException(
                            "Yêu cầu bổ sung #" + id + " không thuộc phạm vi chi nhánh X-Branch-Id = " + branchId
                    );
                }

                if (!"REQUESTED".equalsIgnoreCase(currentStatus)) {
                    throw new IllegalStateException(
                            "Chỉ có thể cập nhật yêu cầu ở trạng thái REQUESTED (hiện tại: " + currentStatus + ")"
                    );
                }

                String mergedNote = (reasonOrNote != null && !reasonOrNote.isBlank())
                        ? (oldNote != null && !oldNote.isBlank() ? oldNote + " | " + reasonOrNote.trim() : reasonOrNote.trim())
                        : oldNote;

                try (PreparedStatement upPs = conn.prepareStatement(updateSql)) {
                    upPs.setString(1, newStatus);
                    upPs.setString(2, mergedNote);
                    upPs.setLong(3, id);
                    upPs.executeUpdate();
                }

                conn.commit();
                conn.setAutoCommit(prevAutoCommit);
                return findById(id);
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
                throw new RuntimeException("Lỗi khi cập nhật trạng thái yêu cầu bổ sung hàng", ex);
            }
        }
    }

    /**
     * [BE-71] Duyệt yêu cầu bổ sung hàng và sinh phiếu chuyển kho trong cùng một transaction SQL Server.
     */
    public ApproveStockTransferRequestResult approveAndCreateTransfer(
            int actorBranchId,
            int userId,
            long requestId,
            Integer sourceBranchId,
            String transferCode,
            String approvalNote
    ) throws SQLException {
        String selectSql = "SELECT id, ma_yeu_cau, chi_nhanh_yeu_cau_id, chi_nhanh_nguon_id, " +
                "trang_thai, ghi_chu, nguoi_tao, ngay_tao " +
                "FROM YeuCauChuyenKho WHERE id = ?";

        String updateRequestSql = "UPDATE YeuCauChuyenKho " +
                "SET chi_nhanh_nguon_id = ?, trang_thai = ?, ghi_chu = ? WHERE id = ?";

        // TODO: Khi nối bảng Phiếu Chuyển Kho thật trong DB, đối chiếu đúng tên bảng & cột:
        // INSERT INTO PhieuChuyenKho (ma_phieu, chi_nhanh_xuat_id, chi_nhanh_nhap_id, trang_thai, ghi_chu, nguoi_tao, ngay_tao)
        // VALUES (?, ?, ?, ?, ?, ?, ?)

        try (Connection conn = db.getConnection()) {
            boolean prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                StockTransferRequestDto currentDto;
                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setLong(1, requestId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Không tìm thấy yêu cầu bổ sung hàng #" + requestId);
                        }
                        currentDto = mapRowToDto(rs);
                    }
                }

                // Kiểm tra trạng thái hiện tại: chỉ cho phép duyệt khi đang là REQUESTED
                if (!"REQUESTED".equalsIgnoreCase(currentDto.status)) {
                    throw new IllegalStateException(
                            "Chỉ có thể duyệt yêu cầu ở trạng thái REQUESTED (hiện tại: " + currentDto.status + ")"
                    );
                }

                // Xác định chi nhánh nguồn và kiểm tra tính hợp lệ
                int effectiveSourceBranchId = (sourceBranchId != null && sourceBranchId > 0)
                        ? sourceBranchId
                        : (currentDto.sourceBranchId != null ? currentDto.sourceBranchId : actorBranchId);

                if (effectiveSourceBranchId <= 0) {
                    throw new IllegalArgumentException("Chi nhánh nguồn xuất hàng không hợp lệ");
                }
                if (effectiveSourceBranchId == currentDto.requestingBranchId) {
                    throw new IllegalArgumentException("Chi nhánh nguồn và chi nhánh yêu cầu bổ sung phải khác nhau");
                }

                // Lấy danh sách dòng thuốc của yêu cầu để chuẩn bị sinh chi tiết phiếu chuyển kho
                List<StockTransferRequestItem> items = findItemsByRequestIds(conn, List.of(requestId))
                        .getOrDefault(requestId, Collections.emptyList());
                if (items.isEmpty()) {
                    throw new IllegalArgumentException("Yêu cầu bổ sung hàng #" + requestId + " không có dòng thuốc nào");
                }

                // Gộp ghi chú cũ với ghi chú duyệt mới nếu có
                String mergedNote = (approvalNote != null && !approvalNote.isBlank())
                        ? (currentDto.note != null && !currentDto.note.isBlank()
                        ? currentDto.note + " | " + approvalNote.trim()
                        : approvalNote.trim())
                        : currentDto.note;

                // 1. Cập nhật trạng thái yêu cầu bổ sung hàng sang APPROVED
                try (PreparedStatement upPs = conn.prepareStatement(updateRequestSql)) {
                    upPs.setInt(1, effectiveSourceBranchId);
                    upPs.setString(2, "APPROVED");
                    upPs.setString(3, mergedNote);
                    upPs.setLong(4, requestId);
                    upPs.executeUpdate();
                }

                // 2. Sinh bản ghi phiếu chuyển kho mới (chờ nối INSERT bảng phiếu chuyển kho khi có schema đầy đủ)
                Long generatedTransferId = null;

                // Lấy lại bản ghi yêu cầu sau khi cập nhật trạng thái trong cùng transaction
                StockTransferRequestDto updatedDto;
                try (PreparedStatement afterPs = conn.prepareStatement(selectSql)) {
                    afterPs.setLong(1, requestId);
                    try (ResultSet rs = afterPs.executeQuery()) {
                        rs.next();
                        updatedDto = mapRowToDto(rs);
                        updatedDto.items = items;
                    }
                }

                conn.commit();
                conn.setAutoCommit(prevAutoCommit);

                ApproveStockTransferRequestResult result = new ApproveStockTransferRequestResult();
                result.request = updatedDto;
                result.generatedTransferCode = transferCode;
                result.generatedTransferId = generatedTransferId;
                return result;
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
                throw new RuntimeException("Lỗi khi duyệt yêu cầu bổ sung hàng và sinh phiếu chuyển kho", ex);
            }
        }
    }

    private Map<Long, List<StockTransferRequestItem>> findItemsByRequestIds(Connection conn, List<Long> requestIds) throws SQLException {
        String placeholders = String.join(",", Collections.nCopies(requestIds.size(), "?"));
        String sql = "SELECT c.id, c.yeu_cau_id, c.drug_id, c.lot_id, l.so_lo, c.so_luong_yeu_cau " +
                "FROM ChiTietYeuCauChuyenKho c " +
                "LEFT JOIN LoThuoc l ON c.lot_id = l.id " +
                "WHERE c.yeu_cau_id IN (" + placeholders + ")";

        Map<Long, List<StockTransferRequestItem>> result = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < requestIds.size(); i++) {
                ps.setLong(i + 1, requestIds.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StockTransferRequestItem item = new StockTransferRequestItem();
                    item.setId(rs.getLong("id"));
                    item.setRequestId(rs.getLong("yeu_cau_id"));
                    item.setDrugId(rs.getInt("drug_id"));
                    int rawLot = rs.getInt("lot_id");
                    item.setLotId(rs.wasNull() ? null : rawLot);
                    item.setLotNumber(rs.getString("so_lo"));
                    item.setRequestedQuantity(rs.getInt("so_luong_yeu_cau"));

                    result.computeIfAbsent(item.getRequestId(), k -> new ArrayList<>()).add(item);
                }
            }
        }
        return result;
    }

    private void setParameters(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object p = params.get(i);
            if (p instanceof Integer) {
                ps.setInt(i + 1, (Integer) p);
            } else if (p instanceof String) {
                ps.setString(i + 1, (String) p);
            }
        }
    }

    private StockTransferRequestDto mapRowToDto(ResultSet rs) throws SQLException {
        StockTransferRequestDto dto = new StockTransferRequestDto();
        dto.id = rs.getLong("id");
        dto.requestCode = rs.getString("ma_yeu_cau");
        dto.requestingBranchId = rs.getInt("chi_nhanh_yeu_cau_id");
        int rawSrc = rs.getInt("chi_nhanh_nguon_id");
        dto.sourceBranchId = rs.wasNull() ? null : rawSrc;
        dto.status = rs.getString("trang_thai");
        dto.note = rs.getString("ghi_chu");
        dto.createdBy = rs.getInt("nguoi_tao");
        Timestamp created = rs.getTimestamp("ngay_tao");
        dto.createdAt = (created != null) ? created.toLocalDateTime() : null;
        return dto;
    }
}