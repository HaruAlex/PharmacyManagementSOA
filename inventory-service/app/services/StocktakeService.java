package services;


import repositories.stocktakes.StocktakeRepository.BranchLotSnapshot;
import models.stocktakes.Stocktake;
import models.stocktakes.StocktakeComparisonResponse;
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
    public Stocktake createStocktake(StocktakeCreateRequest request, Long branchId, Long actorId) {
        if (request == null || branchId == null || actorId == null) {
            throw new IllegalArgumentException("branchId and authenticated actor are required");
        }

        Stocktake stocktake = new Stocktake();
        stocktake.setStocktakeCode(generateStocktakeCode());
        stocktake.setBranchId(branchId);
        stocktake.setStatus(Stocktake.STATUS_IN_PROGRESS);
        stocktake.setNote(request.getNote());
        stocktake.setCreatedBy(actorId);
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
                        .findBranchLotSnapshot(branchId, reqItem.getLotId())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Không tìm thấy lô " + reqItem.getLotId() + " tại chi nhánh " + branchId));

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
            List<BranchLotSnapshot> snapshots = stocktakeRepository.findBranchLotSnapshots(branchId);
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
    public Optional<Stocktake> getStocktakeById(Long id, Long branchScope) {
        return stocktakeRepository.findById(id)
                .filter(stocktake -> branchScope == null || branchScope.equals(stocktake.getBranchId()));
    }

    /**
     * Cập nhật số lượng đếm thực tế cho các lô trong phiếu kiểm kê đang mở.
     */
    public Stocktake updateCountedItems(
            Long stocktakeId, Long branchScope, List<StocktakeItemCountRequest> countRequests) {
        if (countRequests == null || countRequests.isEmpty()) {
            throw new IllegalArgumentException("Danh sách dòng kiểm kê cập nhật không được rỗng");
        }

        Stocktake stocktake = getStocktakeById(stocktakeId, branchScope)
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
    public Stocktake completeStocktake(
            Long stocktakeId, Long branchScope, StocktakeCompleteRequest request, Long actorId) {
        Stocktake stocktake = getStocktakeById(stocktakeId, branchScope)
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

        Long completedBy = actorId;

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

    /**
     * Hủy phiếu kiểm kê đang ở trạng thái DANG_KIEM_KE.
     */
    public void cancelStocktake(Long stocktakeId) {
        Stocktake stocktake = stocktakeRepository.findById(stocktakeId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu kiểm kê ID: " + stocktakeId));

        ensureInProgress(stocktake);

        stocktake.setStatus(Stocktake.STATUS_CANCELLED);
        stocktakeRepository.save(stocktake);
    }

    /**
     * [TEST CONVENIENCE METHOD] Wrapper for creating stocktake from test.
     * Production code should use createStocktake(StocktakeCreateRequest, Long, Long).
     */
    public Long createStocktake(Stocktake stocktake) {
        if (stocktake == null) {
            throw new IllegalArgumentException("Stocktake cannot be null");
        }
        
        // Create minimal request from stocktake
        StocktakeCreateRequest req = new StocktakeCreateRequest();
        req.setNote(stocktake.getNote());
        
        Long branchId = stocktake.getBranchId();
        Long userId = stocktake.getCreatedBy() != null ? stocktake.getCreatedBy() : 1L;
        
        Stocktake created = createStocktake(req, branchId, userId);
        return created.getId();
    }

    /**
     * [BE-72] Hoàn thiện phiếu kiểm kê và trả về bảng so sánh systemQuantity / actualQuantity.
     * Khi chưa có dữ liệu đếm thực tế (countedQuantity == null), mặc định lấy bằng systemQuantity.
     */
    public StocktakeComparisonResponse completeAndCompare(Long stocktakeId, StocktakeCompleteRequest request) {
        Stocktake stocktake = stocktakeRepository.findById(stocktakeId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu kiểm kê ID: " + stocktakeId));

        ensureInProgress(stocktake);

        List<StocktakeItem> items = stocktake.getItems() != null ? stocktake.getItems() : List.of();
        List<StocktakeComparisonResponse.StocktakeComparisonItem> comparisonLines = new ArrayList<>();

        int matchedCount = 0;
        int discrepantCount = 0;
        int sumSystemQty = 0;
        int sumActualQty = 0;

        Long completedBy = (request != null && request.getCompletedBy() != null)
                ? request.getCompletedBy()
                : stocktake.getCreatedBy();

        if (request != null && request.getNote() != null && !request.getNote().isBlank()) {
            stocktake.setNote(request.getNote());
        }

        // Đối chiếu từng dòng giữa tồn hệ thống (systemQuantity) và tồn thực tế (actualQuantity)
        for (StocktakeItem item : items) {
            int sysQty = Math.max(0, item.getSystemQuantity());
            int actQty = item.getCountedQuantity() != null
                    ? Math.max(0, item.getCountedQuantity())
                    : sysQty;
            int diff = actQty - sysQty;

            item.setCountedQuantity(actQty);
            item.setDiscrepancy(diff);

            if (diff != 0) {
                int newBalance = stocktakeRepository.adjustBranchLotStock(
                        stocktake.getBranchId(),
                        item.getDrugId(),
                        item.getLotId(),
                        actQty);

                String ledgerNote = (item.getReason() != null && !item.getReason().isBlank())
                        ? item.getReason()
                        : ("Điều chỉnh kiểm kê phiếu " + stocktake.getStocktakeCode());

                stocktakeRepository.recordStocktakeLedger(
                        stocktake.getBranchId(),
                        item.getDrugId(),
                        item.getLotId(),
                        stocktake.getId(),
                        diff,
                        newBalance,
                        completedBy,
                        ledgerNote);
            }

            StocktakeComparisonResponse.StocktakeComparisonItem line = new StocktakeComparisonResponse.StocktakeComparisonItem();
            line.setItemId(item.getId());
            line.setDrugId(item.getDrugId());
            line.setLotId(item.getLotId());
            line.setLotNumber(item.getLotNumber());
            line.setSystemQuantity(sysQty);
            line.setActualQuantity(actQty);
            line.setDiscrepancy(diff);
            line.setReason(item.getReason());

            if (diff == 0) {
                line.setComparisonStatus("KHOP");
                matchedCount++;
            } else if (diff < 0) {
                line.setComparisonStatus("THIEU");
                discrepantCount++;
            } else {
                line.setComparisonStatus("THUA");
                discrepantCount++;
            }

            sumSystemQty += sysQty;
            sumActualQty += actQty;
            comparisonLines.add(line);
        }

        stocktake.setStatus(Stocktake.STATUS_COMPLETED);
        stocktake.setCompletedBy(completedBy);
        stocktake.setCompletedAt(Instant.now());
        Stocktake saved = stocktakeRepository.save(stocktake);

        StocktakeComparisonResponse response = new StocktakeComparisonResponse();
        response.setStocktakeId(saved.getId());
        response.setStocktakeCode(saved.getStocktakeCode());
        response.setBranchId(saved.getBranchId());
        response.setStatus(saved.getStatus());
        response.setCompletedBy(saved.getCompletedBy());
        response.setCompletedAt(saved.getCompletedAt());
        response.setTotalItems(comparisonLines.size());
        response.setMatchedItems(matchedCount);
        response.setDiscrepantItems(discrepantCount);
        response.setTotalSystemQuantity(sumSystemQty);
        response.setTotalActualQuantity(sumActualQty);
        response.setTotalDiscrepancy(sumActualQty - sumSystemQty);
        response.setItems(comparisonLines);

        return response;
    }
}
