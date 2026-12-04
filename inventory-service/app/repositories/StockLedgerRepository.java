package repositories;

import models.common.PagedResponse;
import models.stockLedger.StockLedger;
import models.stockLedger.StockLedgerDto;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Tầng Repository truy xuất inventory.StockLedger bằng JDBC + PreparedStatement.
 */
@Singleton
public class StockLedgerRepository {

    private final Database db;

    @Inject
    public StockLedgerRepository(Database db) {
        this.db = db;
    }

    /**
     * Ghi bản ghi biến động kho dùng chung Connection/Transaction của nghiệp vụ gọi.
     */
    public Long insert(Connection conn, StockLedger ledger) throws SQLException {
        String sql =         "INSERT INTO inventory.StockLedger (" +
        "BranchId, DrugId, LotId, TransactionType, ReferenceType, ReferenceId, " +
        "QuantityChange, UnitCostBase, CreatedBy, Note, CreatedAt) " +
        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, ledger.getBranchId());
            ps.setInt(2, ledger.getDrugId());
            ps.setLong(3, ledger.getLotId());
            ps.setString(4, ledger.getMovementType());
            ps.setString(5, ledger.getReferenceType());
            if (ledger.getReferenceId() == null) {
        throw new IllegalArgumentException("referenceId is required for inventory.StockLedger");
            }
            ps.setLong(6, ledger.getReferenceId());
            ps.setBigDecimal(7, ledger.getQuantityChange());

            if (ledger.getUnitCost() != null) {
        ps.setBigDecimal(8, ledger.getUnitCost());
            } else {
        ps.setNull(8, Types.DECIMAL);
            }

