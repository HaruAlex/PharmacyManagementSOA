package services;


import repositories.stocktakes.StocktakeRepository.BranchLotSnapshot;
import models.stocktakes.Stocktake;
import models.stocktakes.StocktakeCompleteRequest;
import models.stocktakes.StocktakeCreateRequest;
import models.stocktakes.StocktakeItem;
import models.stocktakes.StocktakeItemCountRequest;
import repositories.stocktakes.StocktakeRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Xử lý nghiệp vụ BE-33: Kiểm kê kho (Stocktakes).
 * Bao gồm tạo phiếu kiểm kê, cập nhật số lượng đếm thực tế và hoàn tất cân bằng tồn kho.
 */
@Singleton
public class StocktakeService {

    private final StocktakeRepository stocktakeRepository;

    @Inject
    public StocktakeService(StocktakeRepository stocktakeRepository) {
        this.stocktakeRepository = stocktakeRepository;
    }

    /**
     * Tạo mới phiếu kiểm kê ở trạng thái DANG_KIEM_KE.
     */
    public Stocktake createStocktake(StocktakeCreateRequest request) {
        if (request == null || request.getBranchId() == null) {
            throw new IllegalArgumentException("branchId không được để trống");
        }
        if (request.getCreatedBy() == null) {
            throw new IllegalArgumentException("createdBy không được để trống");
        }

        Stocktake stocktake = new Stocktake();
        stocktake.setStocktakeCode(generateStocktakeCode());
        stocktake.setBranchId(request.getBranchId());
        stocktake.setStatus(Stocktake.STATUS_IN_PROGRESS);
        stocktake.setNote(request.getNote());
        stocktake.setCreatedBy(request.getCreatedBy());
        stocktake.setCreatedAt(Instant.now());

        List<StocktakeItem> items = new ArrayList<>();

        // Nếu client truyền danh sách lô cần kiểm kê thì đối chiếu tồn hệ thống từng lô;
        // nếu không truyền thì tự lấy toàn bộ lô đang có tại chi nhánh.
        if (request.getItems() != null && !request.getItems().isEmpty()) {
            for (StocktakeItemCountRequest reqItem : request.getItems()) {
                if (reqItem.getLotId() == null) {
                    throw new IllegalArgumentException("lotId trong danh sách kiểm kê không được để trống");
                }
                BranchLotSnapshot snapshot = stocktakeRepository
                        .findBranchLotSnapshot(request.getBranchId(), reqItem.getLotId())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Không tìm thấy lô " + reqItem.getLotId() + " tại chi nhánh " + request.getBranchId()));

                StocktakeItem item = new StocktakeItem();
                item.setDrugId(reqItem.getDrugId() != null ? reqItem.getDrugId() : snapshot.drugId);
                item.setLotId(snapshot.lotId);
                item.setLotNumber(snapshot.lotNumber);
                item.setSystemQuantity(snapshot.currentQuantity);
                item.setReason(reqItem.getReason());

                if (reqItem.getCountedQuantity() != null) {
                    validateNonNegative(reqItem.getCountedQuantity(), "countedQuantity");
                    item.setCountedQuantity(reqItem.getCountedQuantity());
                    item.setDiscrepancy(reqItem.getCountedQuantity() - snapshot.currentQuantity);
                } else {
                    item.setCountedQuantity(null);
                    item.setDiscrepancy(0);
                }
                items.add(item);
            }
        } else {
            List<BranchLotSnapshot> snapshots = stocktakeRepository.findBranchLotSnapshots(request.getBranchId());
            for (BranchLotSnapshot snapshot : snapshots) {
                StocktakeItem item = new StocktakeItem();
                item.setDrugId(snapshot.drugId);
                item.setLotId(snapshot.lotId);
                item.setLotNumber(snapshot.lotNumber);
                item.setSystemQuantity(snapshot.currentQuantity);
                item.setCountedQuantity(null);
                item.setDiscrepancy(0);
                items.add(item);
            }
        }

        stocktake.setItems(items);
        return stocktakeRepository.save(stocktake);
    }

    /**
     * Lấy danh sách phiếu kiểm kê theo bộ lọc chi nhánh và trạng thái.
     */
    public List<Stocktake> getStocktakes(Long branchId, String status) {
        return stocktakeRepository.findAll(branchId, status);
    }

    /**
     * Lấy chi tiết một phiếu kiểm kê theo ID.
     */
    public Optional<Stocktake> getStocktakeById(Long id) {
        return stocktakeRepository.findById(id);
    }

