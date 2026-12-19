package services;

import models.internal.*;
import models.stockLedger.StockLedger;
import play.db.Database;
import play.Logger;
import repositories.StockLedgerRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Service xử lý nghiệp vụ nhận hàng từ Purchase Service.
 * 
 * Responsibilities:
 * - Tạo hoặc cập nhật DrugLots
 * - Cập nhật StockByLot (tồn kho theo lô)
 * - Ghi StockLedger (lịch sử biến động)
 * - Đảm bảo transaction atomicity
 * - Validation logic
 */
@Singleton
public class PurchaseReceiptService {
    
    private static final Logger.ALogger logger = Logger.of(PurchaseReceiptService.class);
    
    private final Database database;
    private final StockLedgerRepository ledgerRepo;
    
    @Inject
    public PurchaseReceiptService(Database database, StockLedgerRepository ledgerRepo) {
        this.database = database;
        this.ledgerRepo = ledgerRepo;
    }
    
    /**
     * Xử lý nhận hàng - Main business logic.
     * 
     * @param request Request từ Purchase Service
     * @return Response với thông tin các lô đã tạo/cập nhật
     * @throws SQLException nếu có lỗi database
     */
    public PurchaseReceiptResponse receiveGoods(PurchaseReceiptRequest request) throws SQLException {
        // Validate request
        request.validate();
        
        logger.info("Processing purchase receipt: receiptId={}, branchId={}, items={}",
            request.getReceiptId(), request.getBranchId(), request.getItems().size());
        
        List<LotCreatedInfo> lotsCreated = new ArrayList<>();
        
        try (Connection conn = database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Process each item
                for (PurchaseReceiptItem item : request.getItems()) {
                    LotCreatedInfo lotInfo = processItem(conn, request, item);
                    lotsCreated.add(lotInfo);
                }
                
                conn.commit();
                
                logger.info("Successfully processed purchase receipt: receiptId={}, lotsCreated={}",
                    request.getReceiptId(), lotsCreated.size());
                
                return PurchaseReceiptResponse.success(request.getReceiptId(), lotsCreated);
                
            } catch (Exception e) {
                conn.rollback();
                logger.error("Failed to process purchase receipt: receiptId={}, error={}",
                    request.getReceiptId(), e.getMessage(), e);
                throw e;
            }
        }
    }
    
    /**
     * Xử lý một item trong phiếu nhập.
     */
    private LotCreatedInfo processItem(Connection conn, PurchaseReceiptRequest request, 
                                      PurchaseReceiptItem item) throws SQLException {
        
        // 1. Ensure lot exists (create or validate existing)
        LotInfo lotInfo = ensureLot(conn, request, item);
        
        // 2. Update stock
        BigDecimal newStock = updateStock(conn, lotInfo.lotId, item.getQuantityBase());
        
        // 3. Record ledger
        recordLedger(conn, request, item, lotInfo.lotId);
        
        // 4. Return result
        return new LotCreatedInfo(
            lotInfo.lotId,
            item.getDrugId(),
            item.getLotNumber(),
            item.getQuantityBase(),
            newStock,
            lotInfo.action
        );
    }
    
    /**
     * Đảm bảo lô tồn tại.
     * - Nếu lô đã tồn tại: validate thông tin (manufacture date, expiry date)
     * - Nếu lô chưa tồn tại: tạo mới
     * 
     * @return LotInfo với lotId và action (CREATED hoặc EXISTING)
     */
    private LotInfo ensureLot(Connection conn, PurchaseReceiptRequest request, 
                             PurchaseReceiptItem item) throws SQLException {
        
        // Check if lot exists
        String checkSql = "SELECT LotId, ManufactureDate, ExpiryDate " +
                "FROM inventory.DrugLots " +
                "WHERE BranchId = ? AND DrugId = ? AND LotNumber = ?";
        
        try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setInt(1, request.getBranchId());
            ps.setInt(2, item.getDrugId());
            ps.setString(3, item.getLotNumber());
            
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    // Lot exists - validate dates
                    long existingLotId = rs.getLong("LotId");
                    Date existingManufacture = rs.getDate("ManufactureDate");
                    Date existingExpiry = rs.getDate("ExpiryDate");
                    
                    // Validate manufacture date
                    Date newManufacture = item.getManufactureDateAsSqlDate();
                    if (!datesEqual(existingManufacture, newManufacture)) {
                        throw new SQLException(String.format(
                            "Lot %s already exists with different manufacture date. " +
                            "Existing: %s, New: %s",
                            item.getLotNumber(), existingManufacture, newManufacture
                        ));
                    }
                    
                    // Validate expiry date
                    Date newExpiry = item.getExpiryDateAsSqlDate();
                    if (!datesEqual(existingExpiry, newExpiry)) {
                        throw new SQLException(String.format(
                            "Lot %s already exists with different expiry date. " +
                            "Existing: %s, New: %s",
                            item.getLotNumber(), existingExpiry, newExpiry
                        ));
                    }
                    
                    logger.debug("Using existing lot: lotId={}, lotNumber={}", 
                        existingLotId, item.getLotNumber());
                    
                    return new LotInfo(existingLotId, "EXISTING");
                }
            }
        }
        
        // Lot doesn't exist - create new
        String insertSql = "INSERT INTO inventory.DrugLots " +
                "(BranchId, DrugId, PurchaseReceiptDetailId, LotNumber, ManufactureDate, ExpiryDate, UnitCostBase, ReceivedAt) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, SYSDATETIME())";
        
        try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, request.getBranchId());
            ps.setInt(2, item.getDrugId());
            ps.setLong(3, item.getDetailId());
            ps.setString(4, item.getLotNumber());
            
            Date manufactureDate = item.getManufactureDateAsSqlDate();
            if (manufactureDate != null) {
                ps.setDate(5, manufactureDate);
            } else {
                ps.setNull(5, Types.DATE);
            }
            
            ps.setDate(6, item.getExpiryDateAsSqlDate());
            ps.setBigDecimal(7, item.getUnitCostBase());
            
            ps.executeUpdate();
            
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Failed to get generated LotId");
                }
                long newLotId = keys.getLong(1);
                
                logger.info("Created new lot: lotId={}, lotNumber={}, drugId={}", 
                    newLotId, item.getLotNumber(), item.getDrugId());
                
                return new LotInfo(newLotId, "CREATED");
            }
        }
    }
    
    /**
     * Cập nhật tồn kho theo lô.
     * - Nếu record đã tồn tại: cộng thêm quantity
     * - Nếu chưa tồn tại: insert mới
     * 
     * @return Tồn kho mới sau khi cộng
     */
    private BigDecimal updateStock(Connection conn, long lotId, BigDecimal quantityToAdd) throws SQLException {
        
        // Try to update existing stock
        String updateSql = "UPDATE inventory.StockByLot " +
                "SET QuantityBase = QuantityBase + ?, UpdatedAt = SYSDATETIME() " +
                "OUTPUT INSERTED.QuantityBase " +
                "WHERE LotId = ?";
        
        try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
            ps.setBigDecimal(1, quantityToAdd);
            ps.setLong(2, lotId);
            
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal newStock = rs.getBigDecimal(1);
                    logger.debug("Updated stock: lotId={}, added={}, newStock={}", 
                        lotId, quantityToAdd, newStock);
                    return newStock;
                }
            }
        }
        
        // Stock record doesn't exist - insert new
        String insertSql = "INSERT INTO inventory.StockByLot (LotId, QuantityBase) " +
                "OUTPUT INSERTED.QuantityBase " +
                "VALUES (?, ?)";
        
        try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
            ps.setLong(1, lotId);
            ps.setBigDecimal(2, quantityToAdd);
            
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal newStock = rs.getBigDecimal(1);
                    logger.debug("Created stock record: lotId={}, quantity={}", 
                        lotId, newStock);
                    return newStock;
                }
            }
        }
        
        throw new SQLException("Failed to update stock for lotId: " + lotId);
    }
    
    /**
     * Ghi ledger (lịch sử biến động tồn kho).
     */
    private void recordLedger(Connection conn, PurchaseReceiptRequest request,
                             PurchaseReceiptItem item, long lotId) throws SQLException {
        
        StockLedger ledger = new StockLedger();
        ledger.setBranchId(request.getBranchId());
        ledger.setDrugId(item.getDrugId());
        ledger.setLotId((int) lotId);
        ledger.setMovementType("PURCHASE_IN"); // Will be converted by StockLedgerType.toDatabaseCode()
        ledger.setReferenceType("PURCHASE_RECEIPT");
        ledger.setReferenceId(request.getReceiptId());
        ledger.setQuantityChange(item.getQuantityBase());
        ledger.setUnitCost(item.getUnitCostBase());
        ledger.setCreatedBy(request.getCreatedBy());
        ledger.setCreatedAt(LocalDateTime.now());
        ledger.setNote(request.getNote() != null ? request.getNote() : "Purchase receipt approved");
        
        Long ledgerId = ledgerRepo.insert(conn, ledger);
        
        logger.debug("Recorded ledger: ledgerId={}, lotId={}, quantity={}", 
            ledgerId, lotId, item.getQuantityBase());
    }
    
    /**
     * Helper để so sánh dates (handle null).
     */
    private boolean datesEqual(Date date1, Date date2) {
        if (date1 == null && date2 == null) return true;
        if (date1 == null || date2 == null) return false;
        return date1.equals(date2);
    }
    
    /**
     * Inner class để lưu thông tin lô.
     */
    private static class LotInfo {
        final long lotId;
        final String action; // "CREATED" or "EXISTING"
        
        LotInfo(long lotId, String action) {
            this.lotId = lotId;
            this.action = action;
        }
    }
}
