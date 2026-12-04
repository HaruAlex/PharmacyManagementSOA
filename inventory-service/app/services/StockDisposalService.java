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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * [BE-74] Service nghiệp vụ xử lý phiếu hủy thuốc hết hạn hoặc hư hỏng.
 * Kiểm tra lý do & số lượng hủy, trừ tồn kho lô thuốc và bàn giao Disposals + DisposalDetails.
 */
@Singleton
public class StockDisposalService {

    private final DisposalRepository disposalRepository;

    @Inject
    public StockDisposalService(DisposalRepository disposalRepository) {
        this.disposalRepository = disposalRepository;
    }

    /**
     * Tạo phiếu hủy thuốc hết hạn hoặc hư hỏng và trả về kết quả bàn giao
     * gồm phiếu hủy (disposal) và danh sách chi tiết hủy (details).
     */
    public DisposalResult createDisposal(DisposalCreateRequest request) {
        // Kiểm tra dữ liệu đầu vào cơ bản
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
            throw new IllegalArgumentException("Lý do hủy thuốc (hết hạn hoặc hư hỏng) là bắt buộc");
        }
        if (request.getDetails() == null || request.getDetails().isEmpty()) {
            throw new IllegalArgumentException("Phiếu hủy phải có ít nhất một dòng lô thuốc");
        }

        Instant now = Instant.now();
        String headerReason = request.getReason().trim();

        // Khởi tạo entity phiếu hủy (Disposals)
        Disposal disposal = new Disposal();
        disposal.setDisposalCode(generateDisposalCode());
        disposal.setBranchId(request.getBranchId());
        disposal.setReason(headerReason);
        disposal.setNote(request.getNote());
        disposal.setStatus(Disposal.STATUS_COMPLETED);
        disposal.setCreatedBy(request.getCreatedBy());
        disposal.setCreatedAt(now);

        List<DisposalDetail> preparedDetails = new ArrayList<>();
        int totalDisposedQty = 0;

        for (DisposalCreateRequest.DisposalDetailRequest reqLine : request.getDetails()) {
            if (reqLine == null || reqLine.getLotId() == null || reqLine.getLotId() <= 0) {
                throw new IllegalArgumentException("lotId trong dòng chi tiết hủy không hợp lệ");
            }
            if (reqLine.getQuantity() <= 0) {
                throw new IllegalArgumentException("Số lượng hủy phải lớn hơn 0 cho lô " + reqLine.getLotId());
            }

            // Lấy tồn hiện tại của lô tại chi nhánh
            LotStockSnapshot snapshot = disposalRepository
                    .findLotStock(request.getBranchId(), reqLine.getLotId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Không tìm thấy lô " + reqLine.getLotId() + " tại chi nhánh " + request.getBranchId()));

            int beforeQty = snapshot.currentQuantity;
            int disposeQty = reqLine.getQuantity();
            int afterQty = beforeQty - disposeQty;

            // Không cho phép hủy vượt quá số lượng tồn hiện có của lô
            if (afterQty < 0) {
                throw new IllegalArgumentException(
                        "Số lượng hủy (" + disposeQty + ") vượt quá tồn hiện tại (" + beforeQty + ") của lô " + reqLine.getLotId());
            }

            String lineReason = (reqLine.getDisposalReason() != null && !reqLine.getDisposalReason().isBlank())
                    ? reqLine.getDisposalReason().trim()
                    : headerReason;

            Long resolvedDrugId = reqLine.getDrugId() != null ? reqLine.getDrugId() : snapshot.drugId;
            String resolvedLotNumber = (reqLine.getLotNumber() != null && !reqLine.getLotNumber().isBlank())
                    ? reqLine.getLotNumber().trim()
                    : snapshot.lotNumber;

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

            // Trừ tồn kho của lô thuốc tại chi nhánh
            disposalRepository.updateLotStock(
                    request.getBranchId(),
                    resolvedDrugId,
                    reqLine.getLotId(),
                    afterQty
            );

            totalDisposedQty += disposeQty;
        }

        disposal.setTotalQuantity(totalDisposedQty);
        disposal.setDetails(preparedDetails);

        Disposal savedDisposal = disposalRepository.saveDisposal(disposal);
        List<DisposalDetail> savedDetails = disposalRepository.findDetailsByDisposalId(savedDisposal.getId());

        return new DisposalResult(savedDisposal, savedDetails);
    }

    public Optional<Disposal> getDisposalById(Long disposalId) {
        return disposalRepository.findById(disposalId);
    }

    public List<Disposal> getDisposalsByBranch(Long branchId) {
        return disposalRepository.findByBranchId(branchId);
    }

    private String generateDisposalCode() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String randomSuffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "HUY-" + datePart + "-" + randomSuffix;
    }
}