    /**
     * Cập nhật số lượng đếm thực tế cho các lô trong phiếu kiểm kê đang mở.
     */
    public Stocktake updateCountedItems(Long stocktakeId, List<StocktakeItemCountRequest> countRequests) {
        if (countRequests == null || countRequests.isEmpty()) {
            throw new IllegalArgumentException("Danh sách dòng kiểm kê cập nhật không được rỗng");
        }

        Stocktake stocktake = stocktakeRepository.findById(stocktakeId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu kiểm kê ID: " + stocktakeId));

        ensureInProgress(stocktake);

        Map<Long, StocktakeItem> itemByLotId = new HashMap<>();
        for (StocktakeItem item : stocktake.getItems()) {
            itemByLotId.put(item.getLotId(), item);
        }

        for (StocktakeItemCountRequest req : countRequests) {
            if (req.getLotId() == null || req.getCountedQuantity() == null) {
                throw new IllegalArgumentException("Mỗi dòng cập nhật cần có lotId và countedQuantity");
            }
            validateNonNegative(req.getCountedQuantity(), "countedQuantity");

            StocktakeItem targetItem = itemByLotId.get(req.getLotId());
            if (targetItem == null) {
                throw new IllegalArgumentException("Lô ID " + req.getLotId() + " không thuộc phiếu kiểm kê #" + stocktakeId);
            }

            targetItem.setCountedQuantity(req.getCountedQuantity());
            targetItem.setDiscrepancy(req.getCountedQuantity() - targetItem.getSystemQuantity());
            if (req.getReason() != null) {
                targetItem.setReason(req.getReason());
            }
        }

        return stocktakeRepository.save(stocktake);
    }

    /**
     * Chốt phiếu kiểm kê: kiểm tra mọi lô đều đã đếm, điều chỉnh tồn kho thực tế và ghi thẻ kho.
     */
    public Stocktake completeStocktake(Long stocktakeId, StocktakeCompleteRequest request) {
        Stocktake stocktake = stocktakeRepository.findById(stocktakeId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu kiểm kê ID: " + stocktakeId));

        ensureInProgress(stocktake);

        if (stocktake.getItems() == null || stocktake.getItems().isEmpty()) {
            throw new IllegalStateException("Phiếu kiểm kê không có dòng dữ liệu nào để hoàn tất");
        }

        // Đảm bảo tất cả các dòng đều đã có số lượng đếm thực tế
        for (StocktakeItem item : stocktake.getItems()) {
            if (item.getCountedQuantity() == null) {
                throw new IllegalStateException("Lô " + item.getLotId() + " chưa có số lượng đếm thực tế");
            }
            validateNonNegative(item.getCountedQuantity(), "countedQuantity");
        }

        Long completedBy = (request != null && request.getCompletedBy() != null)
                ? request.getCompletedBy()
                : stocktake.getCreatedBy();

        if (request != null && request.getNote() != null && !request.getNote().isBlank()) {
            stocktake.setNote(request.getNote());
        }

        // Điều chỉnh tồn kho và ghi thẻ kho cho từng dòng có chênh lệch
        for (StocktakeItem item : stocktake.getItems()) {
            int discrepancy = item.getCountedQuantity() - item.getSystemQuantity();
            item.setDiscrepancy(discrepancy);

            if (discrepancy != 0) {
                int newBalance = stocktakeRepository.adjustBranchLotStock(
                        stocktake.getBranchId(),
                        item.getDrugId(),
                        item.getLotId(),
                        item.getCountedQuantity());

                String ledgerNote = (item.getReason() != null && !item.getReason().isBlank())
                        ? item.getReason()
                        : ("Điều chỉnh kiểm kê phiếu " + stocktake.getStocktakeCode());

                stocktakeRepository.recordStocktakeLedger(
                        stocktake.getBranchId(),
                        item.getDrugId(),
                        item.getLotId(),
                        stocktake.getId(),
                        discrepancy,
                        newBalance,
                        completedBy,
                        ledgerNote);
            }
        }

        stocktake.setStatus(Stocktake.STATUS_COMPLETED);
        stocktake.setCompletedBy(completedBy);
        stocktake.setCompletedAt(Instant.now());

        return stocktakeRepository.save(stocktake);
    }

    private void ensureInProgress(Stocktake stocktake) {
        if (!Stocktake.STATUS_IN_PROGRESS.equals(stocktake.getStatus())) {
            throw new IllegalStateException(
                    "Phiếu kiểm kê #" + stocktake.getId() + " đang ở trạng thái " + stocktake.getStatus() + ", không thể thao tác");
        }
    }

    private void validateNonNegative(int value, String fieldName) {
        if (value < 0) {
            throw new IllegalArgumentException(fieldName + " không được nhỏ hơn 0");
        }
    }

    private String generateStocktakeCode() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String shortRand = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "KK-" + datePart + "-" + shortRand;
    }
}