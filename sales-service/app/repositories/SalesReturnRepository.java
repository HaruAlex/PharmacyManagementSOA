package repositories;

import models.SalesReturn;
import play.db.Database;

import javax.inject.Inject;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/**
 * SalesReturnRepository - JDBC Repository cho phiếu trả hàng
 * 
 * Database Table: sales.SalesReturns
 * - salesReturnId (PK)
 * - returnCode (UNIQUE)
 * - invoiceId (FK)
 * - createdBy (FK)
 * - returnDate
 * - status (DRAFT, APPROVED, CANCELLED)
 * - returnReasonCode
 * - note
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class SalesReturnRepository {
    
    private final Database database;
    
    @Inject
    public SalesReturnRepository(Database database) {
        this.database = database;
    }
    
    /**
     * Lấy phiếu trả theo ID
     */
    public Optional<SalesReturn> findById(Long salesReturnId) {
        return findById(salesReturnId, null);
    }

    public Optional<SalesReturn> findById(Long salesReturnId, Long branchScope) {
        String sql = "SELECT r.* FROM sales.SalesReturns r " +
                "JOIN sales.Invoices i ON i.InvoiceId = r.InvoiceId " +
                "WHERE r.SalesReturnId = ?" +
                (branchScope == null ? "" : " AND i.BranchId = ?");
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, salesReturnId);
            if (branchScope != null) {
                stmt.setLong(2, branchScope);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToSalesReturn(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return Optional.empty();
    }
    
    /**
     * Lấy phiếu trả theo mã phiếu
     */
    public Optional<SalesReturn> findByReturnCode(String returnCode) {
        return findByReturnCode(returnCode, null);
    }

    public Optional<SalesReturn> findByReturnCode(String returnCode, Long branchScope) {
        String sql = "SELECT r.* FROM sales.SalesReturns r " +
                "JOIN sales.Invoices i ON i.InvoiceId = r.InvoiceId " +
                "WHERE r.ReturnCode = ?" +
                (branchScope == null ? "" : " AND i.BranchId = ?");
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, returnCode);
            if (branchScope != null) {
                stmt.setLong(2, branchScope);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToSalesReturn(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return Optional.empty();
    }
    
    /**
     * Lấy tất cả phiếu trả của một hóa đơn
     */
    public List<SalesReturn> findByInvoiceId(Long invoiceId) {
        return findByInvoiceId(invoiceId, null);
    }

    public List<SalesReturn> findByInvoiceId(Long invoiceId, Long branchScope) {
        String sql = "SELECT r.* FROM sales.SalesReturns r " +
                "JOIN sales.Invoices i ON i.InvoiceId = r.InvoiceId " +
                "WHERE r.InvoiceId = ?" +
                (branchScope == null ? "" : " AND i.BranchId = ?") +
                " ORDER BY r.ReturnDate DESC";
        List<SalesReturn> returns = new ArrayList<>();
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, invoiceId);
            if (branchScope != null) {
                stmt.setLong(2, branchScope);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    returns.add(mapRowToSalesReturn(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return returns;
    }
    
    /**
     * Lấy tất cả phiếu trả của một user
     */
    public List<SalesReturn> findByCreatedBy(Long userId) {
        return findByCreatedBy(userId, null);
    }

    public List<SalesReturn> findByCreatedBy(Long userId, Long branchScope) {
        String sql = "SELECT r.* FROM sales.SalesReturns r " +
                "JOIN sales.Invoices i ON i.InvoiceId = r.InvoiceId " +
                "WHERE r.CreatedBy = ?" +
                (branchScope == null ? "" : " AND i.BranchId = ?") +
                " ORDER BY r.ReturnDate DESC";
        List<SalesReturn> returns = new ArrayList<>();
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, userId);
            if (branchScope != null) {
                stmt.setLong(2, branchScope);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    returns.add(mapRowToSalesReturn(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return returns;
    }
    
    /**
     * Lấy tất cả phiếu trả có status = DRAFT
     */
    public List<SalesReturn> findByStatusDraft() {
        return findByStatusDraft(null);
    }

    public List<SalesReturn> findByStatusDraft(Long branchScope) {
        String sql = "SELECT r.* FROM sales.SalesReturns r " +
                "JOIN sales.Invoices i ON i.InvoiceId = r.InvoiceId " +
                "WHERE r.Status = 'DRAFT'" +
                (branchScope == null ? "" : " AND i.BranchId = ?") +
                " ORDER BY r.ReturnDate DESC";
        List<SalesReturn> returns = new ArrayList<>();
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            if (branchScope != null) {
                stmt.setLong(1, branchScope);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    returns.add(mapRowToSalesReturn(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return returns;
    }
    
    /**
     * Thêm phiếu trả mới
     */
    public Long create(SalesReturn salesReturn) {
        String sql = "INSERT INTO sales.SalesReturns " +
                "(ReturnCode, InvoiceId, CreatedBy, ReturnDate, Status, ReturnReasonCode, Note) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            stmt.setString(1, salesReturn.getReturnCode());
            stmt.setLong(2, salesReturn.getInvoiceId());
            stmt.setLong(3, salesReturn.getCreatedBy());
            stmt.setTimestamp(4, Timestamp.valueOf(salesReturn.getReturnDate()));
            stmt.setString(5, salesReturn.getStatus().toString());
            stmt.setString(6, salesReturn.getReturnReasonCode());
            stmt.setString(7, salesReturn.getNote());
            
            stmt.executeUpdate();
            
            try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }
    
    /**
     * Cập nhật phiếu trả
     */
    public boolean update(SalesReturn salesReturn) {
        return update(salesReturn, null);
    }

    public boolean update(SalesReturn salesReturn, Long branchScope) {
        String sql = "UPDATE r SET " +
                "Status = ?, ReturnReasonCode = ?, Note = ? " +
                "FROM sales.SalesReturns r WHERE r.SalesReturnId = ?" +
                (branchScope == null ? "" : " AND EXISTS (SELECT 1 FROM sales.Invoices i " +
                        "WHERE i.InvoiceId = r.InvoiceId AND i.BranchId = ?)");
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, salesReturn.getStatus().toString());
            stmt.setString(2, salesReturn.getReturnReasonCode());
            stmt.setString(3, salesReturn.getNote());
            stmt.setLong(4, salesReturn.getSalesReturnId());
            if (branchScope != null) {
                stmt.setLong(5, branchScope);
            }
            
            int rowsAffected = stmt.executeUpdate();
            return rowsAffected > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }
    
    /**
     * Xóa phiếu trả
     */
    public boolean delete(Long salesReturnId) {
        return delete(salesReturnId, null);
    }

    public boolean delete(Long salesReturnId, Long branchScope) {
        String sql = "DELETE r FROM sales.SalesReturns r WHERE r.SalesReturnId = ?" +
                (branchScope == null ? "" : " AND EXISTS (SELECT 1 FROM sales.Invoices i " +
                        "WHERE i.InvoiceId = r.InvoiceId AND i.BranchId = ?)");
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, salesReturnId);
            if (branchScope != null) {
                stmt.setLong(2, branchScope);
            }
            int rowsAffected = stmt.executeUpdate();
            return rowsAffected > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }
    
    /**
     * Lấy số lượng phiếu trả của một hóa đơn
     */
    public int getCountByInvoiceId(Long invoiceId) {
        return getCountByInvoiceId(invoiceId, null);
    }

    public int getCountByInvoiceId(Long invoiceId, Long branchScope) {
        String sql = "SELECT COUNT(*) as count FROM sales.SalesReturns WHERE InvoiceId = ?";
        if (branchScope != null) {
            sql = "SELECT COUNT(*) as count FROM sales.SalesReturns r " +
                    "JOIN sales.Invoices i ON i.InvoiceId = r.InvoiceId " +
                    "WHERE r.InvoiceId = ? AND i.BranchId = ?";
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
            e.printStackTrace();
        }
        return 0;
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
    
    /**
     * Map dòng ResultSet thành object SalesReturn
     */
    private SalesReturn mapRowToSalesReturn(ResultSet rs) throws SQLException {
        SalesReturn salesReturn = new SalesReturn();
        salesReturn.setSalesReturnId(rs.getLong("SalesReturnId"));
        salesReturn.setReturnCode(rs.getString("ReturnCode"));
        salesReturn.setInvoiceId(rs.getLong("InvoiceId"));
        salesReturn.setCreatedBy(rs.getLong("CreatedBy"));
        
        Timestamp returnDate = rs.getTimestamp("ReturnDate");
        if (returnDate != null) {
            salesReturn.setReturnDate(returnDate.toLocalDateTime());
        }
        
        String status = rs.getString("Status");
        if (status != null) {
            salesReturn.setStatus(SalesReturn.SalesReturnStatus.valueOf(status));
        }
        
        salesReturn.setReturnReasonCode(rs.getString("ReturnReasonCode"));
        salesReturn.setNote(rs.getString("Note"));
        
        return salesReturn;
    }
}
