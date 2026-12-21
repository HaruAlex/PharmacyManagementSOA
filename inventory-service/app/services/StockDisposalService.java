package services;

import models.disposals.Disposal;
import models.disposals.DisposalCreateRequest;
import models.disposals.DisposalDetail;
import models.disposals.DisposalResult;
import repositories.disposals.DisposalRepository;
import repositories.disposals.DisposalRepository.LotStockSnapshot;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * [BE-74] Service nghiệp vụ xử lý phiếu hủy thuốc hết hạn hoặc hư hỏng.
 * Kiểm tra lý do & số lượng hủy, trừ tồn kho lô thuốc và bàn giao Disposals + DisposalDetails.
 * 
 * Cải thiện:
 * - Phát hiện lotId trùng lặp trong cùng request
 * - Validate disposal reason theo enum (EXPIRED, DAMAGED)
 * - Luôn dùng drugId từ snapshot, không tin client
 * - Tính dồn số lượng hủy cho cùng lô
 * - Validate input cho các phương thức getter
 */
@Singleton
public class StockDisposalService {

    private final DisposalRepository disposalRepository;

    // Enum lý do hủy được phép
    public enum DisposalReason {
        EXPIRED("Hết hạn"),
        DAMAGED("Hư hỏng");

        private final String description;

        DisposalReason(String description) {
            this.description = description;
        }

        public static DisposalReason fromString(String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            try {
                return DisposalReason.valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        public String getDescription() {
            return description;
        }
    }

    @Inject
    public StockDisposalService(DisposalRepository disposalRepository) {
        this.disposalRepository = disposalRepository;
    }

    /**
     * Tạo phiếu hủy thuốc hết hạn hoặc hư hỏng và trả về kết quả bàn giao
     * gồm phiếu hủy (disposal) và danh sách chi tiết hủy (details).
     * 
     * Quy trình:
     * 1. Validate dữ liệu đầu vào
     * 2. Kiểm tra disposal reason (EXPIRED | DAMAGED)
     * 3. Phát hiện lotId trùng lặp
     * 4. Lấy snapshot tồn kho cho tất cả lô
     * 5. Tính toán tồn sau, kiểm tra không vượt quá
     * 6. Tạo detail với drugId từ snapshot
     * 7. Lưu disposal + cập nhật tồn kho
     * 
     * @param request DisposalCreateRequest chứa chi tiết hủy
     * @return DisposalResult chứa disposal đã lưu và danh sách details
     * @throws IllegalArgumentException nếu dữ liệu không hợp lệ
     */
    public DisposalResult createDisposal(DisposalCreateRequest request) {
        // ============ PHASE 1: Validate đầu vào ============
        validateRequest(request);

        Instant now = Instant.now();
        String headerReason = request.getReason().trim();
        
        // Validate disposal reason
        DisposalReason disposalReason = DisposalReason.fromString(headerReason);
        if (disposalReason == null) {
            throw new IllegalArgumentException(
                    "Lý do hủy không hợp lệ. Chỉ được: EXPIRED (Hết hạn), DAMAGED (Hư hỏng). " +
                    "Nhận được: " + headerReason);
        }

        // ============ PHASE 2: Kiểm tra lotId không được trùng lặp ============
        validateNoDuplicateLotIds(request.getDetails());
        
        // ============ PHASE 3: Lấy snapshot tồn kho cho tất cả lô ============
        Map<Long, LotStockSnapshot> snapshots = new HashMap<>();
        Map<Long, Integer> totalDisposedByLot = new HashMap<>();

        for (DisposalCreateRequest.DisposalDetailRequest reqLine : request.getDetails()) {
            if (!snapshots.containsKey(reqLine.getLotId())) {
                LotStockSnapshot snapshot = disposalRepository
                        .findLotStock(request.getBranchId(), reqLine.getLotId())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Không tìm thấy lô " + reqLine.getLotId() + 
                                " tại chi nhánh " + request.getBranchId()));
                snapshots.put(reqLine.getLotId(), snapshot);
                totalDisposedByLot.put(reqLine.getLotId(), 0);
            }
        }

        // ============ PHASE 4: Tính toán và xác thực tồn kho ============
        List<DisposalDetail> preparedDetails = new ArrayList<>();
        int totalDisposedQty = 0;

