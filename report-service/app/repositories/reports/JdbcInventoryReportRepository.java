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
                slr.StockLedgerRecordId,
                slr.BranchId,
                b.BranchName,
                slr.DrugId,
                d.DrugCode,
                d.DrugName,
                u.UnitName,
                dl.LotNumber,
                slr.MovementType,
                slr.DeltaQuantity,
                slr.CreatedAt,
                slr.RefCode,
                slr.Note
            FROM inventory.StockLedgerRecords slr
            INNER JOIN inventory.DrugLots dl ON dl.LotId = slr.LotId
            INNER JOIN catalog.Drugs d ON d.DrugId = slr.DrugId
            INNER JOIN catalog.Units u ON u.UnitId = d.BaseUnitId
            INNER JOIN catalog.Branches b ON b.BranchId = slr.BranchId
            ORDER BY slr.CreatedAt, slr.StockLedgerRecordId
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
        String movementId = "MOV-" + rs.getLong("StockLedgerRecordId");
        int branchId = rs.getInt("BranchId");
        String branchName = rs.getString("BranchName");
        long drugId = rs.getLong("DrugId");
        String drugCode = rs.getString("DrugCode");
        String drugName = rs.getString("DrugName");
        String unitName = rs.getString("UnitName");
        String lotNumber = rs.getString("LotNumber");
        
        // Parse movement type from database string
        String movementTypeStr = rs.getString("MovementType");
        StockMovementType movementType = parseMovementType(movementTypeStr);
        
        long deltaQuantity = rs.getLong("DeltaQuantity");
        Instant createdAt = rs.getTimestamp("CreatedAt").toInstant();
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
                deltaQuantity,
                createdAt,
                refCode,
                note
        );
    }
    
    /**
     * Parse movement type from database string to enum
     * 
     * Database values:
     * - "IMPORT_PURCHASE" → StockMovementType.IMPORT_PURCHASE
     * - "SALE_OUT" → StockMovementType.SALE_OUT
     * - "TRANSFER_IN" → StockMovementType.TRANSFER_IN
     * - "TRANSFER_OUT" → StockMovementType.TRANSFER_OUT
     * - "ADJUSTMENT_IN" → StockMovementType.ADJUSTMENT_IN
     * - "ADJUSTMENT_OUT" → StockMovementType.ADJUSTMENT_OUT
     * - "DISPOSAL_OUT" → StockMovementType.DISPOSAL_OUT
     * - "RETURN_IN" → StockMovementType.RETURN_IN
     */
    private StockMovementType parseMovementType(String dbValue) {
        if (dbValue == null) {
            return StockMovementType.ADJUSTMENT_IN; // Default fallback
        }
        
        try {
            return StockMovementType.valueOf(dbValue);
        } catch (IllegalArgumentException e) {
            // Log warning and return default
            play.Logger.warn("Unknown movement type from database: " + dbValue);
            return StockMovementType.ADJUSTMENT_IN;
        }
    }
}
