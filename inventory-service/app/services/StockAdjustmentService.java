package services;

import models.adjustments.StockAdjustment;
import models.adjustments.StockAdjustmentActionRequest;
import models.adjustments.StockAdjustmentCreateRequest;
import models.adjustments.StockAdjustmentItem;
import models.adjustments.StockAdjustmentItemRequest;
import repositories.adjustments.InMemoryStockAdjustmentRepository;
import repositories.adjustments.StockAdjustmentRepository;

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

    @Inject
    public StockAdjustmentService(StockAdjustmentRepository repository) {
        this.repository = repository;
    }

    public StockAdjustmentService() {
        this(new InMemoryStockAdjustmentRepository());
    }

    public StockAdjustment createAdjustment(StockAdjustmentCreateRequest req) {
        if (req == null || req.getBranchId() == null) {
            throw new IllegalArgumentException("branchId không được để trống");
        }
        if (req.getCreatedBy() == null) {
            throw new IllegalArgumentException("createdBy không được để trống");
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
        adjustment.setBranchId(req.getBranchId());
        adjustment.setStatus(StockAdjustment.STATUS_PENDING);
        adjustment.setReason(req.getReason() != null && !req.getReason().isBlank() ? req.getReason() : "Điều chỉnh tồn kho");
        adjustment.setNote(req.getNote());
        adjustment.setCreatedBy(req.getCreatedBy());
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
                    .findBranchLotStock(req.getBranchId(), itemReq.getLotId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Không tìm thấy tồn kho lô #" + itemReq.getLotId() + " tại chi nhánh #" + req.getBranchId()));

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

    public Optional<StockAdjustment> getAdjustmentById(Long id) {
        return repository.findById(id);
    }

    public StockAdjustment approveAdjustment(Long id, StockAdjustmentActionRequest req) {
        StockAdjustment adjustment = repository.findById(id)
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
        adjustment.setApprovedBy(req != null ? req.getActorId() : null);
        adjustment.setApprovedAt(now);
        return repository.save(adjustment);
    }

    public StockAdjustment cancelAdjustment(Long id, StockAdjustmentActionRequest req) {
        StockAdjustment adjustment = repository.findById(id)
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
}