package repositories.reports;

import models.reports.inventory.StockLedgerEntry;
import models.reports.inventory.StockMovementType;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * BE-99: JDBC Implementation for Inventory Report Repository
 * 
 * Fetches stock movement data from inventory.StockLedgerRecords table
 * for inventory reports (opening stock, purchases, sales, closing stock).
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class JdbcInventoryReportRepository implements InventoryReportRepository {
    
    private final Database database;
    
    @Inject
    public JdbcInventoryReportRepository(Database database) {
        this.database = database;
    }
    
    /**
     * Fetch all stock movements from StockLedgerRecords
     * 
     * Query structure:
     * - Join StockLedgerRecords with DrugLots, Drugs, Units, Branches
     * - Order by CreatedAt for chronological analysis
     * 
     * @return List of stock ledger entries
     */
    @Override
    public List<StockLedgerEntry> findAllMovements() {
        String sql = """
            SELECT 
                sl.StockLedgerId,
                sl.BranchId,
                b.BranchName,
                sl.DrugId,
                d.DrugCode,
                d.DrugName,
                u.UnitName,
                dl.LotNumber,
                sl.TransactionType,
                sl.QuantityChange,
                sl.CreatedAt,
                COALESCE(sl.ReferenceType, '') + CASE WHEN sl.ReferenceId IS NOT NULL THEN '-' + CAST(sl.ReferenceId AS VARCHAR(30)) ELSE '' END AS RefCode,
                sl.Note
            FROM inventory.StockLedger sl
            INNER JOIN inventory.DrugLots dl ON dl.LotId = sl.LotId
            INNER JOIN catalog.Drugs d ON d.DrugId = sl.DrugId
            INNER JOIN catalog.Units u ON u.UnitId = d.BaseUnitId
            INNER JOIN catalog.Branches b ON b.BranchId = sl.BranchId
            ORDER BY sl.CreatedAt, sl.StockLedgerId
        """;
        
        return database.withConnection(connection -> {
            List<StockLedgerEntry> entries = new ArrayList<>();
            
            try (PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet rs = statement.executeQuery()) {
                
                while (rs.next()) {
                    entries.add(mapResultSetToEntry(rs));
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to fetch stock movements", e);
            }
            
            return entries;
        });
    }
    
    /**
     * Map ResultSet row to StockLedgerEntry model
     */
    private StockLedgerEntry mapResultSetToEntry(ResultSet rs) throws SQLException {
        String movementId = "MOV-" + rs.getLong("StockLedgerId");
        int branchId = rs.getInt("BranchId");
        String branchName = rs.getString("BranchName");
        long drugId = rs.getLong("DrugId");
        String drugCode = rs.getString("DrugCode");
        String drugName = rs.getString("DrugName");
        String unitName = rs.getString("UnitName");
        String lotNumber = rs.getString("LotNumber");
        
        java.math.BigDecimal qtyChange = rs.getBigDecimal("QuantityChange");
        long rawQty = qtyChange != null ? qtyChange.longValue() : 0L;
        
        // Parse movement type from database string
        String movementTypeStr = rs.getString("TransactionType");
        StockMovementType movementType = parseMovementType(movementTypeStr, rawQty);
        
        long quantity = Math.abs(rawQty);
        java.sql.Timestamp createdTs = rs.getTimestamp("CreatedAt");
        Instant createdAt = createdTs != null ? createdTs.toInstant() : Instant.now();
        String refCode = rs.getString("RefCode");
        String note = rs.getString("Note");
        
        return new StockLedgerEntry(
                movementId,
                branchId,
                branchName,
                drugId,
                drugCode,
                drugName,
                unitName,
                lotNumber,
                movementType,
                quantity,
                createdAt,
                refCode,
                note
        );
    }
    
    private StockMovementType parseMovementType(String dbValue, long rawQty) {
        if (dbValue == null || dbValue.isBlank()) {
            return rawQty < 0 ? StockMovementType.ADJUSTMENT_OUT : StockMovementType.ADJUSTMENT_IN;
        }
        
        switch (dbValue.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "PURCHASE_IN":
            case "IMPORT_PURCHASE":
                return StockMovementType.IMPORT_PURCHASE;
            case "TRANSFER_IN":
                return StockMovementType.TRANSFER_IN;
            case "SALES_RETURN":
            case "RETURN_IN":
                return StockMovementType.SALES_RETURN;
            case "ADJUSTMENT_IN":
            case "STOCKTAKE_IN":
                return StockMovementType.ADJUSTMENT_IN;
            case "SALE_OUT":
            case "SALES_OUT":
                return StockMovementType.SALE_OUT;
            case "TRANSFER_OUT":
                return StockMovementType.TRANSFER_OUT;
            case "DISPOSAL_OUT":
            case "SUPPLIER_RETURN_OUT":
                return StockMovementType.DISPOSAL_OUT;
            case "ADJUSTMENT_OUT":
            case "STOCKTAKE_OUT":
                return StockMovementType.ADJUSTMENT_OUT;
            default:
                play.Logger.warn("Unknown movement type from database: " + dbValue);
                return rawQty < 0 ? StockMovementType.ADJUSTMENT_OUT : StockMovementType.ADJUSTMENT_IN;
        }
    }
}