            if (ledger.getCreatedBy() != null) {
        ps.setInt(9, ledger.getCreatedBy());
            } else {
        ps.setNull(9, Types.INTEGER);
            }
            ps.setString(10, ledger.getNote());
            ps.setTimestamp(11, Timestamp.valueOf(
                    ledger.getCreatedAt() != null ? ledger.getCreatedAt() : LocalDateTime.now()
            ));

            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        return null;
    }

    /**
     * Truy vấn danh sách biến động thẻ kho theo chi nhánh và bộ lọc, trả về PagedResponse.
     */
    public PagedResponse findLedger(
            Integer branchId,
            Integer drugId,
            Long lotId,
            String movementType,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            int page,
            int size,
            String sortOrder
    ) throws SQLException {

        StringBuilder whereClause = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (branchId != null) {
            whereClause.append(" AND b.BranchId = ? ");
            params.add(branchId);
        }

        if (drugId != null) {
            whereClause.append(" AND b.DrugId = ? ");
            params.add(drugId);
        }
        if (lotId != null) {
            whereClause.append(" AND b.LotId = ? ");
            params.add(lotId);
        }
        if (movementType != null && !movementType.isBlank()) {
            whereClause.append(" AND b.TransactionType = ? ");
            params.add(movementType.trim().toUpperCase());
        }
        if (fromDate != null) {
            whereClause.append(" AND b.CreatedAt >= ? ");
            params.add(Timestamp.valueOf(fromDate));
        }
        if (toDate != null) {
            whereClause.append(" AND b.CreatedAt <= ? ");
            params.add(Timestamp.valueOf(toDate));
        }

        // Chỉ chấp nhận ASC hoặc DESC để an toàn mệnh đề ORDER BY
        String orderDirection = "ASC".equalsIgnoreCase(sortOrder) ? "ASC" : "DESC";
        int offset = (page - 1) * size;

        String countSql = "SELECT COUNT(*) FROM inventory.StockLedger b " + whereClause;

        String dataSql = "WITH LedgerWithBalance AS (" +
                "SELECT b.StockLedgerId, b.BranchId, b.DrugId, b.LotId, " +
                "b.TransactionType, b.QuantityChange, b.UnitCostBase, b.ReferenceType, " +
                "b.ReferenceId, b.Note, b.CreatedBy, b.CreatedAt, " +
                "l.LotNumber, l.ExpiryDate, " +
                "CASE b.ReferenceType " +
                "WHEN 'TRANSFER' THEN (SELECT t.TransferCode FROM inventory.StockTransfers t WHERE t.TransferId = b.ReferenceId) " +
                "WHEN 'STOCKTAKE' THEN (SELECT s.StocktakeCode FROM inventory.Stocktakes s WHERE s.StocktakeId = b.ReferenceId) " +
                "WHEN 'DISPOSAL' THEN (SELECT d.DisposalCode FROM inventory.Disposals d WHERE d.DisposalId = b.ReferenceId) " +
                "WHEN 'STOCK_ADJUSTMENT' THEN (SELECT a.AdjustmentCode FROM inventory.StockAdjustments a WHERE a.AdjustmentId = b.ReferenceId) " +
                "WHEN 'INVOICE' THEN (SELECT i.InvoiceCode FROM sales.Invoices i WHERE i.InvoiceId = b.ReferenceId) " +
                "ELSE NULL END AS ReferenceCode, " +
                "s.QuantityBase - SUM(b.QuantityChange) OVER (PARTITION BY b.LotId) + " +
                "SUM(b.QuantityChange) OVER (" +
                "PARTITION BY b.BranchId, b.DrugId, b.LotId " +
                "ORDER BY b.CreatedAt, b.StockLedgerId " +
                "ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS BalanceAfter " +
                "FROM inventory.StockLedger b " +
                "LEFT JOIN inventory.DrugLots l ON b.LotId = l.LotId " +
                "LEFT JOIN inventory.StockByLot s ON s.LotId = b.LotId" +
                ") SELECT b.StockLedgerId, b.BranchId, b.DrugId, b.LotId, " +
                "b.LotNumber, b.ExpiryDate, b.TransactionType, b.QuantityChange, b.BalanceAfter, " +
                "b.UnitCostBase, b.ReferenceType, b.ReferenceId, b.ReferenceCode, b.Note, b.CreatedBy, b.CreatedAt " +
                "FROM LedgerWithBalance b " + whereClause +
                " ORDER BY b.CreatedAt " + orderDirection + ", b.StockLedgerId " + orderDirection +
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

            List<Object> items = new ArrayList<>();
            try (PreparedStatement dataPs = conn.prepareStatement(dataSql)) {
                setParameters(dataPs, params);
                int idx = params.size() + 1;
                dataPs.setInt(idx++, offset);
                dataPs.setInt(idx, size);

                try (ResultSet rs = dataPs.executeQuery()) {
                    while (rs.next()) {
                        items.add(mapRowToDto(rs));
                    }
                }
            }

            return new PagedResponse(items, page, size, total);
        }
    }

    private void setParameters(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object param = params.get(i);
            if (param instanceof Integer) {
                ps.setInt(i + 1, (Integer) param);
            } else if (param instanceof Long) {
                ps.setLong(i + 1, (Long) param);
            } else if (param instanceof String) {
                ps.setString(i + 1, (String) param);
            } else if (param instanceof Timestamp) {
                ps.setTimestamp(i + 1, (Timestamp) param);
            }
        }
    }

    private StockLedgerDto mapRowToDto(ResultSet rs) throws SQLException {
        StockLedgerDto dto = new StockLedgerDto();
        dto.id = rs.getLong("StockLedgerId");
        dto.branchId = rs.getObject("BranchId", Integer.class);
        dto.drugId = rs.getObject("DrugId", Integer.class);
        long lotId = rs.getLong("LotId");
        dto.lotId = rs.wasNull() ? null : lotId;
        dto.lotNumber = rs.getString("LotNumber");

        Date expiryDate = rs.getDate("ExpiryDate");
        dto.expiryDate = expiryDate != null ? expiryDate.toLocalDate() : null;

        dto.movementType = rs.getString("TransactionType");
        dto.quantityChange = rs.getBigDecimal("QuantityChange");
        dto.balanceAfter = rs.getBigDecimal("BalanceAfter");
        dto.unitCost = rs.getBigDecimal("UnitCostBase");
        dto.referenceType = rs.getString("ReferenceType");

        long refId = rs.getLong("ReferenceId");
        dto.referenceId = rs.wasNull() ? null : refId;
        dto.referenceCode = rs.getString("ReferenceCode");
        dto.note = rs.getString("Note");
        dto.createdBy = rs.getObject("CreatedBy", Integer.class);

        Timestamp createdAt = rs.getTimestamp("CreatedAt");
        dto.createdAt = createdAt != null ? createdAt.toLocalDateTime() : null;
        return dto;
    }
}