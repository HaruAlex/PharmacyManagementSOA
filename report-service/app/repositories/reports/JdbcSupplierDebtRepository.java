package repositories.reports;

import models.reports.debt.SupplierDebtItem;
import models.reports.debt.SupplierDebtQuery;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * BE-101: JDBC Implementation for Supplier Debt Report Repository
 * 
 * Aggregates purchase order data to calculate debt per supplier:
 * - Total purchased amount
 * - Total paid amount
 * - Current debt (purchased - paid)
 * - Count of pending orders
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class JdbcSupplierDebtRepository implements SupplierDebtRepository {
    
    private final Database database;
    
    @Inject
    public JdbcSupplierDebtRepository(Database database) {
        this.database = database;
    }
    
    /**
     * Find supplier debt aggregated from all purchase orders
     * 
     * Query structure:
     * - Aggregate PurchaseOrders by SupplierId
     * - Calculate SUM(TotalAmount), SUM(PaidAmount), and CurrentDebt
     * - Count pending orders (Status != 'COMPLETED' AND Status != 'CANCELLED')
     * - Filter by supplierId, keyword, minDebt, onlyWithDebt
     * 
     * @param query Filter criteria
     * @return List of supplier debt items
     */
    @Override
    public List<SupplierDebtItem> findSupplierDebt(SupplierDebtQuery query) {
        StringBuilder sql = new StringBuilder("""
            SELECT 
                s.SupplierId,
                s.SupplierCode,
                s.SupplierName,
                s.ContactPerson,
                s.Phone,
                COALESCE(SUM(po.TotalAmount), 0) AS TotalPurchased,
                COALESCE(SUM(po.PaidAmount), 0) AS TotalPaid,
                COALESCE(SUM(po.TotalAmount - COALESCE(po.PaidAmount, 0)), 0) AS CurrentDebt,
                COALESCE(SUM(CASE 
                    WHEN po.Status NOT IN ('COMPLETED', 'CANCELLED') THEN 1 
                    ELSE 0 
                END), 0) AS PendingOrdersCount
            FROM purchase.Suppliers s
            LEFT JOIN purchase.PurchaseOrders po ON po.SupplierId = s.SupplierId
            WHERE 1=1
        """);
        
        // Add filters
        if (query.getSupplierId() != null) {
            sql.append(" AND s.SupplierId = ?");
        }
        if (query.getKeyword() != null && !query.getKeyword().isEmpty()) {
            sql.append(" AND (s.SupplierName LIKE ? OR s.SupplierCode LIKE ? OR s.ContactPerson LIKE ?)");
        }
        
        sql.append(" GROUP BY s.SupplierId, s.SupplierCode, s.SupplierName, s.ContactPerson, s.Phone");
        
        // Having clause for minDebt and onlyWithDebt
        if (query.getMinDebt() != null) {
            sql.append(" HAVING COALESCE(SUM(po.TotalAmount - COALESCE(po.PaidAmount, 0)), 0) >= ?");
        } else if (query.isOnlyWithDebt()) {
            sql.append(" HAVING COALESCE(SUM(po.TotalAmount - COALESCE(po.PaidAmount, 0)), 0) > 0");
        }
        
        sql.append(" ORDER BY CurrentDebt DESC, s.SupplierName");
        
        return database.withConnection(connection -> {
            List<SupplierDebtItem> items = new ArrayList<>();
            
            try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
                int paramIndex = 1;
                
                // Set filter parameters
                if (query.getSupplierId() != null) {
                    statement.setLong(paramIndex++, query.getSupplierId());
                }
                if (query.getKeyword() != null && !query.getKeyword().isEmpty()) {
                    String keywordPattern = "%" + query.getKeyword() + "%";
                    statement.setString(paramIndex++, keywordPattern);
                    statement.setString(paramIndex++, keywordPattern);
                    statement.setString(paramIndex++, keywordPattern);
                }
                if (query.getMinDebt() != null) {
                    statement.setBigDecimal(paramIndex++, query.getMinDebt());
                }
                
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        items.add(mapResultSetToItem(rs));
                    }
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to fetch supplier debt", e);
            }
            
            return items;
        });
    }
    
    /**
     * Map ResultSet row to SupplierDebtItem model
     */
    private SupplierDebtItem mapResultSetToItem(ResultSet rs) throws SQLException {
        return new SupplierDebtItem(
                rs.getLong("SupplierId"),
                rs.getString("SupplierCode"),
                rs.getString("SupplierName"),
                rs.getString("ContactPerson"),
                rs.getString("Phone"),
                rs.getBigDecimal("TotalPurchased"),
                rs.getBigDecimal("TotalPaid"),
                rs.getBigDecimal("CurrentDebt"),
                rs.getInt("PendingOrdersCount")
        );
    }
}
