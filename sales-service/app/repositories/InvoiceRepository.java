package repositories;

import models.Invoice;
import models.Invoice.InvoiceStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import javax.inject.Inject;
import play.db.Database;

/**
 * InvoiceRepository - JDBC Data Access Layer cho Invoice (Hóa đơn)
 * 
 * Database Table: sales.Invoices
 * - InvoiceId BIGINT PK IDENTITY(1,1)
 * - InvoiceCode VARCHAR(30) UNIQUE
 * - BranchId INT (FK → catalog.Branches)
 * - UserId INT (FK → auth.Users)
 * - ShiftId BIGINT (FK → sales.Shifts, nullable)
 * - CustomerId INT (FK → catalog.Customers, nullable)
 * - PrescriptionId BIGINT (FK → sales.Prescriptions, nullable)
 * - InvoiceDate DATETIME2
 * - Status VARCHAR(20): DRAFT, PROCESSING, COMPLETED, CANCELLED
 * - Subtotal, DiscountAmount, TotalAmount DECIMAL(18,2)
 * - PromotionCode and PromotionPercent are snapshots of the applied promotion
 * - PaymentMethod VARCHAR(20): CASH, BANK_TRANSFER, CARD (nullable)
 * - Note NVARCHAR(300) (nullable)
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class InvoiceRepository {
    
    private final Database db;
    
    @Inject
    public InvoiceRepository(Database db) {
        this.db = db;
    }
    
    /**
     * BE-86: Lấy invoice theo idempotency key
     * Used for request deduplication
     */
    public Optional<Invoice> findByIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Optional.empty();
        }
        
        return db.withConnection(conn -> {
            String sql = "SELECT InvoiceId, InvoiceCode, BranchId, UserId, ShiftId, " +
                         "CustomerId, PrescriptionId, InvoiceDate, Status, Subtotal, " +
                         "DiscountAmount, TotalAmount, PromotionCode, PromotionPercent, " +
                         "PaymentMethod, PaymentStatus, AmountPaid, PaidAt, " +
                         "InventoryOperation, IdempotencyKey, Note " +
                         "FROM sales.Invoices WHERE IdempotencyKey = ?";
            
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, idempotencyKey);
                try (var rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapRowToInvoice(rs));
                    }
                }
            }
            return Optional.empty();
        });
    }
    
    /**
     * Lấy invoice theo ID
     */
    public Optional<Invoice> findById(Long invoiceId) {
        return findById(invoiceId, null);
    }

    public Optional<Invoice> findById(Long invoiceId, Long branchScope) {
        return db.withConnection(conn -> {
            String sql = "SELECT InvoiceId, InvoiceCode, BranchId, UserId, ShiftId, " +
                         "CustomerId, PrescriptionId, InvoiceDate, Status, Subtotal, " +
                         "DiscountAmount, TotalAmount, PromotionCode, PromotionPercent, PaymentMethod, " +
                         "PaymentStatus, AmountPaid, PaidAt, InventoryOperation, Note " +
                         "FROM sales.Invoices WHERE InvoiceId = ?" +
                         (branchScope == null ? "" : " AND BranchId = ?");
            
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setLong(1, invoiceId);
                if (branchScope != null) {
                    stmt.setLong(2, branchScope);
                }
                try (var rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapRowToInvoice(rs));
                    }
                }
            }
            return Optional.empty();
        });
    }
    
    /**
     * Lấy invoice theo code (unique)
     */
    public Optional<Invoice> findByCode(String invoiceCode) {
        return findByCode(invoiceCode, null);
    }

    public Optional<Invoice> findByCode(String invoiceCode, Long branchScope) {
        return db.withConnection(conn -> {
            String sql = "SELECT InvoiceId, InvoiceCode, BranchId, UserId, ShiftId, " +
                         "CustomerId, PrescriptionId, InvoiceDate, Status, Subtotal, " +
                         "DiscountAmount, TotalAmount, PromotionCode, PromotionPercent, " +
                         "PaymentMethod, PaymentStatus, AmountPaid, PaidAt, Note " +
                         "FROM sales.Invoices WHERE InvoiceCode = ?" +
                         (branchScope == null ? "" : " AND BranchId = ?");
            
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, invoiceCode);
                if (branchScope != null) {
                    stmt.setLong(2, branchScope);
                }
                try (var rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapRowToInvoice(rs));
                    }
                }
            }
            return Optional.empty();
        });
    }
    
    /**
     * Lấy invoices của customer
     */
    public List<Invoice> findByCustomerId(Long customerId, int page, int pageSize) {
        return findByCustomerId(customerId, page, pageSize, null);
    }

    public List<Invoice> findByCustomerId(Long customerId, int page, int pageSize, Long branchScope) {
        return db.withConnection(conn -> {
            int offset = (page - 1) * pageSize;
            String sql = "SELECT InvoiceId, InvoiceCode, BranchId, UserId, ShiftId, " +
                         "CustomerId, PrescriptionId, InvoiceDate, Status, Subtotal, " +
                         "DiscountAmount, TotalAmount, PromotionCode, PromotionPercent, " +
                         "PaymentMethod, PaymentStatus, AmountPaid, PaidAt, Note " +
                         "FROM sales.Invoices WHERE CustomerId = ?" +
                         (branchScope == null ? "" : " AND BranchId = ?") +
                         " ORDER BY InvoiceDate DESC " +
                         "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
            
            List<Invoice> invoices = new java.util.ArrayList<>();
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setLong(1, customerId);
                int index = 2;
                if (branchScope != null) {
                    stmt.setLong(index++, branchScope);
                }
                stmt.setInt(index++, offset);
                stmt.setInt(index, pageSize);
                try (var rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        invoices.add(mapRowToInvoice(rs));
                    }
                }
            }
            return invoices;
        });
    }
    
    /**
     * Lấy invoices theo status
     */
    public List<Invoice> findByStatus(InvoiceStatus status, int page, int pageSize) {
        return findByStatus(status, page, pageSize, null);
    }

    public List<Invoice> findByStatus(InvoiceStatus status, int page, int pageSize, Long branchScope) {
        return db.withConnection(conn -> {
            int offset = (page - 1) * pageSize;
            String sql = "SELECT InvoiceId, InvoiceCode, BranchId, UserId, ShiftId, " +
                         "CustomerId, PrescriptionId, InvoiceDate, Status, Subtotal, " +
                         "DiscountAmount, TotalAmount, PromotionCode, PromotionPercent, " +
                         "PaymentMethod, PaymentStatus, AmountPaid, PaidAt, Note " +
                         "FROM sales.Invoices WHERE Status = ?" +
                         (branchScope == null ? "" : " AND BranchId = ?") +
                         " ORDER BY InvoiceDate DESC " +
                         "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
            
            List<Invoice> invoices = new java.util.ArrayList<>();
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, status.name());
                int index = 2;
                if (branchScope != null) {
                    stmt.setLong(index++, branchScope);
                }

                stmt.setInt(index++, offset);
                stmt.setInt(index, pageSize);
                try (var rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        invoices.add(mapRowToInvoice(rs));
                    }
                }
            }
            return invoices;
        });
    }

    public List<Invoice> findAll(int page, int pageSize, Long branchScope) {
        return db.withConnection(conn -> {
            int offset = (page - 1) * pageSize;
            String sql = "SELECT InvoiceId, InvoiceCode, BranchId, UserId, ShiftId, " +
                    "CustomerId, PrescriptionId, InvoiceDate, Status, Subtotal, " +
                    "DiscountAmount, TotalAmount, PromotionCode, PromotionPercent, " +
                    "PaymentMethod, PaymentStatus, AmountPaid, PaidAt, Note " +
                    "FROM sales.Invoices" +
                    (branchScope == null ? "" : " WHERE BranchId = ?") +
                    " ORDER BY InvoiceDate DESC " +
                    "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
            List<Invoice> invoices = new java.util.ArrayList<>();
            try (var stmt = conn.prepareStatement(sql)) {
                int index = 1;
                if (branchScope != null) stmt.setLong(index++, branchScope);
                stmt.setInt(index++, offset);
                stmt.setInt(index, pageSize);
                try (var rs = stmt.executeQuery()) {
                    while (rs.next()) invoices.add(mapRowToInvoice(rs));
                }
            }
            return invoices;
        });
    }

    public List<Invoice> findDraftsByUserAndBranch(Long userId, Long branchId) {
        return db.withConnection(conn -> {
            String sql = "SELECT TOP (100) InvoiceId, InvoiceCode, BranchId, UserId, ShiftId, " +
                    "CustomerId, PrescriptionId, InvoiceDate, Status, Subtotal, DiscountAmount, " +
                    "TotalAmount, PromotionCode, PromotionPercent, " +
                    "PaymentMethod, PaymentStatus, AmountPaid, PaidAt, Note " +
                    "FROM sales.Invoices WHERE UserId = ? AND BranchId = ? AND Status = 'DRAFT' " +
                    "ORDER BY InvoiceDate DESC";
            List<Invoice> invoices = new java.util.ArrayList<>();
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setLong(1, userId);
                stmt.setLong(2, branchId);
                try (var rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        invoices.add(mapRowToInvoice(rs));
                    }
                }
            }
            return invoices;
        });
    }
    
    /**
     * Lấy invoices theo chi nhánh và ngày
     */
    public List<Invoice> findByBranchAndDate(Long branchId, LocalDate date) {
        return db.withConnection(conn -> {
            String sql = "SELECT InvoiceId, InvoiceCode, BranchId, UserId, ShiftId, " +
                         "CustomerId, PrescriptionId, InvoiceDate, Status, Subtotal, " +
                         "DiscountAmount, TotalAmount, PromotionCode, PromotionPercent, " +
                         "PaymentMethod, PaymentStatus, AmountPaid, PaidAt, Note " +
                         "FROM sales.Invoices WHERE BranchId = ? AND CAST(InvoiceDate AS DATE) = ? " +
                         "ORDER BY InvoiceDate DESC";
            
            List<Invoice> invoices = new java.util.ArrayList<>();
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setLong(1, branchId);
                stmt.setDate(2, java.sql.Date.valueOf(date));
                try (var rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        invoices.add(mapRowToInvoice(rs));
                    }
                }
            }
            return invoices;
        });
    }
    
    /**
     * Lấy invoices theo user và ngày
     */
    public List<Invoice> findByUserAndDate(Long userId, LocalDate date) {
        return findByUserAndDate(userId, date, null);
    }

    public List<Invoice> findByUserAndDate(Long userId, LocalDate date, Long branchScope) {
        return db.withConnection(conn -> {
            String sql = "SELECT InvoiceId, InvoiceCode, BranchId, UserId, ShiftId, " +
                         "CustomerId, PrescriptionId, InvoiceDate, Status, Subtotal, " +
                         "DiscountAmount, TotalAmount, PromotionCode, PromotionPercent, " +
                         "PaymentMethod, PaymentStatus, AmountPaid, PaidAt, Note " +
                         "FROM sales.Invoices WHERE UserId = ? AND CAST(InvoiceDate AS DATE) = ?" +
                         (branchScope == null ? "" : " AND BranchId = ?") +
                         " ORDER BY InvoiceDate DESC";
            
            List<Invoice> invoices = new java.util.ArrayList<>();
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setLong(1, userId);
                stmt.setDate(2, java.sql.Date.valueOf(date));
                if (branchScope != null) {
                    stmt.setLong(3, branchScope);
                }
                try (var rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        invoices.add(mapRowToInvoice(rs));
                    }
                }
            }
            return invoices;
        });
    }
    
    /**
     * Lấy invoices theo shift
     */
    public List<Invoice> findByShiftId(Long shiftId) {
        return findByShiftId(shiftId, null);
    }

    public List<Invoice> findByShiftId(Long shiftId, Long branchScope) {
        return db.withConnection(conn -> {
            String sql = "SELECT InvoiceId, InvoiceCode, BranchId, UserId, ShiftId, " +
                         "CustomerId, PrescriptionId, InvoiceDate, Status, Subtotal, " +
                         "DiscountAmount, TotalAmount, PromotionCode, PromotionPercent, " +
                         "PaymentMethod, PaymentStatus, AmountPaid, PaidAt, Note " +
                         "FROM sales.Invoices WHERE ShiftId = ?" +
                         (branchScope == null ? "" : " AND BranchId = ?") +
                         " ORDER BY InvoiceDate DESC";
            
            List<Invoice> invoices = new java.util.ArrayList<>();
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setLong(1, shiftId);
                if (branchScope != null) {
                    stmt.setLong(2, branchScope);
                }
                try (var rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        invoices.add(mapRowToInvoice(rs));
                    }
                }
            }
            return invoices;
        });
    }
    
    /**
     * Lấy top users theo revenue trong ngày
     */
    public List<Object[]> getTopUsersByRevenueAndDate(Long branchId, LocalDate date, int limit) {
        return db.withConnection(conn -> {
            String sql = "SELECT TOP (?) i.UserId, SUM(i.TotalAmount) as TotalRevenue " +
                         "FROM sales.Invoices i " +
                         "WHERE i.BranchId = ? AND CAST(i.InvoiceDate AS DATE) = ? " +
                         "AND i.Status = 'COMPLETED' " +
                         "GROUP BY i.UserId " +
                         "ORDER BY TotalRevenue DESC";
            
            List<Object[]> results = new java.util.ArrayList<>();
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, limit);
                stmt.setLong(2, branchId);
                stmt.setDate(3, java.sql.Date.valueOf(date));
                try (var rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        Object[] row = new Object[2];
                        row[0] = rs.getLong("UserId");
                        row[1] = rs.getBigDecimal("TotalRevenue");
                        results.add(row);
                    }
                }
            }
            return results;
        });
    }
    
    /**
     * Tạo invoice mới
     * INSERT và trả về InvoiceId
     * BE-86: Supports idempotency key for request deduplication
     */
    public Long create(Invoice invoice) {
        return db.withConnection(conn -> {
            String sql = "INSERT INTO sales.Invoices " +
                         "(InvoiceCode, BranchId, UserId, ShiftId, CustomerId, PrescriptionId, " +
                         "InvoiceDate, Status, Subtotal, DiscountAmount, TotalAmount, PromotionCode, " +
                         "PromotionPercent, PaymentMethod, IdempotencyKey, Note) " +
                         "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?); " +
                         "SELECT CAST(SCOPE_IDENTITY() AS BIGINT)";
            
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, invoice.getInvoiceCode());
                stmt.setLong(2, invoice.getBranchId());
                stmt.setLong(3, invoice.getUserId());
                
                if (invoice.getShiftId() != null) {
                    stmt.setLong(4, invoice.getShiftId());
                } else {
                    stmt.setNull(4, java.sql.Types.BIGINT);
                }
                
                if (invoice.getCustomerId() != null) {
                    stmt.setLong(5, invoice.getCustomerId());
                } else {
                    stmt.setNull(5, java.sql.Types.BIGINT);
                }
                
                if (invoice.getPrescriptionId() != null) {
                    stmt.setLong(6, invoice.getPrescriptionId());
                } else {
                    stmt.setNull(6, java.sql.Types.BIGINT);
                }
                
                stmt.setObject(7, invoice.getInvoiceDate());
                stmt.setString(8, invoice.getStatus().name());
                stmt.setBigDecimal(9, invoice.getSubtotal());
                stmt.setBigDecimal(10, invoice.getDiscountAmount());
                stmt.setBigDecimal(11, invoice.getTotalAmount());

                if (invoice.getPromotionCode() != null) {
                    stmt.setString(12, invoice.getPromotionCode());
                } else {
                    stmt.setNull(12, java.sql.Types.VARCHAR);
                }
                if (invoice.getPromotionPercent() != null) {
                    stmt.setBigDecimal(13, invoice.getPromotionPercent());
                } else {
                    stmt.setNull(13, java.sql.Types.DECIMAL);
                }
                
                if (invoice.getPaymentMethod() != null) {
                    stmt.setString(14, invoice.getPaymentMethod().name());
                } else {
                    stmt.setNull(14, java.sql.Types.VARCHAR);
                }
                
                // BE-86: Set idempotency key (nullable)
                if (invoice.getIdempotencyKey() != null && !invoice.getIdempotencyKey().isBlank()) {
                    stmt.setString(15, invoice.getIdempotencyKey().trim());
                } else {
                    stmt.setNull(15, java.sql.Types.VARCHAR);
                }
                
                if (invoice.getNote() != null) {
                    stmt.setString(16, invoice.getNote());
                } else {
                    stmt.setNull(16, java.sql.Types.VARCHAR);
                }
                
                try (var rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        Long invoiceId = rs.getLong(1);
                        invoice.setInvoiceId(invoiceId);
                        return invoiceId;
                    }
                }
            }
            throw new RuntimeException("Failed to create Invoice - no generated ID");
        });
    }
    
    /**
     * Cập nhật invoice
     */
    public boolean update(Invoice invoice) {
        return db.withConnection(conn -> {
            String sql = "UPDATE sales.Invoices SET " +
                         "Status = ?, Subtotal = ?, DiscountAmount = ?, TotalAmount = ?, " +
                         "PromotionCode = ?, PromotionPercent = ?, PaymentMethod = ?, Note = ? " +
                         "WHERE InvoiceId = ?";
            
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, invoice.getStatus().name());
                stmt.setBigDecimal(2, invoice.getSubtotal());
                stmt.setBigDecimal(3, invoice.getDiscountAmount());
                stmt.setBigDecimal(4, invoice.getTotalAmount());

                if (invoice.getPromotionCode() != null) {
                    stmt.setString(5, invoice.getPromotionCode());
                } else {
                    stmt.setNull(5, java.sql.Types.VARCHAR);
                }
                if (invoice.getPromotionPercent() != null) {
                    stmt.setBigDecimal(6, invoice.getPromotionPercent());
                } else {
                    stmt.setNull(6, java.sql.Types.DECIMAL);
                }
                
                if (invoice.getPaymentMethod() != null) {
                    stmt.setString(7, invoice.getPaymentMethod().name());
                } else {
                    stmt.setNull(7, java.sql.Types.VARCHAR);
                }
                
                if (invoice.getNote() != null) {
                    stmt.setString(8, invoice.getNote());
                } else {
                    stmt.setNull(8, java.sql.Types.VARCHAR);
                }
                
                stmt.setLong(9, invoice.getInvoiceId());
                
                int rowsAffected = stmt.executeUpdate();
                return rowsAffected > 0;
            }
        });
    }
    
    /**
     * Cancel invoice - set Status = CANCELLED + cancelledBy + cancelledAt + cancelReason
     * Dùng khi hủy hóa đơn
     */
    /**
     * Cancel an invoice by setting status to CANCELLED
     */
    public boolean cancel(Long invoiceId) {
        return cancel(invoiceId, InvoiceStatus.COMPLETED);
    }

    public boolean cancel(Long invoiceId, InvoiceStatus expectedStatus) {
        return cancel(invoiceId, expectedStatus, null);
    }

    public boolean cancel(Long invoiceId, InvoiceStatus expectedStatus, Long branchScope) {
        return db.withConnection(connection -> {
            connection.setAutoCommit(false);
            try {
                long customerId;
                String paymentStatus;
                BigDecimal totalAmount;
                String select = "SELECT CustomerId, PaymentStatus, TotalAmount FROM sales.Invoices " +
                        "WITH (UPDLOCK, HOLDLOCK) WHERE InvoiceId = ?" +
                        (branchScope == null ? "" : " AND BranchId = ?");
                try (var statement = connection.prepareStatement(select)) {
                    statement.setLong(1, invoiceId);
                    if (branchScope != null) statement.setLong(2, branchScope);
                    try (var row = statement.executeQuery()) {
                        if (!row.next()) { connection.rollback(); return false; }
                        customerId = row.getLong("CustomerId");
                        if (row.wasNull()) customerId = 0;
                        paymentStatus = row.getString("PaymentStatus");
                        totalAmount = row.getBigDecimal("TotalAmount");
                    }
                }
                String update = "UPDATE sales.Invoices SET Status = 'CANCELLED' " +
                        "WHERE InvoiceId = ? AND Status = ?" +
                        (branchScope == null ? "" : " AND BranchId = ?");
                try (var statement = connection.prepareStatement(update)) {
                    statement.setLong(1, invoiceId);
                    statement.setString(2, expectedStatus.name());
                    if (branchScope != null) statement.setLong(3, branchScope);
                    if (statement.executeUpdate() != 1) { connection.rollback(); return false; }
                }
                if (expectedStatus == InvoiceStatus.COMPLETED
                        && "PAID".equals(paymentStatus) && customerId > 0) {
                    try (var statement = connection.prepareStatement(
                            "INSERT INTO sales.LoyaltyOutbox " +
                                    "(EventId, EventType, InvoiceId, CustomerId, AmountPaid, RequestId) " +
                                    "VALUES (?, 'CANCEL', ?, ?, ?, ?)")) {
                        String eventId = "C:" + invoiceId;
                        statement.setString(1, eventId);
                        statement.setLong(2, invoiceId);
                        statement.setLong(3, customerId);
                        statement.setBigDecimal(4, totalAmount);
                        statement.setString(5, "loyalty-" + eventId);
                        statement.executeUpdate();
                    }
                }
                connection.commit();
                return true;
            } catch (Exception e) {
                connection.rollback();
                if (e instanceof RuntimeException runtimeException) throw runtimeException;
                throw new IllegalStateException("Could not cancel invoice and queue loyalty reversal", e);
            } finally {
                connection.setAutoCommit(true);
            }
        });
    }

    public boolean beginProcessing(Long invoiceId) {
        return beginProcessing(invoiceId, null, null);
    }

    public boolean beginProcessing(Long invoiceId, Long branchScope) {
        return beginProcessing(invoiceId, branchScope, null);
    }

    public boolean beginProcessing(
            Long invoiceId, Long branchScope, Invoice.PaymentMethod paymentMethod) {
        return db.withConnection(conn -> {
            String sql = "UPDATE sales.Invoices SET Status = 'PROCESSING', " +
                    "InventoryOperation = 'DEDUCT', InventoryLastAttemptAt = NULL, " +
                    "InventoryAttemptCount = 0, InventoryLastError = NULL, " +
                    "PaymentMethod = COALESCE(?, PaymentMethod) " +
                    "WHERE InvoiceId = ? AND Status = 'DRAFT'" +
                    (branchScope == null ? "" : " AND BranchId = ?");
            try (var stmt = conn.prepareStatement(sql)) {
                if (paymentMethod == null) stmt.setNull(1, java.sql.Types.VARCHAR);
                else stmt.setString(1, paymentMethod.name());
                stmt.setLong(2, invoiceId);
                if (branchScope != null) stmt.setLong(3, branchScope);
                return stmt.executeUpdate() > 0;
            }
        });
    }

    public boolean markInventoryAttempt(Long invoiceId) {
        return db.withConnection(connection -> {
            try (var statement = connection.prepareStatement(
                    "UPDATE sales.Invoices SET InventoryAttemptCount = InventoryAttemptCount + 1, " +
                            "InventoryLastAttemptAt = SYSUTCDATETIME() " +
                            "WHERE InvoiceId = ? AND Status = 'PROCESSING' AND InventoryLastAttemptAt IS NULL")) {
                statement.setLong(1, invoiceId);
                return statement.executeUpdate() == 1;
            }
        });
    }

    public boolean claimInventoryAttempt(Long invoiceId, int staleSeconds, int maxAttempts) {
        return db.withConnection(connection -> {
            try (var statement = connection.prepareStatement(
                    "UPDATE sales.Invoices SET InventoryAttemptCount = InventoryAttemptCount + 1, " +
                            "InventoryLastAttemptAt = SYSUTCDATETIME() " +
                            "WHERE InvoiceId = ? AND Status = 'PROCESSING' AND InventoryAttemptCount < ? " +
                            "AND (InventoryLastAttemptAt IS NULL OR InventoryLastAttemptAt < " +
                            "DATEADD(SECOND, -?, SYSUTCDATETIME()))")) {
                statement.setLong(1, invoiceId);
                statement.setInt(2, maxAttempts);
                statement.setInt(3, staleSeconds);
                return statement.executeUpdate() == 1;
            }
        });
    }

    public boolean markInventoryError(Long invoiceId, String error) {
        return db.withConnection(connection -> {
            String safeError = error == null ? "Inventory operation failed" : error;
            if (safeError.length() > 1000) safeError = safeError.substring(0, 1000);
            try (var statement = connection.prepareStatement(
                    "UPDATE sales.Invoices SET InventoryLastError = ? WHERE InvoiceId = ? AND Status = 'PROCESSING'")) {
                statement.setString(1, safeError);
                statement.setLong(2, invoiceId);
                return statement.executeUpdate() == 1;
            }
        });
    }

    public boolean markInventoryRestorePending(Long invoiceId, String error) {
        return db.withConnection(connection -> {
            String safeError = error == null ? "Inventory restore pending" : error;
            if (safeError.length() > 1000) safeError = safeError.substring(0, 1000);
            try (var statement = connection.prepareStatement(
                    "UPDATE sales.Invoices SET InventoryOperation = 'RESTORE', InventoryLastError = ?, " +
                            "InventoryLastAttemptAt = SYSUTCDATETIME() WHERE InvoiceId = ? AND Status = 'PROCESSING'")) {
                statement.setString(1, safeError);
                statement.setLong(2, invoiceId);
                return statement.executeUpdate() == 1;
            }
        });
    }

    public List<Invoice> findStaleProcessing(int limit, int staleSeconds, int maxAttempts) {
        return db.withConnection(connection -> {
            List<Invoice> invoices = new java.util.ArrayList<>();
            String sql = "SELECT TOP (?) InvoiceId, BranchId, UserId, Status, InventoryOperation, InventoryAttemptCount " +
                    "FROM sales.Invoices WHERE Status = 'PROCESSING' AND InventoryAttemptCount < ? " +
                    "AND (InventoryLastAttemptAt IS NULL OR InventoryLastAttemptAt < " +
                    "DATEADD(SECOND, -?, SYSUTCDATETIME())) ORDER BY COALESCE(InventoryLastAttemptAt, InvoiceDate)";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setInt(1, limit);
                statement.setInt(2, maxAttempts);
                statement.setInt(3, staleSeconds);
                try (var rows = statement.executeQuery()) {
                    while (rows.next()) {
                        Invoice invoice = new Invoice();
                        invoice.setInvoiceId(rows.getLong("InvoiceId"));
                        invoice.setBranchId(rows.getLong("BranchId"));
                        invoice.setUserId(rows.getLong("UserId"));
                        invoice.setStatus(InvoiceStatus.valueOf(rows.getString("Status")));
                        invoice.setInventoryOperation(rows.getString("InventoryOperation"));
                        invoice.setInventoryAttemptCount(rows.getInt("InventoryAttemptCount"));
                        invoices.add(invoice);
                    }
                }
            }
            return invoices;
        });
    }

    public boolean completeProcessing(Long invoiceId) {
        return completeProcessing(invoiceId, null);
    }

    public boolean completeProcessing(Long invoiceId, Long branchScope) {
        return completeProcessing(invoiceId, branchScope, null);
    }

    public boolean completeProcessing(
            Long invoiceId, Long branchScope, Invoice.PaymentMethod paymentMethod) {
        return db.withConnection(conn -> {
            conn.setAutoCommit(false);
            try {
                String sql = "UPDATE i SET Status = 'COMPLETED', " +
                        "PaymentMethod = COALESCE(i.PaymentMethod, ?), " +
                        "Subtotal = totals.Subtotal, " +
                        "DiscountAmount = CASE WHEN i.PromotionPercent IS NULL THEN 0 " +
                        "ELSE ROUND(totals.Subtotal * i.PromotionPercent / 100.0, 2) END, " +
                        "TotalAmount = totals.Subtotal - CASE WHEN i.PromotionPercent IS NULL THEN 0 " +
                        "ELSE ROUND(totals.Subtotal * i.PromotionPercent / 100.0, 2) END " +
                        "FROM sales.Invoices i CROSS APPLY (SELECT COALESCE(SUM(d.LineTotal), 0) AS Subtotal " +
                        "FROM sales.InvoiceDetails d WHERE d.InvoiceId = i.InvoiceId) totals " +
                        "WHERE i.InvoiceId = ? AND i.Status = 'PROCESSING'" +
                        (branchScope == null ? "" : " AND i.BranchId = ?");
                int updated;
                try (var stmt = conn.prepareStatement(sql)) {
                    if (paymentMethod == null) stmt.setNull(1, java.sql.Types.VARCHAR);
                    else stmt.setString(1, paymentMethod.name());
                    stmt.setLong(2, invoiceId);
                    if (branchScope != null) stmt.setLong(3, branchScope);
                    updated = stmt.executeUpdate();
                }
                if (updated > 0) enqueueLoyaltyEarnIfEligible(conn, invoiceId);
                conn.commit();
                return updated > 0;
            } catch (Exception e) {
                conn.rollback();
                if (e instanceof RuntimeException runtimeException) throw runtimeException;
                throw new IllegalStateException("Could not complete invoice stock processing", e);
            } finally {
                conn.setAutoCommit(true);
            }
        });
    }

    public PaymentConfirmation confirmPayment(
            Long invoiceId, Long branchScope, BigDecimal amountPaid, Invoice.PaymentMethod paymentMethod) {
        if (invoiceId == null || invoiceId <= 0 || amountPaid == null || amountPaid.signum() < 0
                || paymentMethod == null) {
            throw new IllegalArgumentException("Invoice, non-negative amountPaid, and paymentMethod are required");
        }
        return db.withConnection(conn -> {
            conn.setAutoCommit(false);
            try {
                String query = "SELECT Status, PaymentStatus, PaymentMethod, TotalAmount FROM sales.Invoices " +
                        "WITH (UPDLOCK, HOLDLOCK) WHERE InvoiceId = ?" +
                        (branchScope == null ? "" : " AND BranchId = ?");
                String status;
                String paymentStatus;
                String existingMethod;
                BigDecimal total;
                try (var stmt = conn.prepareStatement(query)) {
                    stmt.setLong(1, invoiceId);
                    if (branchScope != null) stmt.setLong(2, branchScope);
                    try (var row = stmt.executeQuery()) {
                        if (!row.next()) throw new IllegalArgumentException("Invoice not found in the selected branch");
                        status = row.getString("Status");
                        paymentStatus = row.getString("PaymentStatus");
                        existingMethod = row.getString("PaymentMethod");
                        total = row.getBigDecimal("TotalAmount");
                    }
                }
                if (!"PROCESSING".equals(status) && !"COMPLETED".equals(status)) {
                    throw new IllegalArgumentException("Payment can only be confirmed while stock is processing or completed");
                }
                if (total == null || amountPaid.compareTo(total) != 0) {
                    throw new IllegalArgumentException("amountPaid must equal the final invoice total after discounts");
                }
                if (existingMethod != null && !existingMethod.equals(paymentMethod.name())) {
                    throw new IllegalArgumentException("paymentMethod does not match the invoice payment method");
                }
                if ("PAID".equals(paymentStatus)) {
                    try (var stmt = conn.prepareStatement(
                            "SELECT AmountPaid, PaymentMethod FROM sales.Invoices WHERE InvoiceId = ?")) {
                        stmt.setLong(1, invoiceId);
                        try (var row = stmt.executeQuery()) {
                            row.next();
                            BigDecimal priorAmount = row.getBigDecimal("AmountPaid");
                            String priorMethod = row.getString("PaymentMethod");
                            if (priorAmount.compareTo(amountPaid) != 0 || !paymentMethod.name().equals(priorMethod)) {
                                throw new IllegalArgumentException("Invoice payment was already confirmed with different values");
                            }
                        }
                    }
                    conn.commit();
                    return new PaymentConfirmation(invoiceId, amountPaid, paymentMethod, true);
                }

                try (var stmt = conn.prepareStatement(
                        "UPDATE sales.Invoices SET PaymentStatus = 'PAID', AmountPaid = ?, " +
                                "PaidAt = SYSUTCDATETIME(), PaymentMethod = ? WHERE InvoiceId = ? " +
                                "AND PaymentStatus = 'PENDING' AND Status IN ('PROCESSING','COMPLETED')" +
                                (branchScope == null ? "" : " AND BranchId = ?"))) {
                    stmt.setBigDecimal(1, amountPaid);
                    stmt.setString(2, paymentMethod.name());
                    stmt.setLong(3, invoiceId);
                    if (branchScope != null) stmt.setLong(4, branchScope);
                    if (stmt.executeUpdate() != 1) {
                        throw new IllegalStateException("Invoice payment state changed concurrently");
                    }
                }
                if ("COMPLETED".equals(status)) enqueueLoyaltyEarnIfEligible(conn, invoiceId);
                conn.commit();
                return new PaymentConfirmation(invoiceId, amountPaid, paymentMethod, false);
            } catch (Exception e) {
                conn.rollback();
                if (e instanceof RuntimeException runtimeException) throw runtimeException;
                throw new IllegalStateException("Could not confirm invoice payment", e);
            } finally {
                conn.setAutoCommit(true);
            }
        });
    }

    private void enqueueLoyaltyEarnIfEligible(java.sql.Connection conn, Long invoiceId) throws java.sql.SQLException {
        String sql = "SELECT CustomerId, AmountPaid FROM sales.Invoices WHERE InvoiceId = ? " +
                "AND Status = 'COMPLETED' AND PaymentStatus = 'PAID' AND CustomerId IS NOT NULL " +
                "AND AmountPaid IS NOT NULL AND AmountPaid >= 0 AND AmountPaid = TotalAmount";
        Long customerId = null;
        BigDecimal amountPaid = null;
        try (var stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, invoiceId);
            try (var row = stmt.executeQuery()) {
                if (row.next()) {
                    customerId = row.getLong("CustomerId");
                    amountPaid = row.getBigDecimal("AmountPaid");
                }
            }
        }
        if (customerId == null) return;
        try (var stmt = conn.prepareStatement(
                "IF NOT EXISTS (SELECT 1 FROM sales.LoyaltyOutbox WHERE EventId = ?) " +
                        "INSERT INTO sales.LoyaltyOutbox (EventId, EventType, InvoiceId, CustomerId, AmountPaid, RequestId) " +
                        "VALUES (?, 'EARN', ?, ?, ?, ?)")) {
            String eventId = "E:" + invoiceId;
            stmt.setString(1, eventId);
            stmt.setString(2, eventId);
            stmt.setLong(3, invoiceId);
            stmt.setLong(4, customerId);
            stmt.setBigDecimal(5, amountPaid);
            stmt.setString(6, "loyalty-" + eventId);
            stmt.executeUpdate();
        }
    }

    public static final class PaymentConfirmation {
        public final long invoiceId;
        public final BigDecimal amountPaid;
        public final Invoice.PaymentMethod paymentMethod;
        public final boolean replayed;

        public PaymentConfirmation(long invoiceId, BigDecimal amountPaid,
                                   Invoice.PaymentMethod paymentMethod, boolean replayed) {
            this.invoiceId = invoiceId;
            this.amountPaid = amountPaid;
            this.paymentMethod = paymentMethod;
            this.replayed = replayed;
        }
    }

    public boolean returnToDraft(Long invoiceId) {
        return returnToDraft(invoiceId, null);
    }

    public boolean returnToDraft(Long invoiceId, Long branchScope) {
        return db.withConnection(conn -> {
            String sql = "UPDATE sales.Invoices SET Status = 'DRAFT' " +
                    "WHERE InvoiceId = ? AND Status = 'PROCESSING'" +
                    (branchScope == null ? "" : " AND BranchId = ?");
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setLong(1, invoiceId);
                if (branchScope != null) {
                    stmt.setLong(2, branchScope);
                }
                return stmt.executeUpdate() > 0;
            }
        });
    }

    public boolean applyPromotion(Long invoiceId, Long branchScope, String code,
                                  java.math.BigDecimal percent) {
        return db.withConnection(conn -> {
            String sql = "UPDATE i SET PromotionCode = ?, PromotionPercent = ?, " +
                    "Subtotal = totals.Subtotal, " +
                    "DiscountAmount = ROUND(totals.Subtotal * ? / 100.0, 2), " +
                    "TotalAmount = totals.Subtotal - ROUND(totals.Subtotal * ? / 100.0, 2) " +
                    "FROM sales.Invoices i " +
                    "CROSS APPLY (SELECT COALESCE(SUM(d.LineTotal), 0) AS Subtotal " +
                    "FROM sales.InvoiceDetails d WHERE d.InvoiceId = i.InvoiceId) totals " +
                    "WHERE i.InvoiceId = ? AND i.Status = 'DRAFT'" +
                    (branchScope == null ? "" : " AND i.BranchId = ?");
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, code);
                stmt.setBigDecimal(2, percent);
                stmt.setBigDecimal(3, percent);
                stmt.setBigDecimal(4, percent);
                stmt.setLong(5, invoiceId);
                if (branchScope != null) {
                    stmt.setLong(6, branchScope);
                }
                return stmt.executeUpdate() > 0;
            }
        });
    }

    public boolean recalculateDraftAmounts(Long invoiceId, Long branchScope) {
        return db.withConnection(conn -> {
            String sql = "UPDATE i SET Subtotal = totals.Subtotal, " +
                    "DiscountAmount = CASE WHEN i.PromotionPercent IS NULL THEN 0 " +
                    "ELSE ROUND(totals.Subtotal * i.PromotionPercent / 100.0, 2) END, " +
                    "TotalAmount = totals.Subtotal - CASE WHEN i.PromotionPercent IS NULL THEN 0 " +
                    "ELSE ROUND(totals.Subtotal * i.PromotionPercent / 100.0, 2) END " +
                    "FROM sales.Invoices i " +
                    "CROSS APPLY (SELECT COALESCE(SUM(d.LineTotal), 0) AS Subtotal " +
                    "FROM sales.InvoiceDetails d WHERE d.InvoiceId = i.InvoiceId) totals " +
                    "WHERE i.InvoiceId = ? AND i.Status = 'DRAFT'" +
                    (branchScope == null ? "" : " AND i.BranchId = ?");
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setLong(1, invoiceId);
                if (branchScope != null) {
                    stmt.setLong(2, branchScope);
                }
                return stmt.executeUpdate() > 0;
            }
        });
    }
    
    /**
     * Map ResultSet row to Invoice object
     */
    private boolean hasColumn(java.sql.ResultSet rs, String columnName) throws java.sql.SQLException {
        java.sql.ResultSetMetaData metadata = rs.getMetaData();
        for (int i = 1; i <= metadata.getColumnCount(); i++) {
            if (columnName.equalsIgnoreCase(metadata.getColumnLabel(i))) return true;
        }
        return false;
    }

    private Invoice mapRowToInvoice(java.sql.ResultSet rs) throws java.sql.SQLException {
        Invoice invoice = new Invoice();
        invoice.setInvoiceId(rs.getLong("InvoiceId"));
        invoice.setInvoiceCode(rs.getString("InvoiceCode"));
        invoice.setBranchId(rs.getLong("BranchId"));
        invoice.setUserId(rs.getLong("UserId"));
        
        if (rs.getObject("ShiftId") != null) {
            invoice.setShiftId(rs.getLong("ShiftId"));
        }
        
        if (rs.getObject("CustomerId") != null) {
            invoice.setCustomerId(rs.getLong("CustomerId"));
        }
        
        if (rs.getObject("PrescriptionId") != null) {
            invoice.setPrescriptionId(rs.getLong("PrescriptionId"));
        }
        
        invoice.setInvoiceDate(rs.getObject("InvoiceDate", java.time.LocalDateTime.class));
        invoice.setStatus(Invoice.InvoiceStatus.valueOf(rs.getString("Status")));
        invoice.setSubtotal(rs.getBigDecimal("Subtotal"));
        invoice.setDiscountAmount(rs.getBigDecimal("DiscountAmount"));
        invoice.setTotalAmount(rs.getBigDecimal("TotalAmount"));
        invoice.setPromotionCode(rs.getString("PromotionCode"));
        invoice.setPromotionPercent(rs.getBigDecimal("PromotionPercent"));
        if (hasColumn(rs, "InventoryOperation")) {
            invoice.setInventoryOperation(rs.getString("InventoryOperation"));
        }
        if (hasColumn(rs, "InventoryAttemptCount")) {
            invoice.setInventoryAttemptCount(rs.getInt("InventoryAttemptCount"));
        }
        if (hasColumn(rs, "PaymentStatus")) {
            String paymentStatus = rs.getString("PaymentStatus");
            if (paymentStatus != null) invoice.setPaymentStatus(Invoice.PaymentStatus.valueOf(paymentStatus));
            invoice.setAmountPaid(rs.getBigDecimal("AmountPaid"));
            java.sql.Timestamp paidAt = rs.getTimestamp("PaidAt");
            if (paidAt != null) invoice.setPaidAt(paidAt.toLocalDateTime());
        }

        String paymentMethod = rs.getString("PaymentMethod");
        if (!rs.wasNull() && paymentMethod != null) {
            invoice.setPaymentMethod(Invoice.PaymentMethod.valueOf(paymentMethod));
        }
        
        invoice.setNote(rs.getString("Note"));
        
        return invoice;
    }
}
