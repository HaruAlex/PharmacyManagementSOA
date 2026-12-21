package services;

import models.adjustments.StockAdjustment;
import models.adjustments.StockAdjustmentActionRequest;
import models.adjustments.StockAdjustmentCreateRequest;
import models.adjustments.StockAdjustmentItem;
import models.adjustments.StockAdjustmentItemRequest;
import models.adjustments.StockAdjustmentLedgerResponse;
import models.stocktakes.Stocktake;
import models.stocktakes.StocktakeItem;
import repositories.adjustments.InMemoryStockAdjustmentRepository;
import repositories.adjustments.StockAdjustmentRepository;
import repositories.stocktakes.StocktakeRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Nghiệp vụ điều chỉnh tồn kho (BE-34):
 * - Tạo phiếu điều chỉnh và tính tồn trước/sau điều chỉnh
 * - Duyệt phiếu, kiểm tra tồn kho không âm, cập nhật tồn kho & ghi ledger
 * - Hủy phiếu đang chờ duyệt
 */
@Singleton
public class StockAdjustmentService {

    private final StockAdjustmentRepository repository;
    private final StocktakeRepository stocktakeRepository;

    @Inject
    public StockAdjustmentService(
            StockAdjustmentRepository repository,
            StocktakeRepository stocktakeRepository) {
        this.repository = repository;
        this.stocktakeRepository = stocktakeRepository;
    }

    public StockAdjustmentService() {
        this(new InMemoryStockAdjustmentRepository(), null);
    }

