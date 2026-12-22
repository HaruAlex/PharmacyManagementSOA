package repositories.reports;

import models.reports.purchase.PurchaseReportItem;
import models.reports.purchase.PurchaseReportQuery;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * BE-100: JDBC Implementation for Purchase Report Repository
 * 
 * Fetches purchase order data from purchase.PurchaseOrders table
 * aggregated with purchase details and payment information.
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class JdbcPurchaseReportRepository implements PurchaseReportRepository {
    
    private final Database database;
    
    @Inject
    public JdbcPurchaseReportRepository(Database database) {
        this.database = database;
    }
    
    /**
     * Find purchase orders matching query criteria
     * 
     * Query structure:
     * - Join PurchaseOrders with Suppliers, Branches
     * - Aggregate details count
     * - Calculate debt (TotalAmount - PaidAmount)
     * - Filter by branch, supplier, status, date range
     * 
     * @param query Filter criteria
     * @return List of purchase report items
     */
    @Override
    public List<PurchaseReportItem> findPurchaseOrders(PurchaseReportQuery query) {
        StringBuilder sql = new StringBuilder("""
            SELECT 
                po.PurchaseOrderId,
                po.OrderCode AS PurchaseOrderCode,
                po.OrderDate,
                po.SupplierId,
                s.SupplierName,
                po.BranchId,
                b.BranchName,
                po.Status,
                COALESCE((SELECT SUM(pod.QuantityBase * pod.ExpectedUnitCost)
                          FROM purchase.PurchaseOrderDetails pod
                          WHERE pod.PurchaseOrderId = po.PurchaseOrderId), 0) AS TotalAmount,
                CAST(0 AS DECIMAL(18,2)) AS PaidAmount,
                COALESCE((SELECT SUM(pod.QuantityBase * pod.ExpectedUnitCost)
                          FROM purchase.PurchaseOrderDetails pod
                          WHERE pod.PurchaseOrderId = po.PurchaseOrderId), 0) AS DebtAmount,
                (SELECT COUNT(*) FROM purchase.PurchaseOrderDetails pod 
                 WHERE pod.PurchaseOrderId = po.PurchaseOrderId) AS ItemCount,
                po.OrderDate AS CreatedAt
            FROM purchase.PurchaseOrders po
            INNER JOIN catalog.Suppliers s ON s.SupplierId = po.SupplierId
            INNER JOIN catalog.Branches b ON b.BranchId = po.BranchId
            WHERE 1=1
        """);
        
        // Add filters
        if (query.getBranchId() != null) {
            sql.append(" AND po.BranchId = ?");
        }
        if (query.getSupplierId() != null) {
            sql.append(" AND po.SupplierId = ?");
        }
        if (query.getStatus() != null && !query.getStatus().isEmpty()) {
            sql.append(" AND po.Status = ?");
        }
        if (query.getFromDate() != null) {
            sql.append(" AND po.OrderDate >= ?");
        }
        if (query.getToDate() != null) {
            sql.append(" AND po.OrderDate <= ?");
        }
        
        sql.append(" ORDER BY po.OrderDate DESC, po.PurchaseOrderId DESC");
        
        return database.withConnection(connection -> {
            List<PurchaseReportItem> items = new ArrayList<>();
            
            try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
                int paramIndex = 1;
                
                // Set filter parameters
                if (query.getBranchId() != null) {
                    statement.setInt(paramIndex++, query.getBranchId());
                }
                if (query.getSupplierId() != null) {
                    statement.setLong(paramIndex++, query.getSupplierId());
                }
                if (query.getStatus() != null && !query.getStatus().isEmpty()) {
                    statement.setString(paramIndex++, query.getStatus());
                }
                if (query.getFromDate() != null) {
                    statement.setTimestamp(paramIndex++, Timestamp.from(query.getFromDate()));
                }
                if (query.getToDate() != null) {
                    statement.setTimestamp(paramIndex++, Timestamp.from(query.getToDate()));
                }
                
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        items.add(mapResultSetToItem(rs));
                    }
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to fetch purchase orders", e);
            }
            
            return items;
        });
    }
    
    /**
     * Map ResultSet row to PurchaseReportItem model
     */
    private PurchaseReportItem mapResultSetToItem(ResultSet rs) throws SQLException {
        Timestamp orderDateTs = rs.getTimestamp("OrderDate");
        Instant orderDate = orderDateTs != null ? orderDateTs.toInstant() : Instant.now();
        Timestamp createdAtTs = rs.getTimestamp("CreatedAt");
        Instant createdAt = createdAtTs != null ? createdAtTs.toInstant() : orderDate;
        return new PurchaseReportItem(
                rs.getLong("PurchaseOrderId"),
                rs.getString("PurchaseOrderCode"),
                orderDate,
                rs.getLong("SupplierId"),
                rs.getString("SupplierName"),
                rs.getInt("BranchId"),
                rs.getString("BranchName"),
                rs.getString("Status"),
                rs.getBigDecimal("TotalAmount"),
                rs.getBigDecimal("PaidAmount"),
                rs.getBigDecimal("DebtAmount"),
                rs.getInt("ItemCount"),
                createdAt
        );
    }
}
