package services;

import models.internal.*;
import models.stockLedger.StockLedger;
import play.db.Database;
import play.Logger;
import repositories.StockLedgerRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Service xử lý nghiệp vụ trả hàng cho nhà cung cấp từ Purchase Service.
 * 
 * Responsibilities:
 * - Kiểm tra tồn kho đủ để trả
 * - Trừ tồn kho theo lô
 * - Ghi StockLedger với số lượng âm
 * - Đảm bảo transaction atomicity
 */
@Singleton
public class SupplierReturnService {
    
    private static final Logger.ALogger logger = Logger.of(SupplierReturnService.class);
    
    private final Database database;
    private final StockLedgerRepository ledgerRepo;
    
    @Inject
    public SupplierReturnService(Database database, StockLedgerRepository ledgerRepo) {
        this.database = database;
        this.ledgerRepo = ledgerRepo;
    }
    
    /**
     * Xử lý trả hàng nhà cung cấp - Main business logic.
     * 
     * @param request Request từ Purchase Service
     * @return Response với thông tin tồn đã trừ
     * @throws SQLException nếu có lỗi database
     */
    public SupplierReturnResponse returnToSupplier(SupplierReturnRequest request) throws SQLException {
        // Validate request
        request.validate();
        
        logger.info("Processing supplier return: returnId={}, branchId={}, items={}",
            request.getReturnId(), request.getBranchId(), request.getItems().size());
        
        List<StockReducedInfo> stockReduced = new ArrayList<>();
        
        try (Connection conn = database.getConnection()) {
            conn.setAutoCommit(false);
            
            try {
                // Process each item
                for (SupplierReturnItem item : request.getItems()) {
                    StockReducedInfo reducedInfo = processItem(conn, request, item);
                    stockReduced.add(reducedInfo);
                }
                
                conn.commit();
                
                logger.info("Successfully processed supplier return: returnId={}, itemsReduced={}",
                    request.getReturnId(), stockReduced.size());
                
                return SupplierReturnResponse.success(request.getReturnId(), stockReduced);
                
            } catch (Exception e) {
                conn.rollback();
                logger.error("Failed to process supplier return: returnId={}, error={}",
                    request.getReturnId(), e.getMessage(), e);
                throw e;
            }
        }
    }
    
    /**
     * Xử lý một item trong phiếu trả.
     */
    private StockReducedInfo processItem(Connection conn, SupplierReturnRequest request,
                                        SupplierReturnItem item) throws SQLException {
        
        // 1. Get lot info
        LotDetails lotDetails = getLotDetails(conn, item.getLotId());
        
        // 2. Check sufficient stock
        checkSufficientStock(lotDetails, item.getQuantityBase());
        
        // 3. Reduce stock
        BigDecimal remainingStock = reduceStock(conn, item.getLotId(), item.getQuantityBase());
        
        // 4. Record ledger (with negative quantity)
        recordLedger(conn, request, item, lotDetails.drugId);
        
        // 5. Return result
        return new StockReducedInfo(
            item.getLotId(),
            lotDetails.drugId,
            lotDetails.lotNumber,
            item.getQuantityBase(),
            remainingStock
        );
    }
    
    /**
     * Lấy thông tin lô.
     */
    private LotDetails getLotDetails(Connection conn, long lotId) throws SQLException {
        String sql = "SELECT l.DrugId, l.LotNumber, ISNULL(s.QuantityBase, 0) as CurrentStock " +
                "FROM inventory.DrugLots l " +
                "LEFT JOIN inventory.StockByLot s ON l.LotId = s.LotId " +
                "WHERE l.LotId = ?";
        
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, lotId);
            
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Lot not found: " + lotId);
                }
                
                return new LotDetails(
                    rs.getInt("DrugId"),
                    rs.getString("LotNumber"),
                    rs.getBigDecimal("CurrentStock")
                );
            }
        }
    }
    
    /**
     * Kiểm tra tồn kho đủ để trả.
     */
    private void checkSufficientStock(LotDetails lotDetails, BigDecimal quantityToReturn) 
            throws SQLException {
        
        if (lotDetails.currentStock.compareTo(quantityToReturn) < 0) {
            throw new SQLException(String.format(
                "Insufficient stock for lot %s. Current: %s, Requested: %s",
                lotDetails.lotNumber,
                lotDetails.currentStock,
                quantityToReturn
            ));
        }
    }
    
    /**
     * Trừ tồn kho.
     * 
     * @return Tồn còn lại sau khi trừ
     */
    private BigDecimal reduceStock(Connection conn, long lotId, BigDecimal quantityToReduce) 
            throws SQLException {
        
        String sql = "UPDATE inventory.StockByLot " +
                "SET QuantityBase = QuantityBase - ?, UpdatedAt = SYSDATETIME() " +
                "OUTPUT INSERTED.QuantityBase " +
                "WHERE LotId = ? AND QuantityBase >= ?";
        
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, quantityToReduce);
            ps.setLong(2, lotId);
            ps.setBigDecimal(3, quantityToReduce);
            
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal remainingStock = rs.getBigDecimal(1);
                    
                    logger.debug("Reduced stock: lotId={}, reduced={}, remaining={}", 
                        lotId, quantityToReduce, remainingStock);
                    
                    return remainingStock;
                } else {
                    throw new SQLException(
                        "Failed to reduce stock. Insufficient quantity or lot not found: " + lotId
                    );
                }
            }
        }
    }
    
    /**
     * Ghi ledger với số lượng âm (trả hàng).
     */
    private void recordLedger(Connection conn, SupplierReturnRequest request,
                             SupplierReturnItem item, int drugId) throws SQLException {
        
        StockLedger ledger = new StockLedger();
        ledger.setBranchId(request.getBranchId());
        ledger.setDrugId(drugId);
        ledger.setLotId((int) item.getLotId());
        ledger.setMovementType("SUPPLIER_RETURN"); // Will be converted by StockLedgerType.toDatabaseCode()
        ledger.setReferenceType("SUPPLIER_RETURN");
        ledger.setReferenceId(request.getReturnId());
        ledger.setQuantityChange(item.getQuantityBase().negate()); // Negative quantity
        ledger.setUnitCost(item.getUnitCostBase());
        ledger.setCreatedBy(request.getCreatedBy());
        ledger.setCreatedAt(LocalDateTime.now());
        ledger.setNote(request.getReason() != null ? request.getReason() : "Supplier return confirmed");
        
        Long ledgerId = ledgerRepo.insert(conn, ledger);
        
        logger.debug("Recorded ledger: ledgerId={}, lotId={}, quantity={}", 
            ledgerId, item.getLotId(), ledger.getQuantityChange());
    }
    
    /**
     * Inner class để lưu thông tin lô.
     */
    private static class LotDetails {
        final int drugId;
        final String lotNumber;
        final BigDecimal currentStock;
        
        LotDetails(int drugId, String lotNumber, BigDecimal currentStock) {
            this.drugId = drugId;
            this.lotNumber = lotNumber;
            this.currentStock = currentStock;
        }
    }
}
