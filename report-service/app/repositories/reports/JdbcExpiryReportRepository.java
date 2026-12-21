package repositories.reports;

import models.reports.expiry.DrugBatchStock;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * BE-102: JDBC Implementation for Expiry Report Repository
 * 
 * Fetches drug lot data from inventory.DrugLots and inventory.StockByLot
 * to identify expired and near-expiry drugs for loss reports.
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class JdbcExpiryReportRepository implements ExpiryReportRepository {
    
    private final Database database;
    
    @Inject
    public JdbcExpiryReportRepository(Database database) {
        this.database = database;
    }
    
    /**
     * Fetch all drug lots with current stock quantity
     * 
     * Query structure:
     * - Join DrugLots with StockByLot to get current quantity
     * - Join with Drugs, Units, Branches for display info
     * - Include both expired and active lots for comprehensive reporting
     * 
     * @return List of drug batch stock entries
     */
    @Override
    public List<DrugBatchStock> findAllBatches() {
        String sql = """
            SELECT 
                dl.LotId,
                dl.LotNumber,
                dl.DrugId,
                d.DrugCode,
                d.DrugName,
                u.UnitName,
                dl.BranchId,
                b.BranchName,
                dl.ExpiryDate,
                dl.PurchaseCostBase,
                COALESCE(sbl.QuantityBase, 0) AS CurrentStock
            FROM inventory.DrugLots dl
            LEFT JOIN inventory.StockByLot sbl 
                ON sbl.LotId = dl.LotId
            INNER JOIN catalog.Drugs d 
                ON d.DrugId = dl.DrugId
            INNER JOIN catalog.Units u 
                ON u.UnitId = d.BaseUnitId
            INNER JOIN catalog.Branches b 
                ON b.BranchId = dl.BranchId
            WHERE sbl.QuantityBase > 0  -- Only lots with stock
            ORDER BY dl.ExpiryDate, dl.BranchId, dl.DrugId
        """;
        
        return database.withConnection(connection -> {
            List<DrugBatchStock> batches = new ArrayList<>();
            
            try (PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet rs = statement.executeQuery()) {
                
                while (rs.next()) {
                    batches.add(mapResultSetToBatch(rs));
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to fetch drug batches for expiry report", e);
            }
            
            return batches;
        });
    }
    
    /**
     * Map ResultSet row to DrugBatchStock model
     */
    private DrugBatchStock mapResultSetToBatch(ResultSet rs) throws SQLException {
        long lotId = rs.getLong("LotId");
        String batchId = "BATCH-" + lotId;  // Convert long to String for model
        String lotNumber = rs.getString("LotNumber");
        long drugId = rs.getLong("DrugId");
        String drugCode = rs.getString("DrugCode");
        String drugName = rs.getString("DrugName");
        String unitName = rs.getString("UnitName");
        int branchId = rs.getInt("BranchId");
        String branchName = rs.getString("BranchName");
        
        // Convert SQL Date to LocalDate
        java.sql.Date expiryDateSql = rs.getDate("ExpiryDate");
        LocalDate expiryDate = expiryDateSql != null ? expiryDateSql.toLocalDate() : null;
        
        double purchaseCostBase = rs.getDouble("PurchaseCostBase");
        long currentStock = rs.getLong("CurrentStock");
        
        return new DrugBatchStock(
                batchId,            // String (converted from lotId)
                branchId,           // Integer
                branchName,         // String
                drugId,             // Long
                drugCode,           // String
                drugName,           // String
                unitName,           // String (unit)
                lotNumber,          // String
                expiryDate,         // LocalDate
                currentStock,       // long (quantity)
                java.math.BigDecimal.valueOf(purchaseCostBase)  // BigDecimal (unitCost)
        );
    }
}
