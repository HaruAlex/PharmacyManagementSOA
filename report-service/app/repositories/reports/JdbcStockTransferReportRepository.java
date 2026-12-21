package repositories.reports;

import models.reports.transfer.StockTransferRecord;
import models.reports.transfer.TransferStatus;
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
 * BE-103: JDBC Implementation for Stock Transfer Report Repository
 * 
 * Fetches stock transfer data from inventory.StockTransfers table
 * including transfer details, discrepancies, and status tracking.
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class JdbcStockTransferReportRepository implements StockTransferReportRepository {
    
    private final Database database;
    
    @Inject
    public JdbcStockTransferReportRepository(Database database) {
        this.database = database;
    }
    
    /**
     * Fetch all stock transfer details with drug and lot information
     * 
     * Query structure:
     * - Join StockTransfers with StockTransferDetails for drug-level data
     * - Join with DrugLots, Drugs, Units for display info
     * - Join with StockTransferReceives for received quantity
     * - Include all statuses for comprehensive reporting
     * 
     * @return List of stock transfer records (detail level)
     */
    @Override
    public List<StockTransferRecord> findAllTransfers() {
        String sql = """
            SELECT 
                st.StockTransferId,
                st.TransferCode,
                st.SourceBranchId,
                sb.BranchName AS SourceBranchName,
                st.DestinationBranchId,
                db.BranchName AS DestinationBranchName,
                std.DrugId,
                d.DrugCode,
                d.DrugName,
                u.UnitName,
                dl.LotNumber,
                std.QuantityBase AS ShippedQuantity,
                COALESCE(str.ReceivedQuantityBase, 0) AS ReceivedQuantity,
                dl.PurchaseCostBase AS UnitCost,
                st.ShippedDate,
                st.ReceivedDate,
                st.Note
            FROM inventory.StockTransfers st
            INNER JOIN inventory.StockTransferDetails std 
                ON std.StockTransferId = st.StockTransferId
            LEFT JOIN inventory.StockTransferReceives str 
                ON str.StockTransferDetailId = std.StockTransferDetailId
            INNER JOIN inventory.DrugLots dl 
                ON dl.LotId = std.LotId
            INNER JOIN catalog.Drugs d 
                ON d.DrugId = std.DrugId
            INNER JOIN catalog.Units u 
                ON u.UnitId = d.BaseUnitId
            INNER JOIN catalog.Branches sb 
                ON sb.BranchId = st.SourceBranchId
            INNER JOIN catalog.Branches db 
                ON db.BranchId = st.DestinationBranchId
            WHERE st.Status NOT IN ('CANCELLED', 'REJECTED')
            ORDER BY st.RequestedDate DESC, st.StockTransferId, std.StockTransferDetailId
        """;
        
        return database.withConnection(connection -> {
            List<StockTransferRecord> transfers = new ArrayList<>();
            
            try (PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet rs = statement.executeQuery()) {
                
                while (rs.next()) {
                    transfers.add(mapResultSetToTransfer(rs));
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to fetch stock transfers for report", e);
            }
            
            return transfers;
        });
    }
    
    /**
     * Map ResultSet row to StockTransferRecord model (detail level)
     */
    private StockTransferRecord mapResultSetToTransfer(ResultSet rs) throws SQLException {
        String transferId = "TRF-" + rs.getLong("StockTransferId");
        String transferCode = rs.getString("TransferCode");
        int sourceBranchId = rs.getInt("SourceBranchId");
        String sourceBranchName = rs.getString("SourceBranchName");
        int targetBranchId = rs.getInt("DestinationBranchId");
        String targetBranchName = rs.getString("DestinationBranchName");
        
        long drugId = rs.getLong("DrugId");
        String drugCode = rs.getString("DrugCode");
        String drugName = rs.getString("DrugName");
        String unitName = rs.getString("UnitName");
        String lotNumber = rs.getString("LotNumber");
        
        long shippedQuantity = rs.getLong("ShippedQuantity");
        long receivedQuantity = rs.getLong("ReceivedQuantity");
        
        double unitCost = rs.getDouble("UnitCost");
        java.math.BigDecimal unitCostBD = java.math.BigDecimal.valueOf(unitCost);
        
        // Convert SQL Timestamp to Instant
        java.sql.Timestamp shippedTs = rs.getTimestamp("ShippedDate");
        java.time.Instant shippedAt = shippedTs != null ? shippedTs.toInstant() : null;
        
        java.sql.Timestamp receivedTs = rs.getTimestamp("ReceivedDate");
        java.time.Instant receivedAt = receivedTs != null ? receivedTs.toInstant() : null;
        
        String note = rs.getString("Note");
        
        return new StockTransferRecord(
                transferId,
                transferCode,
                sourceBranchId,
                sourceBranchName,
                targetBranchId,
                targetBranchName,
                drugId,
                drugCode,
                drugName,
                unitName,
                lotNumber,
                shippedQuantity,
                receivedQuantity,
                unitCostBD,
                shippedAt,
                receivedAt,
                note
        );
    }
}
