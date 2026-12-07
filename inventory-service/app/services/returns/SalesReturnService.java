package services.returns;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.inject.Inject;
import javax.inject.Singleton;
import models.returns.SalesReturnLineRequest;
import models.returns.SalesReturnLineResult;
import models.returns.SalesReturnRequest;
import models.returns.SalesReturnResponse;
import models.returns.StockLedgerEntry;
import repositories.returns.SalesReturnRepository;

/**
 * Service xu ly BE-75: Hoan ton cho Sales va ghi but toan Stock Ledger.
 * Dam bao kiem tra du lieu dau vao, chong hoan trung lap, cong ton lo va ghi so cai.
 */
@Singleton
public class SalesReturnService {

    private static final String MOVEMENT_SALES_RETURN = "SALES_RETURN";
    private static final String REFERENCE_TYPE_SALES_RETURN = "SALES_RETURN";

    private final SalesReturnRepository repository;

    @Inject
    public SalesReturnService(SalesReturnRepository repository) {
        this.repository = repository;
    }

    public SalesReturnResponse processSalesReturn(SalesReturnRequest request) {
        validateRequest(request);

        // Neu da tung xu ly voi cung idempotencyKey thi tra lai ket qua truoc do
        String idempotencyKey = normalizeIdempotencyKey(request);
        if (idempotencyKey != null) {
            Optional<SalesReturnResponse> existing = repository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                SalesReturnResponse prev = existing.get();
                return new SalesReturnResponse(
                        prev.getReturnCode(),
                        prev.getSalesOrderId(),
                        prev.getBranchId(),
                        prev.getStatus(),
                        true,
                        prev.getTotalReturnedQuantity(),
                        prev.getProcessedAt(),
                        prev.getLines(),
                        prev.getLedgerEntries()
                );
            }
        }

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Instant now = Instant.now();

        String returnCode = (request.getReturnCode() != null && !request.getReturnCode().isBlank())
                ? request.getReturnCode().trim()
                : "RTN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        String referenceId = (request.getSalesOrderId() != null && !request.getSalesOrderId().isBlank())
                ? request.getSalesOrderId().trim()
                : returnCode;

        String actor = (request.getPerformedBy() != null && !request.getPerformedBy().isBlank())
                ? request.getPerformedBy().trim()
                : "SALES_SYSTEM";

        List<SalesReturnLineResult> lineResults = new ArrayList<>();
        List<StockLedgerEntry> createdLedgers = new ArrayList<>();
        long totalReturnedQty = 0L;

        for (SalesReturnLineRequest line : request.getItems()) {
            validateLine(line, today);

            String normalizedLot = (line.getLotNumber() == null || line.getLotNumber().isBlank())
                    ? "DEFAULT"
                    : line.getLotNumber().trim();

            long qty = line.getQuantity();
            // 1. Lay ton lo truoc khi hoan va cong them so luong hoan vao lo
            long balanceBefore = repository.getBatchQuantity(request.getBranchId(), line.getDrugId(), normalizedLot);
            long balanceAfter = repository.addBatchQuantity(request.getBranchId(), line.getDrugId(), normalizedLot, qty);

            BigDecimal cost = (line.getUnitCost() == null || line.getUnitCost().compareTo(BigDecimal.ZERO) < 0)
                    ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                    : line.getUnitCost().setScale(2, RoundingMode.HALF_UP);

            // 2. Tao va ghi but toan Stock Ledger cho giao dich hoan ton
            String ledgerId = "LDG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            StockLedgerEntry ledgerEntry = new StockLedgerEntry(
                    ledgerId,
                    MOVEMENT_SALES_RETURN,
                    REFERENCE_TYPE_SALES_RETURN,
                    referenceId,
                    request.getBranchId(),
                    line.getDrugId(),
                    line.getDrugCode(),
                    line.getDrugName(),
                    normalizedLot,
                    qty,
                    balanceBefore,
                    balanceAfter,
                    cost,
                    actor,
                    now
            );
            repository.appendLedgerEntry(ledgerEntry);
            createdLedgers.add(ledgerEntry);

            lineResults.add(new SalesReturnLineResult(
                    line.getDrugId(),
                    line.getDrugCode(),
                    line.getDrugName(),
                    normalizedLot,
                    qty,
                    balanceBefore,
                    balanceAfter,
                    ledgerId
            ));

            totalReturnedQty += qty;
        }

        SalesReturnResponse response = new SalesReturnResponse(
                returnCode,
                request.getSalesOrderId(),
                request.getBranchId(),
                "COMPLETED",
                false,
                totalReturnedQty,
                now,
                lineResults,
                createdLedgers
        );

        if (idempotencyKey != null) {
            repository.saveIdempotentResponse(idempotencyKey, response);
        }

        return response;
    }

    public List<StockLedgerEntry> getLedgerByReferenceId(String referenceId) {
        if (referenceId == null || referenceId.isBlank()) {
            throw new IllegalArgumentException("referenceId khong duoc de trong");
        }
        return repository.findLedgerByReferenceId(referenceId.trim());
    }

    private void validateRequest(SalesReturnRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Du lieu yeu cau hoan ton khong duoc rong");
        }
        if (request.getBranchId() == null || request.getBranchId() <= 0) {
            throw new IllegalArgumentException("branchId phai la so nguyen duong");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("Danh sach thuoc hoan ton khong duoc rong");
        }
    }

    private void validateLine(SalesReturnLineRequest line, LocalDate today) {
        if (line == null) {
            throw new IllegalArgumentException("Dong thuoc hoan ton khong duoc null");
        }
        if (line.getDrugId() == null || line.getDrugId() <= 0) {
            throw new IllegalArgumentException("drugId phai la so nguyen duong");
        }
        if (line.getQuantity() <= 0) {
            throw new IllegalArgumentException("So luong hoan ton phai lon hon 0");
        }
        // Khong cho phep hoan ton thuoc da het han su dung
        if (line.getExpiryDate() != null && line.getExpiryDate().isBefore(today)) {
            throw new IllegalArgumentException("Khong the hoan ton lo thuoc da het han su dung: " + line.getLotNumber());
        }
    }

    private String normalizeIdempotencyKey(SalesReturnRequest request) {
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            return request.getIdempotencyKey().trim();
        }
        if (request.getReturnCode() != null && !request.getReturnCode().isBlank()) {
            return "RETURN_CODE:" + request.getReturnCode().trim();
        }
        return null;
    }
}