package repositories;

import models.SalesReturn;
import models.SalesReturnDetail;
import play.db.Database;

import javax.inject.Inject;
import java.sql.*;
import java.math.BigDecimal;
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

    public List<SalesReturn> findAll(Long branchScope) {
        String sql = "SELECT r.* FROM sales.SalesReturns r " +
                "JOIN sales.Invoices i ON i.InvoiceId = r.InvoiceId " +
                "WHERE 1=1" + (branchScope == null ? "" : " AND i.BranchId = ?") +
                " ORDER BY r.ReturnDate DESC";
        List<SalesReturn> returns = new ArrayList<>();
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            if (branchScope != null) stmt.setLong(1, branchScope);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) returns.add(mapRowToSalesReturn(rs));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access sales returns", e);
        }
        return returns;
    }
    
    /**
     * Thêm phiếu trả mới
     */
    public Long create(SalesReturn salesReturn) {
        if (salesReturn.getDetails() == null || salesReturn.getDetails().isEmpty()) {
            throw new IllegalArgumentException("At least one return detail is required");
        }
        String sql = "INSERT INTO sales.SalesReturns " +
                "(ReturnCode, InvoiceId, CreatedBy, ReturnDate, Reason, Status, ReturnReasonCode, Note) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, salesReturn.getReturnCode());
                    statement.setLong(2, salesReturn.getInvoiceId());
                    statement.setLong(3, salesReturn.getCreatedBy());
                    statement.setTimestamp(4, Timestamp.valueOf(salesReturn.getReturnDate()));
                    statement.setString(5, salesReturn.getNote() == null || salesReturn.getNote().isBlank()
                            ? "Customer return" : salesReturn.getNote());
                    statement.setString(6, salesReturn.getStatus().name());
                    statement.setString(7, salesReturn.getReturnReasonCode());
                    statement.setString(8, salesReturn.getNote());
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new IllegalStateException("Sales return ID was not generated");
                        salesReturn.setSalesReturnId(keys.getLong(1));
                    }
                }
                insertReturnDetails(connection, salesReturn.getSalesReturnId(), salesReturn.getInvoiceId(),
                        salesReturn.getDetails());
                connection.commit();
                return salesReturn.getSalesReturnId();
            } catch (Exception e) {
                connection.rollback();
                if (e instanceof RuntimeException runtimeException) throw runtimeException;
                throw new IllegalStateException("Could not create sales return", e);
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not create sales return", e);
        }
    }

    private void insertReturnDetails(Connection connection, long returnId, long invoiceId,
                                     List<SalesReturnDetail> details) throws SQLException {
        java.util.Set<Long> seenLots = new java.util.HashSet<>();
        BigDecimal requestedRefundTotal = BigDecimal.ZERO;
        String sourceSql = "SELECT il.QuantityBase AS SoldLotQty, d.QuantityBase AS LineQty, d.LineTotal, " +
                "COALESCE(i.PromotionPercent, 0) AS PromotionPercent, i.TotalAmount, " +
                "COALESCE((SELECT SUM(rd.QuantityBase) FROM sales.SalesReturnDetails rd " +
                "JOIN sales.SalesReturns r ON r.SalesReturnId = rd.SalesReturnId " +
                "WHERE rd.InvoiceDetailLotId = il.InvoiceDetailLotId AND r.Status IN ('DRAFT','APPROVED') " +
                "AND r.SalesReturnId <> ?), 0) AS ReturnedQty, " +
                "COALESCE((SELECT SUM(rd.RefundAmount) FROM sales.SalesReturnDetails rd " +
                "JOIN sales.SalesReturns r ON r.SalesReturnId = rd.SalesReturnId " +
                "JOIN sales.InvoiceDetailLots otherLot ON otherLot.InvoiceDetailLotId = rd.InvoiceDetailLotId " +
                "JOIN sales.InvoiceDetails otherDetail ON otherDetail.InvoiceDetailId = otherLot.InvoiceDetailId " +
                "WHERE otherDetail.InvoiceId = ? AND r.Status IN ('DRAFT','APPROVED') " +
                "AND r.SalesReturnId <> ?), 0) AS InvoiceRefunded " +
                "FROM sales.InvoiceDetailLots il WITH (UPDLOCK, HOLDLOCK) " +
                "JOIN sales.InvoiceDetails d ON d.InvoiceDetailId = il.InvoiceDetailId " +
                "JOIN sales.Invoices i WITH (UPDLOCK, HOLDLOCK) ON i.InvoiceId = d.InvoiceId " +
                "WHERE il.InvoiceDetailLotId = ? AND d.InvoiceId = ? AND i.Status = 'COMPLETED'";
        String insertSql = "INSERT INTO sales.SalesReturnDetails " +
                "(SalesReturnId, InvoiceDetailLotId, QuantityBase, RefundAmount) VALUES (?, ?, ?, ?)";
        try (PreparedStatement source = connection.prepareStatement(sourceSql);
             PreparedStatement insert = connection.prepareStatement(insertSql)) {
            for (SalesReturnDetail detail : details) {
                if (detail.getInvoiceDetailLotId() == null || detail.getInvoiceDetailLotId() <= 0
                        || detail.getQuantityBase() == null || detail.getQuantityBase().signum() <= 0
                        || !seenLots.add(detail.getInvoiceDetailLotId())) {
                    throw new IllegalArgumentException("Each return line must have a unique invoiceDetailLotId and positive quantityBase");
                }
                source.setLong(1, returnId);
                source.setLong(2, invoiceId);
                source.setLong(3, returnId);
                source.setLong(4, detail.getInvoiceDetailLotId());
                source.setLong(5, invoiceId);
                BigDecimal soldQty;
                BigDecimal lineQty;
                BigDecimal lineTotal;
                BigDecimal promotionPercent;
                BigDecimal totalAmount;
                BigDecimal returnedQty;
                BigDecimal invoiceRefunded;
                try (ResultSet row = source.executeQuery()) {
                    if (!row.next()) throw new IllegalArgumentException("Return line is not part of a completed invoice");
                    soldQty = row.getBigDecimal("SoldLotQty");
                    lineQty = row.getBigDecimal("LineQty");
                    lineTotal = row.getBigDecimal("LineTotal");
                    promotionPercent = row.getBigDecimal("PromotionPercent");
                    totalAmount = row.getBigDecimal("TotalAmount");
                    returnedQty = row.getBigDecimal("ReturnedQty");
                    invoiceRefunded = row.getBigDecimal("InvoiceRefunded");
                }
                if (returnedQty.add(detail.getQuantityBase()).compareTo(soldQty) > 0) {
                    throw new IllegalArgumentException("Returned quantity exceeds the quantity sold from this lot");
                }
                BigDecimal promoFactor = BigDecimal.ONE.subtract(
                        promotionPercent.divide(BigDecimal.valueOf(100), 8, java.math.RoundingMode.HALF_UP));
                BigDecimal refund = lineTotal.divide(lineQty, 8, java.math.RoundingMode.HALF_UP)
                        .multiply(detail.getQuantityBase()).multiply(promoFactor)
                        .setScale(2, java.math.RoundingMode.HALF_UP);
                if (invoiceRefunded.add(requestedRefundTotal).add(refund).compareTo(totalAmount) > 0) {
                    throw new IllegalArgumentException("Total refunds cannot exceed the paid invoice amount");
                }
                requestedRefundTotal = requestedRefundTotal.add(refund);
                detail.setSalesReturnId(returnId);
                detail.setRefundAmount(refund);
                insert.setLong(1, returnId);
                insert.setLong(2, detail.getInvoiceDetailLotId());
                insert.setBigDecimal(3, detail.getQuantityBase());
                insert.setBigDecimal(4, refund);
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }
    
    /**
     * Cập nhật phiếu trả
     */
    public boolean update(SalesReturn salesReturn) {
        return update(salesReturn, null);
    }

    public SalesReturn approveWithLoyaltyReversal(Long salesReturnId, Long branchScope) {
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long invoiceId;
                try (PreparedStatement query = connection.prepareStatement(
                        "SELECT InvoiceId FROM sales.SalesReturns WHERE SalesReturnId = ?")) {
                    query.setLong(1, salesReturnId);
                    try (ResultSet row = query.executeQuery()) {
                        if (!row.next()) throw new IllegalArgumentException("SalesReturn not found: " + salesReturnId);
                        invoiceId = row.getLong("InvoiceId");
                    }
                }
                long customerId;
                BigDecimal totalAmount;
                String paymentStatus;
                String invoiceStatus;
                try (PreparedStatement query = connection.prepareStatement(
                        "SELECT CustomerId, TotalAmount, PaymentStatus, Status FROM sales.Invoices " +
                                "WITH (UPDLOCK, HOLDLOCK) WHERE InvoiceId = ?" +
                                (branchScope == null ? "" : " AND BranchId = ?"))) {
                    query.setLong(1, invoiceId);
                    if (branchScope != null) query.setLong(2, branchScope);
                    try (ResultSet row = query.executeQuery()) {
                        if (!row.next()) throw new IllegalArgumentException("Invoice not found in the selected branch");
                        customerId = row.getLong("CustomerId");
                        if (row.wasNull()) customerId = 0;
                        totalAmount = row.getBigDecimal("TotalAmount");
                        paymentStatus = row.getString("PaymentStatus");
                        invoiceStatus = row.getString("Status");
                    }
                }
                if (!"COMPLETED".equals(invoiceStatus) || !"PAID".equals(paymentStatus)) {
                    throw new IllegalStateException("Returns can only be approved for paid, completed invoices");
                }
                try (PreparedStatement query = connection.prepareStatement(
                        "SELECT InvoiceId, Status FROM sales.SalesReturns WITH (UPDLOCK, HOLDLOCK) " +
                                "WHERE SalesReturnId = ?")) {
                    query.setLong(1, salesReturnId);
                    try (ResultSet row = query.executeQuery()) {
                        if (!row.next() || row.getLong("InvoiceId") != invoiceId) {
                            throw new IllegalArgumentException("SalesReturn not found: " + salesReturnId);
                        }
                        if (!"DRAFT".equals(row.getString("Status"))) {
                            throw new IllegalStateException("SalesReturn is not in DRAFT status");
                        }
                    }
                }
                BigDecimal refundAmount;
                try (PreparedStatement query = connection.prepareStatement(
                        "SELECT COALESCE(SUM(RefundAmount), 0) FROM sales.SalesReturnDetails WHERE SalesReturnId = ?")) {
                    query.setLong(1, salesReturnId);
                    try (ResultSet row = query.executeQuery()) { row.next(); refundAmount = row.getBigDecimal(1); }
                }
                if (refundAmount == null || refundAmount.signum() < 0 || totalAmount == null) {
                    throw new IllegalStateException("Return refund total is invalid");
                }
                try (PreparedStatement update = connection.prepareStatement(
                        "UPDATE sales.SalesReturns SET Status = 'APPROVED' WHERE SalesReturnId = ? AND Status = 'DRAFT'")) {
                    update.setLong(1, salesReturnId);
                    if (update.executeUpdate() != 1) throw new IllegalStateException("SalesReturn changed concurrently");
                }
                if (customerId > 0 && refundAmount.signum() > 0) {
                    insertOutboxEvent(connection, "R:" + salesReturnId, "RETURN", invoiceId,
                            customerId, refundAmount);
                }
                connection.commit();
                return findById(salesReturnId, branchScope)
                        .orElseThrow(() -> new IllegalStateException("Approved SalesReturn could not be reloaded"));
            } catch (Exception e) {
                connection.rollback();
                if (e instanceof RuntimeException runtimeException) throw runtimeException;
                throw new IllegalStateException("Could not approve sales return", e);
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not approve sales return", e);
        }
    }

    private void insertOutboxEvent(Connection connection, String eventId, String eventType,
                                   long invoiceId, long customerId, BigDecimal amount) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO sales.LoyaltyOutbox (EventId, EventType, InvoiceId, CustomerId, AmountPaid, RequestId) " +
                        "VALUES (?, ?, ?, ?, ?, ?)")) {
            insert.setString(1, eventId);
            insert.setString(2, eventType);
            insert.setLong(3, invoiceId);
            insert.setLong(4, customerId);
            insert.setBigDecimal(5, amount);
            insert.setString(6, "loyalty-" + eventId);
            insert.executeUpdate();
        }
    }

    public List<SalesReturnDetail> findDetailsByReturnId(long salesReturnId) {
        String sql = "SELECT SalesReturnDetailId, SalesReturnId, InvoiceDetailLotId, QuantityBase, RefundAmount " +
                "FROM sales.SalesReturnDetails WHERE SalesReturnId = ? ORDER BY SalesReturnDetailId";
        List<SalesReturnDetail> details = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, salesReturnId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    SalesReturnDetail detail = new SalesReturnDetail();
                    detail.setSalesReturnDetailId(rows.getLong("SalesReturnDetailId"));
                    detail.setSalesReturnId(rows.getLong("SalesReturnId"));
                    detail.setInvoiceDetailLotId(rows.getLong("InvoiceDetailLotId"));
                    detail.setQuantityBase(rows.getBigDecimal("QuantityBase"));
                    detail.setRefundAmount(rows.getBigDecimal("RefundAmount"));
                    details.add(detail);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load sales return details", e);
        }
        return details;
    }

    public boolean update(SalesReturn salesReturn, Long branchScope) {
        String persistedStatus = salesReturn.getStatus() == SalesReturn.SalesReturnStatus.CANCELLED
                ? "CANCELLED" : salesReturn.getStatus().name();
        String sql = "UPDATE r SET " +
                "Status = ?, ReturnReasonCode = ?, Note = ? " +
                "FROM sales.SalesReturns r WHERE r.SalesReturnId = ? AND r.Status = 'DRAFT'" +
                (branchScope == null ? "" : " AND EXISTS (SELECT 1 FROM sales.Invoices i " +
                        "WHERE i.InvoiceId = r.InvoiceId AND i.BranchId = ?)");
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, persistedStatus);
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

    public boolean transitionStatus(Long salesReturnId,
                                    SalesReturn.SalesReturnStatus status,
                                    SalesReturn.SalesReturnStatus expectedStatus,
                                    Long branchScope) {
        String sql = "UPDATE r SET Status=? FROM sales.SalesReturns r " +
                "WHERE r.SalesReturnId=? AND r.Status=?"
                + (branchScope == null ? "" : " AND EXISTS (SELECT 1 FROM sales.Invoices i " +
                        "WHERE i.InvoiceId=r.InvoiceId AND i.BranchId=?)");
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, status.name());
            stmt.setLong(2, salesReturnId);
            stmt.setString(3, expectedStatus.name());
            if (branchScope != null) stmt.setLong(4, branchScope);
            return stmt.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to transition sales return", e);
        }
    }
    
    /**
     * Xóa phiếu trả
     */
    public boolean delete(Long salesReturnId) {
        return delete(salesReturnId, null);
    }

    public boolean delete(Long salesReturnId, Long branchScope) {
        String scope = branchScope == null ? "" : " AND EXISTS (SELECT 1 FROM sales.Invoices i " +
                "WHERE i.InvoiceId = r.InvoiceId AND i.BranchId = ?)";
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement details = connection.prepareStatement(
                        "DELETE d FROM sales.SalesReturnDetails d WHERE d.SalesReturnId = ? " +
                                "AND EXISTS (SELECT 1 FROM sales.SalesReturns r WHERE r.SalesReturnId = d.SalesReturnId " +
                                "AND r.Status = 'DRAFT'" +
                                (branchScope == null ? "" : " AND EXISTS (SELECT 1 FROM sales.Invoices i " +
                                        "WHERE i.InvoiceId = r.InvoiceId AND i.BranchId = ?)") + ")")) {
                    details.setLong(1, salesReturnId);
                    if (branchScope != null) details.setLong(2, branchScope);
                    details.executeUpdate();
                }
                try (PreparedStatement header = connection.prepareStatement(
                        "DELETE r FROM sales.SalesReturns r WHERE r.SalesReturnId = ? AND r.Status = 'DRAFT'" + scope)) {
                    header.setLong(1, salesReturnId);
                    if (branchScope != null) header.setLong(2, branchScope);
                    boolean deleted = header.executeUpdate() == 1;
                    connection.commit();
                    return deleted;
                }
            } catch (Exception e) {
                connection.rollback();
                if (e instanceof RuntimeException runtimeException) throw runtimeException;
                throw new IllegalStateException("Could not delete sales return", e);
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not delete sales return", e);
        }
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

    public boolean invoiceHasConfirmedPayment(Long invoiceId, Long branchScope) {
        String sql = "SELECT 1 FROM sales.Invoices WHERE InvoiceId = ? AND PaymentStatus = 'PAID'" +
                (branchScope == null ? "" : " AND BranchId = ?");
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, invoiceId);
            if (branchScope != null) stmt.setLong(2, branchScope);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to check payment state for invoice " + invoiceId, e);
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