    public StockAdjustment createAdjustment(
            StockAdjustmentCreateRequest req, Long branchId, Long actorId) {
        if (req == null || branchId == null || actorId == null) {
            throw new IllegalArgumentException("branchId and authenticated actor are required");
        }
        if (req.getItems() == null || req.getItems().isEmpty()) {
            throw new IllegalArgumentException("Phiếu điều chỉnh phải có ít nhất 1 dòng thuốc/lô");
        }

        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        long seq = repository.nextSequenceForToday(datePart);
        String code = String.format("DC-%s-%04d", datePart, seq);

        Instant now = Instant.now();
        StockAdjustment adjustment = new StockAdjustment();
        adjustment.setAdjustmentCode(code);
        adjustment.setBranchId(branchId);
        adjustment.setStatus(StockAdjustment.STATUS_PENDING);
        adjustment.setReason(req.getReason() != null && !req.getReason().isBlank() ? req.getReason() : "Điều chỉnh tồn kho");
        adjustment.setNote(req.getNote());
        adjustment.setCreatedBy(actorId);
        adjustment.setCreatedAt(now);

        List<StockAdjustmentItem> resultItems = new ArrayList<>();
        for (StockAdjustmentItemRequest itemReq : req.getItems()) {
            if (itemReq.getLotId() == null) {
                throw new IllegalArgumentException("lotId không được để trống");
            }
            if (itemReq.getAdjustmentQuantity() == 0) {
                throw new IllegalArgumentException("adjustmentQuantity phải khác 0 cho lô #" + itemReq.getLotId());
            }

            StockAdjustmentRepository.BranchLotStock stock = repository
                    .findBranchLotStock(branchId, itemReq.getLotId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Không tìm thấy tồn kho lô #" + itemReq.getLotId() + " tại chi nhánh #" + branchId));

            int beforeQty = stock.currentQuantity;
            int delta = itemReq.getAdjustmentQuantity();
            int afterQty = beforeQty + delta;
            if (afterQty < 0) {
                throw new IllegalArgumentException(
                        "Tồn kho sau điều chỉnh không được âm (lô #" + itemReq.getLotId() + ": " + beforeQty + " + " + delta + " = " + afterQty + ")");
            }

            StockAdjustmentItem item = new StockAdjustmentItem();
            item.setDrugId(itemReq.getDrugId() != null ? itemReq.getDrugId() : stock.drugId);
            item.setLotId(itemReq.getLotId());
            item.setLotNumber(itemReq.getLotNumber() != null ? itemReq.getLotNumber() : stock.lotNumber);
            item.setBeforeQuantity(beforeQty);
            item.setAdjustmentQuantity(delta);
            item.setAfterQuantity(afterQty);
            item.setReason(itemReq.getReason() != null && !itemReq.getReason().isBlank() ? itemReq.getReason() : adjustment.getReason());
            item.setUpdatedAt(now);
            resultItems.add(item);
        }

        adjustment.setItems(resultItems);
        return repository.save(adjustment);
    }

    public List<StockAdjustment> getAdjustments(Long branchId, String status) {
        return repository.findAll(branchId, status);
    }

    public Optional<StockAdjustment> getAdjustmentById(Long id, Long branchScope) {
        return repository.findById(id)
                .filter(adjustment -> branchScope == null || branchScope.equals(adjustment.getBranchId()));
    }

    public StockAdjustment approveAdjustment(
            Long id, Long branchScope, StockAdjustmentActionRequest req, Long actorId) {
        StockAdjustment adjustment = getAdjustmentById(id, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu điều chỉnh #" + id));

        if (!StockAdjustment.STATUS_PENDING.equals(adjustment.getStatus())) {
            throw new IllegalStateException("Chỉ có thể duyệt phiếu đang ở trạng thái " + StockAdjustment.STATUS_PENDING);
        }

        Instant now = Instant.now();
        for (StockAdjustmentItem item : adjustment.getItems()) {
            StockAdjustmentRepository.BranchLotStock stock = repository
                    .findBranchLotStock(adjustment.getBranchId(), item.getLotId())
                    .orElseThrow(() -> new IllegalStateException("Không tìm thấy tồn kho lô #" + item.getLotId()));

            int newQty = stock.currentQuantity + item.getAdjustmentQuantity();
            if (newQty < 0) {
                throw new IllegalStateException("Không đủ tồn kho để áp dụng điều chỉnh cho lô #" + item.getLotId());
            }

            item.setBeforeQuantity(stock.currentQuantity);
            item.setAfterQuantity(newQty);
            item.setUpdatedAt(now);

            repository.updateBranchLotQuantity(adjustment.getBranchId(), item.getLotId(), newQty);
            repository.recordAdjustmentLedger(
                    adjustment.getId(),
                    adjustment.getBranchId(),
                    item.getDrugId(),
                    item.getLotId(),
                    item.getAdjustmentQuantity(),
                    item.getReason()
            );
        }

        adjustment.setStatus(StockAdjustment.STATUS_APPROVED);
        adjustment.setApprovedBy(actorId);
        adjustment.setApprovedAt(now);
        return repository.save(adjustment);
    }

    public StockAdjustment cancelAdjustment(
            Long id, Long branchScope, StockAdjustmentActionRequest req) {
        StockAdjustment adjustment = getAdjustmentById(id, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu điều chỉnh #" + id));

        if (!StockAdjustment.STATUS_PENDING.equals(adjustment.getStatus())) {
            throw new IllegalStateException("Chỉ có thể hủy phiếu đang ở trạng thái " + StockAdjustment.STATUS_PENDING);
        }

        adjustment.setStatus(StockAdjustment.STATUS_CANCELLED);
        if (req != null && req.getReason() != null && !req.getReason().isBlank()) {
            adjustment.setNote(req.getReason());
        }
        return repository.save(adjustment);
    }

    /**
     * [BE-70] Tạo phiếu điều chỉnh tồn từ phiếu kiểm kê đã hoàn tất.
     * Chỉ những dòng có discrepancy khác 0 mới được tạo thành adjustment item.
     */
    public StockAdjustment generateFromStocktake(Long stocktakeId) {
        if (stocktakeId == null) {
            throw new IllegalArgumentException("stocktakeId không được để trống");
        }

        if (stocktakeRepository == null) {
            throw new IllegalStateException("StocktakeRepository not injected - cannot generate from stocktake");
        }

        // Fetch completed stocktake
        Stocktake stocktake = stocktakeRepository.findById(stocktakeId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu kiểm kê ID: " + stocktakeId));

        // Verify stocktake is completed
        if (!Stocktake.STATUS_COMPLETED.equals(stocktake.getStatus())) {
            throw new IllegalStateException(
                "Chỉ có thể tạo phiếu điều chỉnh từ kiểm kê đã hoàn tất. " +
                "Phiếu #" + stocktakeId + " đang ở trạng thái: " + stocktake.getStatus());
        }

        // Build adjustment items from stocktake discrepancies
        List<StockAdjustmentItemRequest> adjustmentItems = new ArrayList<>();
        
        if (stocktake.getItems() != null) {
            for (StocktakeItem item : stocktake.getItems()) {
                // Only create adjustment for items with discrepancy
                if (item.getDiscrepancy() != 0) {
                    StockAdjustmentItemRequest adjReq = new StockAdjustmentItemRequest();
                    adjReq.setDrugId(item.getDrugId());
                    adjReq.setLotId(item.getLotId());
                    adjReq.setLotNumber(item.getLotNumber());
                    adjReq.setAdjustmentQuantity(item.getDiscrepancy());
                    
                    String reason = "Điều chỉnh từ kiểm kê " + stocktake.getStocktakeCode();
                    if (item.getReason() != null && !item.getReason().isBlank()) {
                        reason += " - " + item.getReason();
                    }
                    adjReq.setReason(reason);
                    
                    adjustmentItems.add(adjReq);
                }
            }
        }

        // If no discrepancies, return null or empty adjustment
        if (adjustmentItems.isEmpty()) {
            return null; // No adjustment needed
        }

        // Create adjustment request
        StockAdjustmentCreateRequest req = new StockAdjustmentCreateRequest();
        req.setBranchId(stocktake.getBranchId());
        req.setReason("Điều chỉnh từ kiểm kê " + stocktake.getStocktakeCode());
        req.setNote("Tự động tạo từ phiếu kiểm kê #" + stocktakeId);
        req.setItems(adjustmentItems);
        req.setCreatedBy(stocktake.getCompletedBy() != null ? stocktake.getCompletedBy() : stocktake.getCreatedBy());

        // Create adjustment using existing logic
        return createAdjustment(req, stocktake.getBranchId(), req.getCreatedBy());
    }

    /**
     * [BE-73] Tạo phiếu điều chỉnh tồn có lý do (bắt buộc reason) và trả về kết quả bàn giao
     * gồm Adjustment record (adjustment) + danh sách bản ghi lưu vết Stock Ledger (ledgerEntries).
     */
    public StockAdjustmentLedgerResponse createAdjustmentWithLedger(StockAdjustmentCreateRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Payload điều chỉnh tồn không được để trống");
        }
        if (req.getReason() == null || req.getReason().isBlank()) {
            throw new IllegalArgumentException("Lý do điều chỉnh tồn (reason) là bắt buộc");
        }

        // Tạo phiếu điều chỉnh theo logic chuẩn
        StockAdjustment savedAdjustment = createAdjustment(
                req, req.getBranchId(), req.getCreatedBy());

        String effectiveReason = req.getReason().trim();
        List<StockAdjustmentLedgerResponse.StockLedgerRecord> ledgerList = new ArrayList<>();

        // Sinh bản ghi lưu vết Stock Ledger cho từng dòng điều chỉnh
        for (StockAdjustmentItem item : savedAdjustment.getItems()) {
            String lineReason = (item.getReason() != null && !item.getReason().isBlank())
                    ? item.getReason().trim()
                    : effectiveReason;

            // Ghi nhận biến động vào sổ cái
            repository.recordAdjustmentLedger(
                    savedAdjustment.getId(),
                    savedAdjustment.getBranchId(),
                    item.getDrugId(),
                    item.getLotId(),
                    item.getAdjustmentQuantity(),
                    lineReason
            );

            StockAdjustmentLedgerResponse.StockLedgerRecord record =
                    new StockAdjustmentLedgerResponse.StockLedgerRecord();
            record.setAdjustmentId(savedAdjustment.getId());
            record.setAdjustmentCode(savedAdjustment.getAdjustmentCode());
            record.setBranchId(savedAdjustment.getBranchId());
            record.setDrugId(item.getDrugId());
            record.setLotId(item.getLotId());
            record.setLotNumber(item.getLotNumber());
            record.setMovementType(StockAdjustmentLedgerResponse.StockLedgerRecord.MOVEMENT_TYPE_ADJUSTMENT);
            record.setReferenceType(StockAdjustmentLedgerResponse.StockLedgerRecord.REFERENCE_TYPE_ADJUSTMENT);
            record.setDeltaQuantity(item.getAdjustmentQuantity());
            record.setBalanceAfter(item.getAfterQuantity());
            record.setReason(lineReason);
            record.setCreatedBy(savedAdjustment.getCreatedBy());
            record.setCreatedAt(savedAdjustment.getCreatedAt());

            ledgerList.add(repository.saveLedgerRecord(record));
        }

        return new StockAdjustmentLedgerResponse(savedAdjustment, ledgerList);
    }

    /**
     * [BE-73] Truy vấn danh sách bản ghi lưu vết Stock Ledger theo ID phiếu điều chỉnh.
     */
    public List<StockAdjustmentLedgerResponse.StockLedgerRecord> getLedgerByAdjustmentId(Long adjustmentId) {
        if (adjustmentId == null || adjustmentId <= 0) {
            throw new IllegalArgumentException("adjustmentId không hợp lệ");
        }
        return repository.findLedgerByAdjustmentId(adjustmentId);
    }
}