        for (DisposalCreateRequest.DisposalDetailRequest reqLine : request.getDetails()) {
            LotStockSnapshot snapshot = snapshots.get(reqLine.getLotId());
            int disposeQty = reqLine.getQuantity();

            // Cộng dồn số lượng hủy cho lô (tránh cập nhật sai khi có nhiều detail cho 1 lô)
            int alreadyDisposed = totalDisposedByLot.get(reqLine.getLotId());
            int totalForThisLot;
            try {
                totalForThisLot = Math.addExact(alreadyDisposed, disposeQty);
                totalDisposedQty = Math.addExact(totalDisposedQty, disposeQty);
            } catch (ArithmeticException e) {
                throw new IllegalArgumentException("Tổng số lượng hủy vượt giới hạn hỗ trợ");
            }

            int beforeQty = snapshot.currentQuantity;
            int afterQty = beforeQty - totalForThisLot;

            // Không cho phép hủy vượt quá tồn hiện có
            if (afterQty < 0) {
                throw new IllegalArgumentException(
                        "Tổng số lượng hủy (" + totalForThisLot + 
                        ") vượt quá tồn hiện tại (" + beforeQty + 
                        ") của lô " + reqLine.getLotId());
            }

            // Dùng drugId từ snapshot, KHÔNG tin client
            Long resolvedDrugId = snapshot.drugId;
            String resolvedLotNumber = snapshot.lotNumber;

            String lineReason = (reqLine.getDisposalReason() != null && 
                                !reqLine.getDisposalReason().isBlank())
                    ? reqLine.getDisposalReason().trim()
                    : headerReason;

            // Tạo dòng DisposalDetail
            DisposalDetail detail = new DisposalDetail();
            detail.setDrugId(resolvedDrugId);
            detail.setLotId(reqLine.getLotId());
            detail.setLotNumber(resolvedLotNumber);
            detail.setBeforeQuantity(beforeQty);
            detail.setQuantity(disposeQty);
            detail.setAfterQuantity(afterQty);
            detail.setDisposalReason(lineReason);
            detail.setNote(reqLine.getNote());
            detail.setCreatedAt(now);
            preparedDetails.add(detail);

            totalDisposedByLot.put(reqLine.getLotId(), totalForThisLot);
        }

        // ============ PHASE 5: Khởi tạo phiếu hủy ============
        Disposal disposal = new Disposal();
        disposal.setDisposalCode(generateDisposalCode());
        disposal.setBranchId(request.getBranchId());
        disposal.setReason(headerReason);
        disposal.setNote(request.getNote());
        disposal.setStatus(Disposal.STATUS_COMPLETED);
        disposal.setCreatedBy(request.getCreatedBy());
        disposal.setCreatedAt(now);
        disposal.setTotalQuantity(totalDisposedQty);
        disposal.setDetails(preparedDetails);

        // Lưu phiếu, chi tiết, thẻ kho và trừ tồn trong một transaction ở repository.
        return disposalRepository.commitDisposal(disposal);
    }

    public Optional<Disposal> getDisposalById(Long disposalId) {
        return getDisposalById(disposalId, null);
    }

    public Optional<Disposal> getDisposalById(Long disposalId, Long branchScope) {
        if (disposalId == null || disposalId <= 0) {
            throw new IllegalArgumentException("disposalId không hợp lệ");
        }
        return disposalRepository.findById(disposalId, branchScope);
    }

    public Disposal approveDisposal(Long id, Long branchScope, Long actorId) {
        return disposalRepository.approveDisposal(id, branchScope, actorId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu hủy #" + id));
    }

    public Disposal cancelDisposal(Long id, Long branchScope, Long actorId) {
        return disposalRepository.cancelDisposal(id, branchScope, actorId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu hủy #" + id));
    }

    public Disposal markDisposed(Long id, Long branchScope, Long actorId) {
        return disposalRepository.markDisposed(id, branchScope, actorId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu hủy #" + id));
    }

    public List<Disposal> getDisposalsByBranch(Long branchId) {
        if (branchId != null && branchId <= 0) {
            throw new IllegalArgumentException("branchId không hợp lệ");
        }
        return disposalRepository.findByBranchId(branchId);
    }

    // ============ Private helper methods ============

    /**
     * Validate dữ liệu đầu vào request
     */
    private void validateRequest(DisposalCreateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Payload phiếu hủy thuốc không được để trống");
        }
        if (request.getBranchId() == null || request.getBranchId() <= 0) {
            throw new IllegalArgumentException("branchId không hợp lệ");
        }
        if (request.getCreatedBy() == null || request.getCreatedBy() <= 0) {
            throw new IllegalArgumentException("createdBy không hợp lệ");
        }
        if (request.getReason() == null || request.getReason().isBlank()) {
            throw new IllegalArgumentException("Lý do hủy thuốc là bắt buộc");
        }
        if (request.getDetails() == null || request.getDetails().isEmpty()) {
            throw new IllegalArgumentException("Phiếu hủy phải có ít nhất một dòng lô thuốc");
        }

        for (DisposalCreateRequest.DisposalDetailRequest detail : request.getDetails()) {
            if (detail == null) {
                throw new IllegalArgumentException("Dòng chi tiết hủy không được null");
            }
            if (detail.getLotId() == null || detail.getLotId() <= 0) {
                throw new IllegalArgumentException("lotId trong dòng chi tiết hủy không hợp lệ");
            }
            if (detail.getQuantity() <= 0) {
                throw new IllegalArgumentException(
                        "Số lượng hủy phải lớn hơn 0 cho lô " + detail.getLotId());
            }
        }
    }

    /**
     * Kiểm tra không có lotId trùng lặp trong cùng request
     * @throws IllegalArgumentException nếu có lotId trùng
     */
    private void validateNoDuplicateLotIds(List<DisposalCreateRequest.DisposalDetailRequest> details) {
        Set<Long> lotIds = new HashSet<>();
        for (DisposalCreateRequest.DisposalDetailRequest detail : details) {
            if (!lotIds.add(detail.getLotId())) {
                throw new IllegalArgumentException(
                        "Lô " + detail.getLotId() + " xuất hiện nhiều lần trong phiếu hủy. " +
                        "Vui lòng gộp vào một dòng.");
            }
        }
    }

    private String generateDisposalCode() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String randomSuffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "HUY-" + datePart + "-" + randomSuffix;
    }
}