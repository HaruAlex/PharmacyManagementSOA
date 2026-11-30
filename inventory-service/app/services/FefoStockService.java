package services;

import models.fefo.FefoDeductRequest;
import models.fefo.FefoItemRequest;
import models.fefo.FefoLotAllocation;
import models.fefo.FefoOperationResult;
import models.fefo.FefoRestoreRequest;
import repositories.fefo.FefoRepository;
import repositories.fefo.InMemoryFefoRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Nghiệp vụ trừ tồn theo FEFO (ưu tiên lô còn hạn dùng và hết hạn sớm nhất)
 * và hoàn tồn khi hủy đơn / trả thuốc cho Sales Service (BE-37).
 */
@Singleton
public class FefoStockService {

    private final FefoRepository repository;

    @Inject
    public FefoStockService(FefoRepository repository) {
        this.repository = repository;
    }

    public FefoStockService() {
        this(new InMemoryFefoRepository());
    }

    public synchronized FefoOperationResult deductByFefo(FefoDeductRequest request) {
        validateDeductRequest(request);

        Optional<FefoOperationResult> existing = repository.findOperationByReferenceCode(request.getReferenceCode());
        if (existing.isPresent() && FefoOperationResult.STATUS_DEDUCTED.equals(existing.get().getStatus())) {
            return existing.get();
        }

        LocalDate today = LocalDate.now();
        Map<Long, FefoRepository.StockLotRecord> stagedLots = new HashMap<>();
        List<FefoLotAllocation> allocations = new ArrayList<>();

        for (FefoItemRequest item : request.getItems()) {
            int needed = item.getQuantity();
            List<FefoRepository.StockLotRecord> candidateLots =
                    repository.findLotsByBranchAndDrugOrderByExpiryAsc(request.getBranchId(), item.getDrugId());

            for (FefoRepository.StockLotRecord lot : candidateLots) {
                if (needed <= 0) {
                    break;
                }
                if (!lot.expiryDate.isAfter(today) || lot.quantity <= 0) {
                    continue;
                }

                int take = Math.min(lot.quantity, needed);
                lot.quantity -= take;
                needed -= take;
                stagedLots.put(lot.lotId, lot);

                FefoLotAllocation alloc = new FefoLotAllocation();
                alloc.setDrugId(lot.drugId);
                alloc.setDrugName(lot.drugName);
                alloc.setLotId(lot.lotId);
                alloc.setLotNumber(lot.lotNumber);
                alloc.setExpiryDate(lot.expiryDate);
                alloc.setQuantity(take);
                alloc.setRemainingQuantityAfter(lot.quantity);
                allocations.add(alloc);
            }

            if (needed > 0) {
                throw new IllegalStateException(
                        "Không đủ tồn kho khả dụng theo FEFO cho thuốc #" + item.getDrugId()
                                + " tại chi nhánh #" + request.getBranchId()
                                + " (còn thiếu " + needed + ")"
                );
            }
        }

        for (FefoRepository.StockLotRecord updatedLot : stagedLots.values()) {
            repository.saveLot(updatedLot);
        }

        FefoOperationResult result = new FefoOperationResult();
        result.setOperationId("FEFO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        result.setOperationType(FefoOperationResult.TYPE_DEDUCT);
        result.setBranchId(request.getBranchId());
        result.setReferenceCode(request.getReferenceCode());
        result.setStatus(FefoOperationResult.STATUS_DEDUCTED);
        result.setNote(request.getNote());
        result.setActorId(request.getActorId());
        result.setProcessedAt(Instant.now());
        result.setAllocations(allocations);

        return repository.saveOperation(result);
    }

    public synchronized FefoOperationResult restoreStock(FefoRestoreRequest request) {
        if (request == null || request.getReferenceCode() == null || request.getReferenceCode().isBlank()) {
            throw new IllegalArgumentException("referenceCode không được để trống");
        }

        FefoOperationResult previousDeduct = repository.findOperationByReferenceCode(request.getReferenceCode())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không tìm thấy giao dịch trừ tồn cho chứng từ: " + request.getReferenceCode()));

        if (FefoOperationResult.STATUS_RESTORED.equals(previousDeduct.getStatus())) {
            throw new IllegalStateException(
                    "Chứng từ " + request.getReferenceCode() + " đã được hoàn tồn trước đó");
        }

        Long branchId = request.getBranchId() != null ? request.getBranchId() : previousDeduct.getBranchId();
        List<FefoLotAllocation> restoredAllocations = new ArrayList<>();

        if (request.getItems() == null || request.getItems().isEmpty()) {
            for (FefoLotAllocation prevAlloc : previousDeduct.getAllocations()) {
                FefoRepository.StockLotRecord lot = repository.findLotById(prevAlloc.getLotId())
                        .orElseThrow(() -> new IllegalStateException("Không tìm thấy lô #" + prevAlloc.getLotId()));
                lot.quantity += prevAlloc.getQuantity();
                repository.saveLot(lot);

                FefoLotAllocation alloc = new FefoLotAllocation();
                alloc.setDrugId(lot.drugId);
                alloc.setDrugName(lot.drugName);
                alloc.setLotId(lot.lotId);
                alloc.setLotNumber(lot.lotNumber);
                alloc.setExpiryDate(lot.expiryDate);
                alloc.setQuantity(prevAlloc.getQuantity());
                alloc.setRemainingQuantityAfter(lot.quantity);
                restoredAllocations.add(alloc);
            }
        } else {
            for (FefoItemRequest item : request.getItems()) {
                if (item.getDrugId() == null || item.getQuantity() <= 0) {
                    throw new IllegalArgumentException("drugId hợp lệ và quantity > 0 là bắt buộc khi hoàn tồn");
                }
                int toRestore = item.getQuantity();

                for (FefoLotAllocation prevAlloc : previousDeduct.getAllocations()) {
                    if (!item.getDrugId().equals(prevAlloc.getDrugId()) || toRestore <= 0) {
                        continue;
                    }
                    int returnQty = Math.min(prevAlloc.getQuantity(), toRestore);
                    FefoRepository.StockLotRecord lot = repository.findLotById(prevAlloc.getLotId())
                            .orElseThrow(() -> new IllegalStateException("Không tìm thấy lô #" + prevAlloc.getLotId()));
                    lot.quantity += returnQty;
                    toRestore -= returnQty;
                    repository.saveLot(lot);

                    FefoLotAllocation alloc = new FefoLotAllocation();
                    alloc.setDrugId(lot.drugId);
                    alloc.setDrugName(lot.drugName);
                    alloc.setLotId(lot.lotId);
                    alloc.setLotNumber(lot.lotNumber);
                    alloc.setExpiryDate(lot.expiryDate);
                    alloc.setQuantity(returnQty);
                    alloc.setRemainingQuantityAfter(lot.quantity);
                    restoredAllocations.add(alloc);
                }

                if (toRestore > 0) {
                    throw new IllegalArgumentException(
                            "Số lượng hoàn vượt quá số lượng đã trừ cho thuốc #" + item.getDrugId()
                                    + " của chứng từ " + request.getReferenceCode());
                }
            }
        }

        previousDeduct.setStatus(FefoOperationResult.STATUS_RESTORED);
        repository.saveOperation(previousDeduct);

        FefoOperationResult restoreResult = new FefoOperationResult();
        restoreResult.setOperationId("RST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        restoreResult.setOperationType(FefoOperationResult.TYPE_RESTORE);
        restoreResult.setBranchId(branchId);
        restoreResult.setReferenceCode(request.getReferenceCode());
        restoreResult.setStatus(FefoOperationResult.STATUS_RESTORED);
        restoreResult.setNote(request.getReason());
        restoreResult.setActorId(request.getActorId());
        restoreResult.setProcessedAt(Instant.now());
        restoreResult.setAllocations(restoredAllocations);

        return repository.saveOperation(restoreResult);
    }

    public Optional<FefoOperationResult> getOperationByReferenceCode(String referenceCode) {
        return repository.findOperationByReferenceCode(referenceCode);
    }

    private void validateDeductRequest(FefoDeductRequest request) {
        if (request == null || request.getBranchId() == null) {
            throw new IllegalArgumentException("branchId không được để trống");
        }
        if (request.getReferenceCode() == null || request.getReferenceCode().isBlank()) {
            throw new IllegalArgumentException("referenceCode không được để trống");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("Danh sách items trừ tồn không được rỗng");
        }
        for (FefoItemRequest item : request.getItems()) {
            if (item.getDrugId() == null || item.getQuantity() <= 0) {
                throw new IllegalArgumentException("Mỗi item cần có drugId và quantity > 0");
            }
        }
    }
}