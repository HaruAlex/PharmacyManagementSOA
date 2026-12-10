package repositories;

import models.common.PagedResponse;
import models.stockLedger.StockLedger;
import models.stockLedger.StockLedgerDto;
import models.stockLedger.StockLedgerType;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Singleton
public class StockLedgerRepository {

    private final Database db;

    @Inject
    public StockLedgerRepository(Database db) {
        this.db = db;
    }

    public Long insert(Connection conn, StockLedger ledger) throws SQLException {
        String sql = "INSERT INTO inventory.StockLedger " +
                "(BranchId, DrugId, LotId, TransactionType, ReferenceType, ReferenceId, " +
                "QuantityChange, UnitCostBase, CreatedBy, CreatedAt, Note) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, ledger.getBranchId());
            ps.setInt(2, ledger.getDrugId());
            ps.setInt(3, ledger.getLotId());
            ps.setString(4, StockLedgerType.toDatabaseCode(ledger.getMovementType()));
            ps.setString(5, ledger.getReferenceType());
            if (ledger.getReferenceId() == null) {
                ps.setNull(6, Types.BIGINT);
            } else {
                ps.setLong(6, ledger.getReferenceId());
            }
            ps.setBigDecimal(7, ledger.getQuantityChange());
            if (ledger.getUnitCost() == null) {
                ps.setNull(8, Types.DECIMAL);
            } else {
                ps.setBigDecimal(8, ledger.getUnitCost());
            }
            if (ledger.getCreatedBy() == null) {
                ps.setNull(9, Types.INTEGER);
            } else {
                ps.setInt(9, ledger.getCreatedBy());
            }
            LocalDateTime createdAt = ledger.getCreatedAt() == null
                    ? LocalDateTime.now()
                    : ledger.getCreatedAt();
            ps.setTimestamp(10, Timestamp.valueOf(createdAt));
            ps.setString(11, ledger.getNote());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Không lấy được StockLedgerId vừa tạo");
                }
                return keys.getLong(1);
            }
        }
    }

    public PagedResponse findLedger(
            Integer branchId,
            Integer drugId,
            Integer lotId,
            String movementType,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            int page,
            int size,
            String sortOrder
    ) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (branchId != null) {
            where.append(" AND b.BranchId = ? ");
            params.add(branchId);
        }
        if (drugId != null) {
            where.append(" AND b.DrugId = ? ");
            params.add(drugId);
        }
        if (lotId != null) {
            where.append(" AND b.LotId = ? ");
            params.add(lotId);
        }
        if (movementType != null && !movementType.isBlank()) {
            where.append(" AND b.TransactionType = ? ");
            params.add(StockLedgerType.toDatabaseCode(movementType));
        }
        if (fromDate != null) {
            where.append(" AND b.CreatedAt >= ? ");
            params.add(Timestamp.valueOf(fromDate));
        }
        if (toDate != null) {
            where.append(" AND b.CreatedAt <= ? ");
            params.add(Timestamp.valueOf(toDate));
        }

        String direction = "ASC".equalsIgnoreCase(sortOrder) ? "ASC" : "DESC";
        int offset = (page - 1) * size;
        String countSql = "SELECT COUNT(*) FROM inventory.StockLedger b " + where;
        String dataSql = "SELECT b.StockLedgerId AS Id, b.BranchId, b.DrugId, b.LotId, " +
                "l.LotNumber, l.ExpiryDate, b.TransactionType, b.QuantityChange, b.UnitCostBase, " +
                "b.ReferenceType, b.ReferenceId, t.TransferCode AS ReferenceCode, b.Note, " +
                "b.CreatedBy, b.CreatedAt " +
                "FROM inventory.StockLedger b " +
                "LEFT JOIN inventory.DrugLots l ON l.LotId = b.LotId " +
                "LEFT JOIN inventory.StockTransfers t ON b.ReferenceType = 'TRANSFER' AND t.TransferId = b.ReferenceId " +
                where +
                " ORDER BY b.CreatedAt " + direction + ", b.StockLedgerId " + direction +
                " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = db.getConnection()) {
            long total;
            try (PreparedStatement ps = conn.prepareStatement(countSql)) {
                setParameters(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    total = rs.getLong(1);
                }
            }

            List<Object> items = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(dataSql)) {
                setParameters(ps, params);
                ps.setInt(params.size() + 1, offset);
                ps.setInt(params.size() + 2, size);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        items.add(mapRow(rs));
                    }
                }
            }
            return new PagedResponse(items, page, size, total);
        }
    }

    private void setParameters(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object value = params.get(i);
            int position = i + 1;
            if (value instanceof Integer) {
                ps.setInt(position, (Integer) value);
            } else if (value instanceof Timestamp) {
                ps.setTimestamp(position, (Timestamp) value);
            } else if (value instanceof Long) {
                ps.setLong(position, (Long) value);
            } else if (value instanceof String) {
                ps.setString(position, (String) value);
            }
        }
    }

    private StockLedgerDto mapRow(ResultSet rs) throws SQLException {
        StockLedgerDto dto = new StockLedgerDto();
        dto.id = rs.getLong("Id");
        dto.branchId = rs.getObject("BranchId", Integer.class);
        dto.drugId = rs.getObject("DrugId", Integer.class);
        dto.lotId = rs.getInt("LotId");
        dto.lotNumber = rs.getString("LotNumber");
        java.sql.Date expiryDate = rs.getDate("ExpiryDate");
        dto.expiryDate = expiryDate == null ? null : expiryDate.toLocalDate();
        dto.movementType = StockLedgerType.toApiCode(rs.getString("TransactionType"));
        dto.quantityChange = rs.getBigDecimal("QuantityChange");
        dto.balanceAfter = null;
        dto.unitCost = rs.getBigDecimal("UnitCostBase");
        dto.referenceType = rs.getString("ReferenceType");
        dto.referenceId = rs.getLong("ReferenceId");
        dto.referenceCode = rs.getString("ReferenceCode");
        dto.note = rs.getString("Note");
        dto.createdBy = rs.getObject("CreatedBy", Integer.class);
        Timestamp createdAt = rs.getTimestamp("CreatedAt");
        dto.createdAt = createdAt == null ? null : createdAt.toLocalDateTime();
        return dto;
    }
}
