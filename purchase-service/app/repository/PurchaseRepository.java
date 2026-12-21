package repository;

import clients.InventoryClient;
import models.internal.*;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Singleton
public class PurchaseRepository {
    private final Database database;
    private final InventoryClient inventoryClient;

    @Inject
    public PurchaseRepository(Database database, InventoryClient inventoryClient) {
        this.database = database;
        this.inventoryClient = inventoryClient;
    }

    public boolean supplierExists(int supplierId) throws SQLException {
        return exists("SELECT 1 FROM catalog.Suppliers WHERE SupplierId=? AND IsActive=1", supplierId);
    }

    public boolean branchExists(int branchId) throws SQLException {
        return exists("SELECT 1 FROM catalog.Branches WHERE BranchId=? AND IsActive=1", branchId);
    }

    public boolean userExists(int userId) throws SQLException {
        return exists("SELECT 1 FROM auth.Users WHERE UserId=? AND IsActive=1", userId);
    }

    public boolean drugExists(int drugId) throws SQLException {
        return exists("SELECT 1 FROM catalog.Drugs WHERE DrugId=? AND IsActive=1", drugId);
    }

    public List<LowStockSuggestionRow> getLowStockSuggestions(int branchId) throws SQLException {
        String sql = "SELECT s.BranchId, s.DrugId, d.DrugName, s.MinimumStock, " +
                "COALESCE(SUM(sb.QuantityBase), 0) AS AvailableQuantity " +
                "FROM catalog.BranchDrugSettings s " +
                "JOIN catalog.Drugs d ON d.DrugId = s.DrugId AND d.IsActive = 1 " +
                "LEFT JOIN inventory.DrugLots l ON l.BranchId = s.BranchId " +
                "AND l.DrugId = s.DrugId AND l.IsBlocked = 0 " +
                "AND l.ExpiryDate >= CAST(GETDATE() AS DATE) " +
                "LEFT JOIN inventory.StockByLot sb ON sb.LotId = l.LotId " +
                "WHERE s.BranchId = ? " +
                "GROUP BY s.BranchId, s.DrugId, d.DrugName, s.MinimumStock " +
                "HAVING COALESCE(SUM(sb.QuantityBase), 0) < s.MinimumStock " +
                "ORDER BY d.DrugName, s.DrugId";
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, branchId);
            try (ResultSet rs = ps.executeQuery()) {
                List<LowStockSuggestionRow> rows = new ArrayList<>();
                while (rs.next()) {
                    LowStockSuggestionRow row = new LowStockSuggestionRow();
                    row.branchId = rs.getInt("BranchId");
                    row.drugId = rs.getInt("DrugId");
                    row.drugName = rs.getString("DrugName");
                    row.minimumStock = rs.getBigDecimal("MinimumStock");
                    row.availableQuantity = rs.getBigDecimal("AvailableQuantity");
                    rows.add(row);
                }
                return rows;
            }
        }
    }

    private boolean exists(String sql, int id) throws SQLException {
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public long createPurchaseOrder(String code, int supplierId, int branchId, int createdBy,
                                    Timestamp orderDate, String note, List<OrderDetail> details) throws SQLException {
        Connection c = database.getConnection();
        try {
            c.setAutoCommit(false);
            long orderId;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO purchase.PurchaseOrders(OrderCode,SupplierId,BranchId,CreatedBy,OrderDate,Status,Note) " +
                    "VALUES(?,?,?,?,?, 'DRAFT',?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, code);
                ps.setInt(2, supplierId);
                ps.setInt(3, branchId);
                ps.setInt(4, createdBy);
                ps.setTimestamp(5, orderDate);
                ps.setString(6, note);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (!rs.next()) throw new SQLException("Cannot create purchase order");
                    orderId = rs.getLong(1);
                }
            }
            for (OrderDetail d : details) {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO purchase.PurchaseOrderDetails(PurchaseOrderId,DrugId,QuantityBase,ExpectedUnitCost) VALUES(?,?,?,?)")) {
                    ps.setLong(1, orderId);
                    ps.setInt(2, d.drugId);
                    ps.setBigDecimal(3, d.quantity);
                    ps.setBigDecimal(4, d.unitCost);
                    ps.executeUpdate();
                }
            }
            c.commit();
            return orderId;
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.close();
        }
    }

    public List<PurchaseRow> listPurchaseOrders(
            String keyword, Integer supplierId, String status, Integer branchScope) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT o.PurchaseOrderId,o.OrderCode,o.SupplierId,o.BranchId,o.CreatedBy,o.OrderDate,o.Status,o.Note " +
                "FROM purchase.PurchaseOrders o WHERE 1=1");
        if (keyword != null && !keyword.isBlank()) sql.append(" AND o.OrderCode LIKE ?");
        if (supplierId != null) sql.append(" AND o.SupplierId=?");
        if (status != null && !status.isBlank()) sql.append(" AND o.Status=?");
        if (branchScope != null) sql.append(" AND o.BranchId=?");
        sql.append(" ORDER BY o.PurchaseOrderId DESC");
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (keyword != null && !keyword.isBlank()) ps.setString(i++, "%" + keyword + "%");
            if (supplierId != null) ps.setInt(i++, supplierId);
            if (status != null && !status.isBlank()) ps.setString(i++, status);
            if (branchScope != null) ps.setInt(i++, branchScope);
            List<PurchaseRow> rows = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(PurchaseRow.from(rs));
            }
            return rows;
        }
    }

    public PurchaseRow getPurchaseOrder(long id) throws SQLException {
        return getPurchaseOrder(id, null);
    }

    public PurchaseRow getPurchaseOrder(long id, Integer branchScope) throws SQLException {
        String sql = "SELECT PurchaseOrderId,OrderCode,SupplierId,BranchId,CreatedBy,OrderDate,Status,Note " +
                "FROM purchase.PurchaseOrders WHERE PurchaseOrderId=?" +
                (branchScope == null ? "" : " AND BranchId=?");
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            if (branchScope != null) ps.setInt(2, branchScope);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? PurchaseRow.from(rs) : null;
            }
        }
    }

    public List<DetailRow> getPurchaseOrderDetails(long id) throws SQLException {
        return queryDetails("SELECT PurchaseOrderDetailId,PurchaseOrderId,DrugId,QuantityBase,ExpectedUnitCost " +
                "FROM purchase.PurchaseOrderDetails WHERE PurchaseOrderId=? ORDER BY PurchaseOrderDetailId", id);
    }

    public long addPurchaseOrderDetail(long orderId, OrderDetail detail) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO purchase.PurchaseOrderDetails(PurchaseOrderId,DrugId,QuantityBase,ExpectedUnitCost) " +
                     "VALUES(?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, orderId);
            ps.setInt(2, detail.drugId);
            ps.setBigDecimal(3, detail.quantity);
            ps.setBigDecimal(4, detail.unitCost);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) throw new SQLException("Cannot create purchase order detail");
                return rs.getLong(1);
            }
        }
    }

    public boolean updatePurchaseOrderDetail(long orderId, long detailId, OrderDetail detail) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE purchase.PurchaseOrderDetails SET DrugId=?,QuantityBase=?,ExpectedUnitCost=? " +
                     "WHERE PurchaseOrderId=? AND PurchaseOrderDetailId=?")) {
            ps.setInt(1, detail.drugId);
            ps.setBigDecimal(2, detail.quantity);
            ps.setBigDecimal(3, detail.unitCost);
            ps.setLong(4, orderId);
            ps.setLong(5, detailId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean deletePurchaseOrderDetail(long orderId, long detailId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "DELETE FROM purchase.PurchaseOrderDetails WHERE PurchaseOrderId=? AND PurchaseOrderDetailId=?")) {
            ps.setLong(1, orderId);
            ps.setLong(2, detailId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updatePurchaseOrder(long id, Integer supplierId, Timestamp orderDate,
                                       boolean noteProvided, String note, String status, String expectedStatus) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE purchase.PurchaseOrders SET SupplierId=COALESCE(?,SupplierId)," +
                     "OrderDate=COALESCE(?,OrderDate),Note=CASE WHEN ?=1 THEN ? ELSE Note END," +
                     "Status=COALESCE(?,Status) WHERE PurchaseOrderId=? AND Status=?")) {
            if (supplierId == null) ps.setNull(1, Types.INTEGER); else ps.setInt(1, supplierId);
            if (orderDate == null) ps.setNull(2, Types.TIMESTAMP); else ps.setTimestamp(2, orderDate);
            ps.setBoolean(3, noteProvided);
            ps.setString(4, note);
            if (status == null) ps.setNull(5, Types.VARCHAR); else ps.setString(5, status);
            ps.setLong(6, id);
            ps.setString(7, expectedStatus);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean cancelPurchaseOrder(long id) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE purchase.PurchaseOrders SET Status='CANCELLED' WHERE PurchaseOrderId=? AND Status='DRAFT'")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    public long createReceipt(String code, Long purchaseOrderId, int supplierId, int branchId, int createdBy,
                              Timestamp receiptDate, String note, List<ReceiptDetail> details) throws SQLException {
        Connection c = database.getConnection();
        try {
            c.setAutoCommit(false);
            BigDecimal total = details.stream().map(d -> d.quantity.multiply(d.unitCost))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            long receiptId;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO purchase.PurchaseReceipts(ReceiptCode,PurchaseOrderId,SupplierId,BranchId,CreatedBy,ReceiptDate,Status,TotalAmount,Note) " +
                    "VALUES(?,?,?,?,?,?, 'DRAFT',?,?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, code);
                if (purchaseOrderId == null) ps.setNull(2, Types.BIGINT); else ps.setLong(2, purchaseOrderId);
                ps.setInt(3, supplierId);
                ps.setInt(4, branchId);
                ps.setInt(5, createdBy);
                ps.setTimestamp(6, receiptDate);
                ps.setBigDecimal(7, total);
                ps.setString(8, note);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (!rs.next()) throw new SQLException("Cannot create purchase receipt");
                    receiptId = rs.getLong(1);
                }
            }
            insertReceiptDetails(c, receiptId, details);
            c.commit();
            return receiptId;
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.close();
        }
    }

    private void insertReceiptDetails(Connection c, long receiptId, List<ReceiptDetail> details) throws SQLException {
        for (ReceiptDetail d : details) {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO purchase.PurchaseReceiptDetails(PurchaseReceiptId,DrugId,LotNumber,ExpiryDate,ManufactureDate,QuantityBase,UnitCostBase) " +
                    "VALUES(?,?,?,?,?,?,?)")) {
                ps.setLong(1, receiptId);
                ps.setInt(2, d.drugId);
                ps.setString(3, d.lotNumber);
                ps.setDate(4, Date.valueOf(d.expiryDate));
                if (d.manufactureDate == null) ps.setNull(5, Types.DATE); else ps.setDate(5, Date.valueOf(d.manufactureDate));
                ps.setBigDecimal(6, d.quantity);
                ps.setBigDecimal(7, d.unitCost);
                ps.executeUpdate();
            }
        }
    }

    public ReceiptRow getReceipt(long id) throws SQLException {
        return getReceipt(id, null);
    }

    public ReceiptRow getReceipt(long id, Integer branchScope) throws SQLException {
        String sql = "SELECT PurchaseReceiptId,ReceiptCode,PurchaseOrderId,SupplierId,BranchId,CreatedBy,ApprovedBy,ReceiptDate,Status,TotalAmount,Note " +
                "FROM purchase.PurchaseReceipts WHERE PurchaseReceiptId=?" +
                (branchScope == null ? "" : " AND BranchId=?");
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            if (branchScope != null) ps.setInt(2, branchScope);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? ReceiptRow.from(rs) : null;
            }
        }
    }

    public List<ReceiptRow> searchReceipts(
            Timestamp fromDate, Timestamp toDate, Integer supplierId, String status, Integer branchScope)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT PurchaseReceiptId,ReceiptCode,PurchaseOrderId,SupplierId,BranchId,CreatedBy,ApprovedBy,ReceiptDate,Status,TotalAmount,Note " +
                "FROM purchase.PurchaseReceipts WHERE 1=1");
        if (fromDate != null) sql.append(" AND ReceiptDate>=?");
        if (toDate != null) sql.append(" AND ReceiptDate<=?");
        if (supplierId != null) sql.append(" AND SupplierId=?");
        if (status != null && !status.isBlank()) sql.append(" AND Status=?");
        if (branchScope != null) sql.append(" AND BranchId=?");
        sql.append(" ORDER BY ReceiptDate DESC, PurchaseReceiptId DESC");
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (fromDate != null) ps.setTimestamp(i++, fromDate);
            if (toDate != null) ps.setTimestamp(i++, toDate);
            if (supplierId != null) ps.setInt(i++, supplierId);
            if (status != null && !status.isBlank()) ps.setString(i++, status);
            if (branchScope != null) ps.setInt(i++, branchScope);
            List<ReceiptRow> rows = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(ReceiptRow.from(rs));
            }
            return rows;
        }
    }

    public List<ReceiptDetailRow> getReceiptDetails(long receiptId) throws SQLException {
        return queryReceiptDetails(receiptId);
    }

    private List<ReceiptDetailRow> queryReceiptDetails(long receiptId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT PurchaseReceiptDetailId,PurchaseReceiptId,DrugId,LotNumber,ExpiryDate,ManufactureDate,QuantityBase,UnitCostBase " +
                     "FROM purchase.PurchaseReceiptDetails WHERE PurchaseReceiptId=? ORDER BY PurchaseReceiptDetailId")) {
            ps.setLong(1, receiptId);
            List<ReceiptDetailRow> rows = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(ReceiptDetailRow.from(rs));
            }
            return rows;
        }
    }

    public boolean receiptInEditableStatus(long receiptId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT Status FROM purchase.PurchaseReceipts WHERE PurchaseReceiptId=?")) {
            ps.setLong(1, receiptId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return false;
                String status = rs.getString(1);
                return "DRAFT".equals(status) || "SUBMITTED".equals(status);
            }
        }
    }

    public long addReceiptDetail(long receiptId, ReceiptDetail d) throws SQLException {
        Connection c = database.getConnection();
        try {
            c.setAutoCommit(false);
            long detailId;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO purchase.PurchaseReceiptDetails(PurchaseReceiptId,DrugId,LotNumber,ExpiryDate,ManufactureDate,QuantityBase,UnitCostBase) " +
                    "VALUES(?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, receiptId);
                ps.setInt(2, d.drugId);
                ps.setString(3, d.lotNumber);
                ps.setDate(4, Date.valueOf(d.expiryDate));
                if (d.manufactureDate == null) ps.setNull(5, Types.DATE); else ps.setDate(5, Date.valueOf(d.manufactureDate));
                ps.setBigDecimal(6, d.quantity);
                ps.setBigDecimal(7, d.unitCost);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (!rs.next()) throw new SQLException("Cannot create receipt detail");
                    detailId = rs.getLong(1);
                }
            }
            recalculateReceiptTotal(c, receiptId);
            c.commit();
            return detailId;
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.close();
        }
    }

    public boolean updateReceipt(long id, Long purchaseOrderId, Integer supplierId,
                                 Timestamp receiptDate, String note) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE purchase.PurchaseReceipts SET PurchaseOrderId=COALESCE(?,PurchaseOrderId)," +
                     "SupplierId=COALESCE(?,SupplierId)," +
                     "ReceiptDate=COALESCE(?,ReceiptDate),Note=? WHERE PurchaseReceiptId=?")) {
            if (purchaseOrderId == null) ps.setNull(1, Types.BIGINT); else ps.setLong(1, purchaseOrderId);
            if (supplierId == null) ps.setNull(2, Types.INTEGER); else ps.setInt(2, supplierId);
            if (receiptDate == null) ps.setNull(3, Types.TIMESTAMP); else ps.setTimestamp(3, receiptDate);
            ps.setString(4, note);
            ps.setLong(5, id);
            return ps.executeUpdate() > 0;
        }

    }

    public boolean deleteReceipt(long id) throws SQLException {
        try (Connection c = database.getConnection()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement details = c.prepareStatement(
                        "DELETE FROM purchase.PurchaseReceiptDetails WHERE PurchaseReceiptId=?")) {
                    details.setLong(1, id);
                    details.executeUpdate();
                }
                try (PreparedStatement header = c.prepareStatement(
                        "DELETE FROM purchase.PurchaseReceipts WHERE PurchaseReceiptId=? AND Status='DRAFT'")) {
                    header.setLong(1, id);
                    boolean deleted = header.executeUpdate() == 1;
                    c.commit();
                    return deleted;
                }
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    public boolean updateReceiptDetail(long detailId, ReceiptDetail d) throws SQLException {
        Connection c = database.getConnection();
        try {
            c.setAutoCommit(false);
            long receiptId;
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE purchase.PurchaseReceiptDetails SET DrugId=?,LotNumber=?,ExpiryDate=?,ManufactureDate=?,QuantityBase=?,UnitCostBase=? " +
                    "OUTPUT INSERTED.PurchaseReceiptId WHERE PurchaseReceiptDetailId=?")) {
                ps.setInt(1, d.drugId);
                ps.setString(2, d.lotNumber);
                ps.setDate(3, Date.valueOf(d.expiryDate));
                if (d.manufactureDate == null) ps.setNull(4, Types.DATE); else ps.setDate(4, Date.valueOf(d.manufactureDate));
                ps.setBigDecimal(5, d.quantity);
                ps.setBigDecimal(6, d.unitCost);
                ps.setLong(7, detailId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        c.rollback();
                        return false;
                    }
                    receiptId = rs.getLong(1);
                }
            }
            recalculateReceiptTotal(c, receiptId);
            c.commit();
            return true;
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.close();
        }
    }

    public boolean deleteReceiptDetail(long detailId) throws SQLException {
        Connection c = database.getConnection();
        try {
            c.setAutoCommit(false);
            long receiptId;
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM purchase.PurchaseReceiptDetails OUTPUT DELETED.PurchaseReceiptId WHERE PurchaseReceiptDetailId=?")) {
                ps.setLong(1, detailId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        c.rollback();
                        return false;
                    }
                    receiptId = rs.getLong(1);
                }
            }
            recalculateReceiptTotal(c, receiptId);
            c.commit();
            return true;
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.close();
        }
    }

    public boolean getReceiptDetailOwnership(long receiptId, long detailId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT 1 FROM purchase.PurchaseReceiptDetails WHERE PurchaseReceiptId=? AND PurchaseReceiptDetailId=?")) {
            ps.setLong(1, receiptId);
            ps.setLong(2, detailId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public String getReceiptStatus(long receiptId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT Status FROM purchase.PurchaseReceipts WHERE PurchaseReceiptId=?")) {
            ps.setLong(1, receiptId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    public boolean transitionReceipt(long receiptId, String newStatus, Integer approvedBy) throws SQLException {
        Connection c = database.getConnection();
        try {
            c.setAutoCommit(false);
            String current;
            try (PreparedStatement ps = c.prepareStatement("SELECT Status FROM purchase.PurchaseReceipts WITH (UPDLOCK,ROWLOCK) WHERE PurchaseReceiptId=?")) {
                ps.setLong(1, receiptId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return false;
                    current = rs.getString(1);
                }
            }
            boolean valid = ("DRAFT".equals(current) && "SUBMITTED".equals(newStatus))
                    || ("DRAFT".equals(current) && "CANCELLED".equals(newStatus))
                    || ("SUBMITTED".equals(current) && "APPROVED".equals(newStatus))
                    || ("SUBMITTED".equals(current) && "CANCELLED".equals(newStatus));
            if (!valid) throw new IllegalArgumentException("Invalid receipt status transition: " + current + " -> " + newStatus);
            if ("APPROVED".equals(newStatus)) {
                approveInventoryAndReceipt(c, receiptId, approvedBy);
            } else {
                try (PreparedStatement ps = c.prepareStatement("UPDATE purchase.PurchaseReceipts SET Status=? WHERE PurchaseReceiptId=?")) {
                    ps.setString(1, newStatus);
                    ps.setLong(2, receiptId);
                    ps.executeUpdate();
                }
            }
            c.commit();
            return true;
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.close();
        }
    }

    /**
     * Approve receipt và gọi Inventory Service qua REST API (không còn truy cập inventory schema trực tiếp).
     * 
     * FIX: SOA Architecture Violation - Cross-service Database Access
     * Before: Purchase Service ghi trực tiếp vào inventory.DrugLots, inventory.StockByLot, inventory.StockLedger
     * After: Gọi Inventory Service qua REST API /internal/v1/inventory/receipts
     */
    private void approveInventoryAndReceipt(Connection c, long receiptId, Integer approvedBy) throws SQLException {
        int branchId;
        int createdBy;
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT BranchId,CreatedBy FROM purchase.PurchaseReceipts WHERE PurchaseReceiptId=?")) {
            ps.setLong(1, receiptId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                branchId = rs.getInt("BranchId");
                createdBy = rs.getInt("CreatedBy");
            }
        }
        int actor = approvedBy != null ? approvedBy : createdBy;
        
        // Collect receipt items
        List<PurchaseReceiptItem> items = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT PurchaseReceiptDetailId,DrugId,LotNumber,ExpiryDate,ManufactureDate,QuantityBase,UnitCostBase " +
                "FROM purchase.PurchaseReceiptDetails WHERE PurchaseReceiptId=?")) {
            ps.setLong(1, receiptId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long detailId = rs.getLong("PurchaseReceiptDetailId");
                    int drugId = rs.getInt("DrugId");
                    String lotNumber = rs.getString("LotNumber");
                    Date expiry = rs.getDate("ExpiryDate");
                    Date manufacture = rs.getDate("ManufactureDate");
                    BigDecimal quantity = rs.getBigDecimal("QuantityBase");
                    BigDecimal cost = rs.getBigDecimal("UnitCostBase");
                    
                    String expiryStr = expiry.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE);
                    String manufactureStr = manufacture != null 
                            ? manufacture.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE) 
                            : null;
                    
                    items.add(new PurchaseReceiptItem(detailId, drugId, lotNumber, 
                                                     manufactureStr, expiryStr, quantity, cost));
                }
            }
        }
        
        // Call Inventory Service via REST API
        String idempotencyKey = "receipt-" + receiptId + "-" + UUID.randomUUID().toString();
        PurchaseReceiptRequest request = new PurchaseReceiptRequest(
            idempotencyKey, receiptId, branchId, actor, "PURCHASE_IN", items, 
            "Approved purchase receipt"
        );
        
        try {
            PurchaseReceiptResponse response = inventoryClient.receiveGoods(request);
            if (!response.isSuccess()) {
                throw new SQLException("Inventory Service failed: " + response.getError());
            }
        } catch (Exception e) {
            throw new SQLException("Failed to call Inventory Service: " + e.getMessage(), e);
        }
        
        // Update receipt status in purchase schema (THIS is our responsibility)
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE purchase.PurchaseReceipts SET Status='APPROVED',ApprovedBy=? WHERE PurchaseReceiptId=?")) {
            ps.setInt(1, actor);
            ps.setLong(2, receiptId);
            ps.executeUpdate();
        }
    }

    private void recalculateReceiptTotal(Connection c, long receiptId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE purchase.PurchaseReceipts SET TotalAmount=(" +
                "SELECT SUM(QuantityBase*UnitCostBase) FROM purchase.PurchaseReceiptDetails WHERE PurchaseReceiptId=?" +
                ") WHERE PurchaseReceiptId=?")) {
            ps.setLong(1, receiptId);
            ps.setLong(2, receiptId);
            ps.executeUpdate();
        }
    }

    public long createSupplierReturn(String code, int supplierId, int branchId, int createdBy, Timestamp returnDate,
                                     String reason, List<ReturnDetail> details) throws SQLException {
        Connection c = database.getConnection();
        try {
            c.setAutoCommit(false);
            long returnId;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO purchase.SupplierReturns(ReturnCode,SupplierId,BranchId,CreatedBy,ReturnDate,Status,Reason) " +
                    "VALUES(?,?,?,?,?, 'DRAFT',?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, code);
                ps.setInt(2, supplierId);
                ps.setInt(3, branchId);
                ps.setInt(4, createdBy);
                ps.setTimestamp(5, returnDate);
                ps.setString(6, reason);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (!rs.next()) throw new SQLException("Cannot create supplier return");
                    returnId = rs.getLong(1);
                }
            }
            for (ReturnDetail d : details) {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO purchase.SupplierReturnDetails(SupplierReturnId,LotId,QuantityBase,UnitCostBase) VALUES(?,?,?,?)")) {
                    ps.setLong(1, returnId);
                    ps.setLong(2, d.lotId);
                    ps.setBigDecimal(3, d.quantity);
                    ps.setBigDecimal(4, d.unitCost);
                    ps.executeUpdate();
                }
            }
            c.commit();
            return returnId;
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.close();
        }
    }

    public ReturnRow getSupplierReturn(long id) throws SQLException {
        return getSupplierReturn(id, null);
    }

    public ReturnRow getSupplierReturn(long id, Integer branchScope) throws SQLException {
        String sql = "SELECT SupplierReturnId,ReturnCode,SupplierId,BranchId,CreatedBy,ReturnDate,Status,Reason " +
                "FROM purchase.SupplierReturns WHERE SupplierReturnId=?" +
                (branchScope == null ? "" : " AND BranchId=?");
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            if (branchScope != null) ps.setInt(2, branchScope);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? ReturnRow.from(rs) : null;
            }
        }
    }

    public List<ReturnRow> listSupplierReturns(
            Integer supplierId, String status, Integer branchScope) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT SupplierReturnId,ReturnCode,SupplierId,BranchId,CreatedBy,ReturnDate,Status,Reason " +
                "FROM purchase.SupplierReturns WHERE 1=1");
        if (supplierId != null) sql.append(" AND SupplierId=?");
        if (status != null && !status.isBlank()) sql.append(" AND Status=?");
        if (branchScope != null) sql.append(" AND BranchId=?");
        sql.append(" ORDER BY SupplierReturnId DESC");
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (supplierId != null) ps.setInt(i++, supplierId);
            if (status != null && !status.isBlank()) ps.setString(i++, status);
            if (branchScope != null) ps.setInt(i++, branchScope);
            List<ReturnRow> rows = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(ReturnRow.from(rs));
            }
            return rows;
        }
    }

    public List<ReturnDetailRow> getSupplierReturnDetails(long returnId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT SupplierReturnDetailId,SupplierReturnId,LotId,QuantityBase,UnitCostBase " +
                     "FROM purchase.SupplierReturnDetails WHERE SupplierReturnId=? ORDER BY SupplierReturnDetailId")) {
            ps.setLong(1, returnId);
            List<ReturnDetailRow> rows = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(ReturnDetailRow.from(rs));
            }
            return rows;
        }
    }

    /**
     * Confirm supplier return và gọi Inventory Service qua REST API.
     * 
     * FIX: SOA Architecture Violation - Cross-service Database Access
     * Before: Purchase Service ghi trực tiếp vào inventory.StockByLot, inventory.StockLedger
     * After: Gọi Inventory Service qua REST API /internal/v1/inventory/supplier-returns
     */
    public boolean confirmSupplierReturn(long returnId, int createdBy) throws SQLException {
        Connection c = database.getConnection();
        try {
            c.setAutoCommit(false);
            String status;
            int branchId;
            String reason;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT Status,BranchId,Reason FROM purchase.SupplierReturns WITH (UPDLOCK,ROWLOCK) WHERE SupplierReturnId=?")) {
                ps.setLong(1, returnId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return false;
                    status = rs.getString("Status");
                    branchId = rs.getInt("BranchId");
                    reason = rs.getString("Reason");
                }
            }
            if (!"DRAFT".equals(status)) {
                throw new IllegalArgumentException("Only DRAFT supplier return can be confirmed");
            }
            
            // Collect return items
            List<SupplierReturnItem> items = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT d.LotId,d.QuantityBase,d.UnitCostBase,l.DrugId " +
                    "FROM purchase.SupplierReturnDetails d JOIN inventory.DrugLots l ON l.LotId=d.LotId " +
                    "WHERE d.SupplierReturnId=?")) {
                ps.setLong(1, returnId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        long lotId = rs.getLong("LotId");
                        int drugId = rs.getInt("DrugId");
                        BigDecimal quantity = rs.getBigDecimal("QuantityBase");
                        BigDecimal cost = rs.getBigDecimal("UnitCostBase");
                        
                        items.add(new SupplierReturnItem(lotId, drugId, quantity, cost));
                    }
                }
            }
            
            // Call Inventory Service via REST API
            String idempotencyKey = "supplier-return-" + returnId + "-" + UUID.randomUUID().toString();
            SupplierReturnRequest request = new SupplierReturnRequest(
                idempotencyKey, returnId, branchId, createdBy, items, reason
            );
            
            try {
                SupplierReturnResponse response = inventoryClient.returnToSupplier(request);
                if (!response.isSuccess()) {
                    throw new SQLException("Inventory Service failed: " + response.getError());
                }
            } catch (Exception e) {
                throw new SQLException("Failed to call Inventory Service: " + e.getMessage(), e);
            }
            
            // Update supplier return status in purchase schema (THIS is our responsibility)
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE purchase.SupplierReturns SET Status='APPROVED' WHERE SupplierReturnId=?")) {
                ps.setLong(1, returnId);
                ps.executeUpdate();
            }
            c.commit();
            return true;
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.close();
        }
    }

    public boolean cancelSupplierReturn(long returnId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE purchase.SupplierReturns SET Status='CANCELLED' WHERE SupplierReturnId=? AND Status='DRAFT'")) {
            ps.setLong(1, returnId);
            return ps.executeUpdate() > 0;
        }

    }

    public boolean transitionSupplierReturn(long returnId, String status) throws SQLException {
        String expected = "SHIPPED".equals(status) ? "APPROVED" : "SHIPPED";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE purchase.SupplierReturns SET Status=? WHERE SupplierReturnId=? AND Status=?")) {
            ps.setString(1, status);
            ps.setLong(2, returnId);
            ps.setString(3, expected);
            return ps.executeUpdate() == 1;
        }
    }

    public long createSupplierPayment(String code, int supplierId, Integer branchId, int paidBy, Timestamp paymentDate,
                                      BigDecimal amount, String method, String note) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO purchase.SupplierPayments(PaymentCode,SupplierId,BranchId,PaidBy,PaymentDate,Amount,PaymentMethod,Note) " +
                     "VALUES(?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, code);
            ps.setInt(2, supplierId);
            if (branchId == null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, branchId);
            ps.setInt(4, paidBy);
            ps.setTimestamp(5, paymentDate);
            ps.setBigDecimal(6, amount);
            ps.setString(7, method);
            ps.setString(8, note);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    public PaymentRow getSupplierPayment(long id) throws SQLException {
        return getSupplierPayment(id, null);
    }

    public PaymentRow getSupplierPayment(long id, Integer branchScope) throws SQLException {
        String sql = "SELECT SupplierPaymentId,PaymentCode,SupplierId,BranchId,PaidBy,PaymentDate,Amount,PaymentMethod,Status,Note " +
                "FROM purchase.SupplierPayments WHERE SupplierPaymentId=?" +
                (branchScope == null ? "" : " AND BranchId=?");
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            if (branchScope != null) ps.setInt(2, branchScope);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? PaymentRow.from(rs) : null;
            }
        }
    }

    public List<PaymentRow> listSupplierPayments(Integer supplierId, Integer branchScope) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT SupplierPaymentId,PaymentCode,SupplierId,BranchId,PaidBy,PaymentDate,Amount,PaymentMethod,Status,Note " +
                        "FROM purchase.SupplierPayments WHERE 1=1");
        if (supplierId != null) sql.append(" AND SupplierId=?");
        if (branchScope != null) sql.append(" AND BranchId=?");
        sql.append(" ORDER BY PaymentDate DESC,SupplierPaymentId DESC");
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (supplierId != null) ps.setInt(i++, supplierId);
            if (branchScope != null) ps.setInt(i++, branchScope);
            List<PaymentRow> rows = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(PaymentRow.from(rs));
            }

            return rows;
        }
    }

    public boolean transitionSupplierPayment(long paymentId, String status) throws SQLException {
        String expected = "APPROVED".equals(status) ? "DRAFT"
                : ("PAID".equals(status) ? "APPROVED" : null);
        String sql = expected == null
                ? "UPDATE purchase.SupplierPayments SET Status=? " +
                        "WHERE SupplierPaymentId=? AND Status IN ('DRAFT','APPROVED')"
                : "UPDATE purchase.SupplierPayments SET Status=? " +
                        "WHERE SupplierPaymentId=? AND Status=?";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setLong(2, paymentId);
            if (expected != null) ps.setString(3, expected);
            return ps.executeUpdate() == 1;
        }
    }

    public BigDecimal getSupplierDebt(int supplierId, Integer branchScope) throws SQLException {
        String receiptBranch = branchScope == null ? "" : " AND BranchId=?";
        String paymentBranch = branchScope == null ? "" : " AND BranchId=?";
        String returnBranch = branchScope == null ? "" : " AND r.BranchId=?";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "DECLARE @approved DECIMAL(18,2); " +
                     "SELECT @approved=COALESCE(SUM(TotalAmount),0) FROM purchase.PurchaseReceipts " +
                     "WHERE SupplierId=? AND Status='APPROVED'" + receiptBranch + "; " +
                     "SELECT @approved " +
                     "- COALESCE((SELECT SUM(Amount) FROM purchase.SupplierPayments " +
                     "WHERE SupplierId=? AND Status='PAID'" + paymentBranch + "),0) " +
                     "- COALESCE((SELECT SUM(d.QuantityBase*d.UnitCostBase) FROM purchase.SupplierReturns r " +
                     "JOIN purchase.SupplierReturnDetails d ON d.SupplierReturnId=r.SupplierReturnId " +
                     "WHERE r.SupplierId=? AND r.Status='APPROVED'" + returnBranch + "),0) AS Debt")) {
            int i = 1;
            ps.setInt(i++, supplierId);
            if (branchScope != null) ps.setInt(i++, branchScope);
            ps.setInt(i++, supplierId);
            if (branchScope != null) ps.setInt(i++, branchScope);
            ps.setInt(i++, supplierId);
            if (branchScope != null) ps.setInt(i, branchScope);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal("Debt");
            }
        }
    }

    public boolean lotBelongsToSupplier(long lotId, int supplierId, int branchId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT 1 FROM inventory.DrugLots l " +
                     "JOIN purchase.PurchaseReceiptDetails rd ON rd.PurchaseReceiptDetailId=l.PurchaseReceiptDetailId " +
                     "JOIN purchase.PurchaseReceipts r ON r.PurchaseReceiptId=rd.PurchaseReceiptId " +
                     "WHERE l.LotId=? AND r.SupplierId=? AND l.BranchId=? AND r.Status='APPROVED'")) {
            ps.setLong(1, lotId);
            ps.setInt(2, supplierId);
            ps.setInt(3, branchId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean lotExists(long lotId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT 1 FROM inventory.DrugLots WHERE LotId=?")) {
            ps.setLong(1, lotId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public PurchaseRow getPurchaseOrderNoConnection(long id) throws SQLException {
        return getPurchaseOrder(id);
    }

    private List<DetailRow> queryDetails(String sql, long id) throws SQLException {
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            List<DetailRow> rows = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new DetailRow(rs.getLong(1), rs.getLong(2), rs.getInt(3),
                            rs.getBigDecimal(4), rs.getBigDecimal(5)));
                }
            }
            return rows;
        }
    }

    public static class OrderDetail {
        public int drugId;
        public BigDecimal quantity;
        public BigDecimal unitCost;
    }

    public static class ReceiptDetail {
        public int drugId;
        public String lotNumber;
        public LocalDate expiryDate;
        public LocalDate manufactureDate;
        public BigDecimal quantity;
        public BigDecimal unitCost;
    }

    public static class ReturnDetail {
        public long lotId;
        public BigDecimal quantity;
        public BigDecimal unitCost;
    }

    public static class ReturnDetailRow {
        public long id;
        public long returnId;
        public long lotId;
        public BigDecimal quantity;
        public BigDecimal unitCost;
        public static ReturnDetailRow from(ResultSet rs) throws SQLException {
            ReturnDetailRow row = new ReturnDetailRow();
            row.id = rs.getLong("SupplierReturnDetailId");
            row.returnId = rs.getLong("SupplierReturnId");
            row.lotId = rs.getLong("LotId");
            row.quantity = rs.getBigDecimal("QuantityBase");
            row.unitCost = rs.getBigDecimal("UnitCostBase");
            return row;
        }
    }

    public static class PurchaseRow {
        public long id;
        public String code;
        public int supplierId;
        public int branchId;
        public int createdBy;
        public Timestamp orderDate;
        public String status;
        public String note;
        public static PurchaseRow from(ResultSet rs) throws SQLException {
            PurchaseRow r = new PurchaseRow();
            r.id = rs.getLong("PurchaseOrderId");
            r.code = rs.getString("OrderCode");
            r.supplierId = rs.getInt("SupplierId");
            r.branchId = rs.getInt("BranchId");
            r.createdBy = rs.getInt("CreatedBy");
            r.orderDate = rs.getTimestamp("OrderDate");
            r.status = rs.getString("Status");
            r.note = rs.getString("Note");
            return r;
        }

    }

    public static class LowStockSuggestionRow {
        public int branchId;
        public int drugId;
        public String drugName;
        public BigDecimal minimumStock;
        public BigDecimal availableQuantity;
    }

    public static class DetailRow {
        public long id;
        public long purchaseOrderId;
        public int drugId;
        public BigDecimal quantity;
        public BigDecimal unitCost;
        public DetailRow(long id, long purchaseOrderId, int drugId, BigDecimal quantity, BigDecimal unitCost) {
            this.id = id;
            this.purchaseOrderId = purchaseOrderId;
            this.drugId = drugId;
            this.quantity = quantity;
            this.unitCost = unitCost;
        }
    }

    public static class ReceiptRow {
        public long id;
        public String code;
        public Long purchaseOrderId;
        public int supplierId;
        public int branchId;
        public int createdBy;
        public Integer approvedBy;
        public Timestamp receiptDate;
        public String status;
        public BigDecimal totalAmount;
        public String note;
        public static ReceiptRow from(ResultSet rs) throws SQLException {
            ReceiptRow r = new ReceiptRow();
            r.id = rs.getLong("PurchaseReceiptId");
            r.code = rs.getString("ReceiptCode");
            long po = rs.getLong("PurchaseOrderId");
            r.purchaseOrderId = rs.wasNull() ? null : po;
            r.supplierId = rs.getInt("SupplierId");
            r.branchId = rs.getInt("BranchId");
            r.createdBy = rs.getInt("CreatedBy");
            int approved = rs.getInt("ApprovedBy");
            r.approvedBy = rs.wasNull() ? null : approved;
            r.receiptDate = rs.getTimestamp("ReceiptDate");
            r.status = rs.getString("Status");
            r.totalAmount = rs.getBigDecimal("TotalAmount");
            r.note = rs.getString("Note");
            return r;
        }
    }

    public static class ReceiptDetailRow {
        public long id;
        public long receiptId;
        public int drugId;
        public String lotNumber;
        public Date expiryDate;
        public Date manufactureDate;
        public BigDecimal quantity;
        public BigDecimal unitCost;
        public static ReceiptDetailRow from(ResultSet rs) throws SQLException {
            ReceiptDetailRow r = new ReceiptDetailRow();
            r.id = rs.getLong("PurchaseReceiptDetailId");
            r.receiptId = rs.getLong("PurchaseReceiptId");
            r.drugId = rs.getInt("DrugId");
            r.lotNumber = rs.getString("LotNumber");
            r.expiryDate = rs.getDate("ExpiryDate");
            r.manufactureDate = rs.getDate("ManufactureDate");
            r.quantity = rs.getBigDecimal("QuantityBase");
            r.unitCost = rs.getBigDecimal("UnitCostBase");
            return r;
        }
    }

    public static class ReturnRow {
        public long id;
        public String code;
        public int supplierId;
        public int branchId;
        public int createdBy;
        public Timestamp returnDate;
        public String status;
        public String reason;
        public static ReturnRow from(ResultSet rs) throws SQLException {
            ReturnRow r = new ReturnRow();
            r.id = rs.getLong("SupplierReturnId");
            r.code = rs.getString("ReturnCode");
            r.supplierId = rs.getInt("SupplierId");
            r.branchId = rs.getInt("BranchId");
            r.createdBy = rs.getInt("CreatedBy");
            r.returnDate = rs.getTimestamp("ReturnDate");
            r.status = rs.getString("Status");
            r.reason = rs.getString("Reason");
            return r;
        }
    }

    public static class PaymentRow {
        public long id;
        public String code;
        public int supplierId;
        public Integer branchId;
        public int paidBy;
        public Timestamp paymentDate;
        public BigDecimal amount;
        public String paymentMethod;
        public String status;
        public String note;
        public static PaymentRow from(ResultSet rs) throws SQLException {
            PaymentRow r = new PaymentRow();
            r.id = rs.getLong("SupplierPaymentId");
            r.code = rs.getString("PaymentCode");
            r.supplierId = rs.getInt("SupplierId");
            int branch = rs.getInt("BranchId");
            r.branchId = rs.wasNull() ? null : branch;
            r.paidBy = rs.getInt("PaidBy");
            r.paymentDate = rs.getTimestamp("PaymentDate");
            r.amount = rs.getBigDecimal("Amount");
            r.paymentMethod = rs.getString("PaymentMethod");
            r.status = rs.getString("Status");
            r.note = rs.getString("Note");
            return r;
        }
    }

    // ==================== BE-66: Price Variance Check ====================

    /**
     * BE-66: Get average purchase cost for a drug in the last N months.
     * Used to detect abnormal price variance when creating receipts.
     *
     * @param drugId   Drug ID to check
     * @param branchId Branch ID to scope the history
     * @param months   Number of months to look back (e.g., 6)
     * @return Average unit cost, or null if no history exists
     */
    public BigDecimal getAveragePurchaseCost(int drugId, int branchId, int months) throws SQLException {
        String sql = "SELECT AVG(d.UnitCostBase) AS AvgCost " +
                "FROM purchase.PurchaseReceiptDetails d " +
                "JOIN purchase.PurchaseReceipts r ON r.PurchaseReceiptId = d.PurchaseReceiptId " +
                "WHERE d.DrugId = ? AND r.BranchId = ? AND r.Status = 'APPROVED' " +
                "AND r.ReceiptDate >= DATEADD(MONTH, ?, GETDATE())";
        
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, drugId);
            ps.setInt(2, branchId);
            ps.setInt(3, -months); // -6 for last 6 months
            
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal avgCost = rs.getBigDecimal("AvgCost");
                    return rs.wasNull() ? null : avgCost;
                }
                return null;
            }
        }
    }

    // ==================== BE-67: Approval Authorization ====================

    /**
     * BE-67: Check if a user has a specific permission.
     * Used to enforce approval authorization for purchase receipts.
     *
     * @param userId     User ID to check
     * @param permission Permission code (e.g., "APPROVE_PURCHASE")
     * @return true if user has the permission, false otherwise
     */
    public boolean userHasPermission(int userId, String permission) throws SQLException {
        String sql = "SELECT COUNT(*) FROM auth.UserRoles ur " +
                "JOIN auth.RolePermissions rp ON rp.RoleId = ur.RoleId " +
                "JOIN auth.Permissions p ON p.PermissionId = rp.PermissionId " +
                "WHERE ur.UserId = ? AND p.PermissionCode = ?";
        
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, permission);
            
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    /**
     * BE-67: Log audit trail for sensitive operations.
     * Records approval, cancellation, and other important actions.
     *
     * @param userId    User performing the action
     * @param action    Action code (e.g., "PURCHASE_RECEIPT_APPROVED")
     * @param tableName Table being modified
     * @param recordId  ID of the record
     * @param details   Additional details about the action
     */
    public void logAudit(int userId, String action, String tableName, 
                         long recordId, String details) throws SQLException {
        String sql = "INSERT INTO auth.AuditLogs " +
                "(UserId, Action, TableName, RecordId, Details, CreatedAt) " +
                "VALUES (?, ?, ?, ?, ?, SYSDATETIME())";
        
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, action);
            ps.setString(3, tableName);
            ps.setLong(4, recordId);
            ps.setString(5, details);
            ps.executeUpdate();
        }
    }
}
