package repositories;

import models.common.PagedResponse;
import models.stockTransfers.StockTransfer;
import models.stockTransfers.StockTransferDto;
import models.stockTransfers.StockTransferItem;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Tầng Repository xử lý giao dịch SQL Server cho inventory.StockTransfers / StockTransferDetails
 * và cập nhật tồn kho theo lô tại chi nhánh nguồn & chi nhánh đích.
 */
@Singleton
public class StockTransferRepository {

    private final Database db;

    @Inject
    public StockTransferRepository(Database db) {
        this.db = db;
    }

    /**
     * Trả về Database để tầng Service mở transaction dùng chung với StockLedgerService.recordMovement.
     */
    public Database getDatabase() {
        return db;
    }

    /**
     * Lấy tồn kho hiện tại của một lô thuốc tại chi nhánh cụ thể.
     */
    public int getLotStock(Connection conn, int branchId, int drugId, int lotId) throws SQLException {
        String sql = "SELECT s.QuantityBase FROM inventory.StockByLot s " +
                "JOIN inventory.DrugLots l ON l.LotId = s.LotId " +
                "WHERE l.BranchId = ? AND l.DrugId = ? AND l.LotId = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, branchId);
            ps.setInt(2, drugId);
            ps.setInt(3, lotId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("QuantityBase").intValueExact();
                }
            }
        }
        return 0;
    }

    /**
     * Cập nhật hoặc chèn bản ghi tồn kho cho lô thuốc tại chi nhánh (dùng cho cả chi nhánh xuất và nhận).
     */
    public int upsertLotStock(Connection conn, int branchId, int drugId, int lotId, int deltaQuantity) throws SQLException {
        // Thử cập nhật trước nếu dòng tồn kho của lô tại chi nhánh đã tồn tại
        String updateSql = "UPDATE s SET QuantityBase = s.QuantityBase + ?, UpdatedAt = SYSDATETIME() " +
                "FROM inventory.StockByLot s " +
                "JOIN inventory.DrugLots l ON l.LotId = s.LotId " +
                "WHERE l.BranchId = ? AND l.DrugId = ? AND l.LotId = ? " +
                "AND s.QuantityBase + ? >= 0";
        try (PreparedStatement updatePs = conn.prepareStatement(updateSql)) {
            updatePs.setInt(1, deltaQuantity);
            updatePs.setInt(2, branchId);
            updatePs.setInt(3, drugId);
            updatePs.setInt(4, lotId);
            updatePs.setInt(5, deltaQuantity);
            int updatedRows = updatePs.executeUpdate();
            if (updatedRows > 0) {
                return getLotStock(conn, branchId, drugId, lotId);
            }
        }

        // Chỉ tạo hàng tồn khi lô đã được tạo riêng cho chi nhánh nhận.
        if (deltaQuantity > 0) {
            String insertSql = "INSERT INTO inventory.StockByLot (LotId, QuantityBase) " +
                    "SELECT LotId, ? FROM inventory.DrugLots " +
                    "WHERE BranchId = ? AND DrugId = ? AND LotId = ?";
            try (PreparedStatement insertPs = conn.prepareStatement(insertSql)) {
                insertPs.setInt(1, deltaQuantity);
                insertPs.setInt(2, branchId);
                insertPs.setInt(3, drugId);
                insertPs.setLong(4, lotId);
                if (insertPs.executeUpdate() == 1) {
                    return getLotStock(conn, branchId, drugId, lotId);
                }
            }
        }

        throw new IllegalStateException("Không đủ tồn kho cho lô lotId=" + lotId + " tại chi nhánh branchId=" + branchId);
    }

    /**
     * Lưu phiếu chuyển kho và toàn bộ danh sách dòng thuốc thuộc phiếu trong cùng transaction.
     */
    public Long insertTransfer(Connection conn, StockTransfer transfer) throws SQLException {
        String headerSql = "INSERT INTO inventory.StockTransfers (" +
                "TransferCode, FromBranchId, ToBranchId, CreatedBy, ApprovedBy, Status, Note, SentAt) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        Long transferId;
        try (PreparedStatement ps = conn.prepareStatement(headerSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, transfer.getTransferCode());
            ps.setInt(2, transfer.getSourceBranchId());
            ps.setInt(3, transfer.getTargetBranchId());
            ps.setInt(4, transfer.getCreatedBy());
            if ("IN_TRANSIT".equalsIgnoreCase(transfer.getStatus())) {
                ps.setInt(5, transfer.getCreatedBy());
            } else {
                ps.setNull(5, Types.INTEGER);
            }
            ps.setString(6, transfer.getStatus());
            ps.setString(7, transfer.getNote());
            if ("IN_TRANSIT".equalsIgnoreCase(transfer.getStatus())) {
                ps.setTimestamp(8, Timestamp.valueOf(
                        transfer.getCreatedAt() != null ? transfer.getCreatedAt() : LocalDateTime.now()
                ));
            } else {
                ps.setNull(8, Types.TIMESTAMP);
            }
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new SQLException("Không thể lấy ID phiếu chuyển kho vừa tạo");
                }
                transferId = rs.getLong(1);
                transfer.setId(transferId);
            }
        }

        // Lưu từng dòng chi tiết chuyển kho
        String itemSql = "INSERT INTO inventory.StockTransferDetails " +
                "(TransferId, FromLotId, QuantitySent) VALUES (?, ?, ?)";
        try (PreparedStatement itemPs = conn.prepareStatement(itemSql)) {
            for (StockTransferItem item : transfer.getItems()) {
                item.setTransferId(transferId);
                itemPs.setLong(1, transferId);
                itemPs.setLong(2, item.getLotId());
                itemPs.setBigDecimal(3, java.math.BigDecimal.valueOf(item.getQuantity()));
                itemPs.addBatch();
            }
            itemPs.executeBatch();
        }

        return transferId;
    }

    /**
     * Truy vấn danh sách phiếu chuyển kho liên quan tới chi nhánh (xuất hoặc nhận), có phân trang chuẩn PagedResponse.
     */
    public PagedResponse findTransfers(
            Integer branchId,
            Integer targetBranchId,
            String status,
            int page,
            int size,
            String sortOrder
    ) throws SQLException {
        StringBuilder whereClause = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (branchId != null) {
            whereClause.append(" AND (p.FromBranchId = ? OR p.ToBranchId = ?) ");
            params.add(branchId);
            params.add(branchId);
        }

        if (targetBranchId != null) {
            whereClause.append(" AND p.ToBranchId = ? ");
            params.add(targetBranchId);
        }
        if (status != null && !status.isBlank()) {
            whereClause.append(" AND p.Status = ? ");
            params.add(status.trim().toUpperCase());
        }

        String direction = "ASC".equalsIgnoreCase(sortOrder) ? "ASC" : "DESC";
        int offset = (page - 1) * size;

        String countSql = "SELECT COUNT(*) FROM inventory.StockTransfers p " + whereClause;
        String dataSql = "SELECT p.TransferId, p.TransferCode, p.FromBranchId, p.ToBranchId, " +
                "p.Status, p.Note, p.CreatedBy, COALESCE(p.SentAt, p.ReceivedAt) AS CreatedAt " +
                "FROM inventory.StockTransfers p " + whereClause +
                " ORDER BY COALESCE(p.SentAt, p.ReceivedAt) " + direction + ", p.TransferId " + direction +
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

            List<StockTransferDto> transfers = new ArrayList<>();
            List<Long> transferIds = new ArrayList<>();

            try (PreparedStatement dataPs = conn.prepareStatement(dataSql)) {
                setParameters(dataPs, params);
                int idx = params.size() + 1;
                dataPs.setInt(idx++, offset);
                dataPs.setInt(idx, size);

                try (ResultSet rs = dataPs.executeQuery()) {
                    while (rs.next()) {
                        StockTransferDto dto = mapRowToDto(rs);
                        transfers.add(dto);
                        transferIds.add(dto.id);
                    }
                }
            }

            // Nạp chi tiết lô thuốc cho các phiếu trên trang hiện tại
            if (!transferIds.isEmpty()) {
                Map<Long, List<StockTransferItem>> itemsByTransfer = findItemsByTransferIds(conn, transferIds);
                for (StockTransferDto dto : transfers) {
                    dto.items = itemsByTransfer.getOrDefault(dto.id, Collections.emptyList());
                }
            }

            List<Object> items = new ArrayList<>(transfers);
            return new PagedResponse(items, page, size, total);
        }
    }

    /**
     * Lấy chi tiết một phiếu chuyển kho theo ID (kèm danh sách dòng thuốc/lô).
     */
    public Optional<StockTransferDto> findById(long transferId, Integer branchScope) throws SQLException {
        String sql = "SELECT TransferId, TransferCode, FromBranchId, ToBranchId, " +
                "Status, Note, CreatedBy, COALESCE(SentAt, ReceivedAt) AS CreatedAt " +
                "FROM inventory.StockTransfers WHERE TransferId = ?" +
                (branchScope == null ? "" : " AND (FromBranchId = ? OR ToBranchId = ?)");

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, transferId);
            if (branchScope != null) {
                ps.setInt(2, branchScope);
                ps.setInt(3, branchScope);
            }
            StockTransferDto dto;
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                dto = mapRowToDto(rs);
            }
            Map<Long, List<StockTransferItem>> itemsMap = findItemsByTransferIds(conn, List.of(transferId));
            dto.items = itemsMap.getOrDefault(transferId, Collections.emptyList());
            return Optional.of(dto);
        }
    }

    /**
     * Nạp danh sách dòng chi tiết chuyển kho theo danh sách ID phiếu.
     */
    private Map<Long, List<StockTransferItem>> findItemsByTransferIds(Connection conn, List<Long> transferIds) throws SQLException {
        String placeholders = String.join(",", Collections.nCopies(transferIds.size(), "?"));
        String sql = "SELECT c.TransferDetailId, c.TransferId, l.DrugId, c.FromLotId, " +
                "l.LotNumber, c.QuantitySent " +
                "FROM inventory.StockTransferDetails c " +
                "JOIN inventory.DrugLots l ON c.FromLotId = l.LotId " +
                "WHERE c.TransferId IN (" + placeholders + ")";

        Map<Long, List<StockTransferItem>> result = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < transferIds.size(); i++) {
                ps.setLong(i + 1, transferIds.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StockTransferItem item = new StockTransferItem();
                    item.setId(rs.getLong("TransferDetailId"));
                    item.setTransferId(rs.getLong("TransferId"));
                    item.setDrugId(rs.getInt("DrugId"));
                    item.setLotId(Math.toIntExact(rs.getLong("FromLotId")));
                    item.setLotNumber(rs.getString("LotNumber"));
                    item.setQuantity(rs.getBigDecimal("QuantitySent").intValueExact());

                    result.computeIfAbsent(item.getTransferId(), k -> new ArrayList<>()).add(item);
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

    private StockTransferDto mapRowToDto(ResultSet rs) throws SQLException {
        StockTransferDto dto = new StockTransferDto();
        dto.id = rs.getLong("TransferId");
        dto.transferCode = rs.getString("TransferCode");
        dto.sourceBranchId = rs.getInt("FromBranchId");
        dto.targetBranchId = rs.getInt("ToBranchId");
        dto.status = rs.getString("Status");
        dto.note = rs.getString("Note");
        dto.createdBy = rs.getInt("CreatedBy");
        Timestamp created = rs.getTimestamp("CreatedAt");
        dto.createdAt = (created != null) ? created.toLocalDateTime() : null;
        return dto;
    }
}