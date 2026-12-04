package repositories;

import models.InvoiceDetail;
import play.db.Database;

import javax.inject.Inject;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

/**
 * InvoiceDetailRepository - JDBC Repository cho chi tiết hóa đơn
 * 
 * Database Table: sales.InvoiceDetails
 * - invoiceDetailId (PK)
 * - invoiceId (FK)
 * - drugId (FK)
 * - unitId (FK)
 * - quantity
 * - quantityBase
 * - unitPrice
 * - discountAmount
 * - lineTotal
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class InvoiceDetailRepository {
    
    private final Database database;
    
    @Inject
    public InvoiceDetailRepository(Database database) {
        this.database = database;
    }
    
    /**
     * Lấy chi tiết hóa đơn theo ID
     */
    public Optional<InvoiceDetail> findById(Long invoiceDetailId) {
        return findById(invoiceDetailId, null);
    }

    public Optional<InvoiceDetail> findById(Long invoiceDetailId, Long branchScope) {
        String sql = "SELECT d.* FROM sales.InvoiceDetails d " +
                "JOIN sales.Invoices i ON i.InvoiceId = d.InvoiceId " +
                "WHERE d.InvoiceDetailId = ?" +
                (branchScope == null ? "" : " AND i.BranchId = ?");
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, invoiceDetailId);
            if (branchScope != null) {
                stmt.setLong(2, branchScope);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToInvoiceDetail(rs));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access invoice details", e);
        }
        return Optional.empty();
    }
    
    /**
     * Lấy tất cả chi tiết của một hóa đơn
     */
    public List<InvoiceDetail> findByInvoiceId(Long invoiceId) {
        return findByInvoiceId(invoiceId, null);
    }

    public List<InvoiceDetail> findByInvoiceId(Long invoiceId, Long branchScope) {
        String sql = "SELECT d.* FROM sales.InvoiceDetails d " +
                "JOIN sales.Invoices i ON i.InvoiceId = d.InvoiceId " +
                "WHERE d.InvoiceId = ?" +
                (branchScope == null ? "" : " AND i.BranchId = ?") +
                " ORDER BY d.InvoiceDetailId";
        List<InvoiceDetail> details = new ArrayList<>();
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, invoiceId);
            if (branchScope != null) {
                stmt.setLong(2, branchScope);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    details.add(mapRowToInvoiceDetail(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load invoice details for invoice " + invoiceId, e);
        }
        return details;
    }
    
    /**
     * Thêm chi tiết hóa đơn mới
     */
    public Long create(InvoiceDetail detail) {
        return create(detail, null);
    }

    public Long create(InvoiceDetail detail, Long branchScope) {
        String sql = "INSERT INTO sales.InvoiceDetails " +
                "(InvoiceId, DrugId, UnitId, Quantity, QuantityBase, UnitPrice, DiscountAmount, LineTotal) " +
                "SELECT ?, ?, ?, ?, ?, ?, ?, ? WHERE EXISTS " +
                "(SELECT 1 FROM sales.Invoices WHERE InvoiceId = ? AND Status = 'DRAFT'" +
                (branchScope == null ? "" : " AND BranchId = ?") + ")";
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            stmt.setLong(1, detail.getInvoiceId());
            stmt.setLong(2, detail.getDrugId());
            stmt.setLong(3, detail.getUnitId());
            stmt.setBigDecimal(4, detail.getQuantity());
            stmt.setBigDecimal(5, detail.getQuantityBase());
            stmt.setBigDecimal(6, detail.getUnitPrice());
            stmt.setBigDecimal(7, detail.getDiscountAmount() != null ? detail.getDiscountAmount() : BigDecimal.ZERO);
            stmt.setBigDecimal(8, detail.getLineTotal());
            stmt.setLong(9, detail.getInvoiceId());
            if (branchScope != null) {
                stmt.setLong(10, branchScope);
            }
            
            stmt.executeUpdate();
            
            try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to create invoice detail", e);
        }
        return null;
    }
    
    /**
     * Cập nhật chi tiết hóa đơn
     */
    public boolean update(InvoiceDetail detail) {
        return update(detail, null);
    }

    public boolean update(InvoiceDetail detail, Long branchScope) {
        String sql = "UPDATE d SET " +
                "Quantity = ?, QuantityBase = ?, UnitPrice = ?, DiscountAmount = ?, LineTotal = ? " +
                "FROM sales.InvoiceDetails d JOIN sales.Invoices i ON i.InvoiceId = d.InvoiceId " +
                "WHERE d.InvoiceDetailId = ? AND i.Status = 'DRAFT'" +
                (branchScope == null ? "" : " AND i.BranchId = ?");
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setBigDecimal(1, detail.getQuantity());
            stmt.setBigDecimal(2, detail.getQuantityBase());
            stmt.setBigDecimal(3, detail.getUnitPrice());
            stmt.setBigDecimal(4, detail.getDiscountAmount() != null ? detail.getDiscountAmount() : BigDecimal.ZERO);
            stmt.setBigDecimal(5, detail.getLineTotal());
            stmt.setLong(6, detail.getInvoiceDetailId());
            if (branchScope != null) {
                stmt.setLong(7, branchScope);
            }
            
            int rowsAffected = stmt.executeUpdate();
            return rowsAffected > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to update invoice detail", e);
        }
    }
    
    /**
     * Xóa chi tiết hóa đơn
     */
    public boolean delete(Long invoiceDetailId) {
        return delete(invoiceDetailId, null);
    }

    public boolean delete(Long invoiceDetailId, Long branchScope) {
        String sql = "DELETE d FROM sales.InvoiceDetails d " +
                "JOIN sales.Invoices i ON i.InvoiceId = d.InvoiceId " +
                "WHERE d.InvoiceDetailId = ? AND i.Status = 'DRAFT'" +
                (branchScope == null ? "" : " AND i.BranchId = ?");
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, invoiceDetailId);
            if (branchScope != null) {
                stmt.setLong(2, branchScope);
            }
            int rowsAffected = stmt.executeUpdate();
            return rowsAffected > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to delete invoice detail", e);
        }
    }
    
    /**
     * Lấy tổng số tiền của các chi tiết trong một hóa đơn
     */
    public BigDecimal getTotalByInvoiceId(Long invoiceId) {
        return getTotalByInvoiceId(invoiceId, null);
    }

    public BigDecimal getTotalByInvoiceId(Long invoiceId, Long branchScope) {
        String sql = "SELECT COALESCE(SUM(LineTotal), 0) as total FROM sales.InvoiceDetails WHERE InvoiceId = ?";
        if (branchScope != null) {
            sql = "SELECT COALESCE(SUM(d.LineTotal), 0) as total FROM sales.InvoiceDetails d " +
                    "JOIN sales.Invoices i ON i.InvoiceId = d.InvoiceId " +
                    "WHERE d.InvoiceId = ? AND i.BranchId = ?";
        }
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, invoiceId);
            if (branchScope != null) {
                stmt.setLong(2, branchScope);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("total");
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load invoice detail total", e);
        }
        return BigDecimal.ZERO;
    }
    
    /**
     * Lấy số lượng chi tiết trong một hóa đơn
     */
    public int getCountByInvoiceId(Long invoiceId) {
        return getCountByInvoiceId(invoiceId, null);
    }

    public int getCountByInvoiceId(Long invoiceId, Long branchScope) {
        String sql = "SELECT COUNT(*) as count FROM sales.InvoiceDetails WHERE InvoiceId = ?";
        if (branchScope != null) {
            sql = "SELECT COUNT(*) as count FROM sales.InvoiceDetails d " +
                    "JOIN sales.Invoices i ON i.InvoiceId = d.InvoiceId " +
                    "WHERE d.InvoiceId = ? AND i.BranchId = ?";
        }
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, invoiceId);
            if (branchScope != null) {
                stmt.setLong(2, branchScope);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("count");
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to count invoice details", e);
        }
        return 0;
    }
    
    /**
     * Xóa tất cả chi tiết của một hóa đơn
     */
    public int deleteByInvoiceId(Long invoiceId) {
        return deleteByInvoiceId(invoiceId, null);
    }

    public int deleteByInvoiceId(Long invoiceId, Long branchScope) {
        String sql = "DELETE d FROM sales.InvoiceDetails d " +
                "JOIN sales.Invoices i ON i.InvoiceId = d.InvoiceId " +
                "WHERE d.InvoiceId = ? AND i.Status = 'DRAFT'" +
                (branchScope == null ? "" : " AND i.BranchId = ?");
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, invoiceId);
            if (branchScope != null) {
                stmt.setLong(2, branchScope);
            }
            return stmt.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to delete invoice details", e);
        }
    }

    public boolean invoiceBelongsToBranch(Long invoiceId, Long branchId) {
        if (invoiceId == null || branchId == null) {
            return false;
        }
        String sql = "SELECT 1 FROM sales.Invoices WHERE InvoiceId = ? AND BranchId = ?";
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, invoiceId);
            stmt.setLong(2, branchId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to verify invoice branch for invoice " + invoiceId, e);
        }
    }

    public boolean invoiceIsDraftInBranch(Long invoiceId, Long branchId) {
        if (invoiceId == null) {
            return false;
        }
        String sql = "SELECT 1 FROM sales.Invoices WHERE InvoiceId = ? AND Status = 'DRAFT'" +
                (branchId == null ? "" : " AND BranchId = ?");
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, invoiceId);
            if (branchId != null) {
                stmt.setLong(2, branchId);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to verify draft invoice " + invoiceId, e);
        }
    }
    
    /**
     * Map dòng ResultSet thành object InvoiceDetail
     */
    private InvoiceDetail mapRowToInvoiceDetail(ResultSet rs) throws SQLException {
        InvoiceDetail detail = new InvoiceDetail();
        detail.setInvoiceDetailId(rs.getLong("InvoiceDetailId"));
        detail.setInvoiceId(rs.getLong("InvoiceId"));
        detail.setDrugId(rs.getLong("DrugId"));
        detail.setUnitId(rs.getLong("UnitId"));
        detail.setQuantity(rs.getBigDecimal("Quantity"));
        detail.setQuantityBase(rs.getBigDecimal("QuantityBase"));
        detail.setUnitPrice(rs.getBigDecimal("UnitPrice"));
        detail.setDiscountAmount(rs.getBigDecimal("DiscountAmount"));
        detail.setLineTotal(rs.getBigDecimal("LineTotal"));
        return detail;
    }
}
