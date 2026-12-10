package services.returns;

import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.math.BigDecimal;
import java.math.RoundingMode;
import javax.inject.Inject;
import javax.inject.Singleton;
import models.returns.SalesReturnLineRequest;
import models.returns.SalesReturnRequest;
import models.returns.SalesReturnResponse;
import models.returns.StockLedgerEntry;
import repositories.returns.SalesReturnRepository;

/**
 * Service xu ly BE-75; transaction va idempotency duoc repository bao dam.
 */
@Singleton
public class SalesReturnService {

    private final SalesReturnRepository repository;

    @Inject
    public SalesReturnService(SalesReturnRepository repository) {
        this.repository = repository;
    }

    public SalesReturnResponse processSalesReturn(SalesReturnRequest request) {
        validateRequest(request);
        return repository.processSalesReturn(request);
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
        parsePositiveLong(request.getSalesOrderId(), "salesOrderId phai la InvoiceId so nguyen duong");
        parsePositiveInt(request.getPerformedBy(), "performedBy phai la UserId so nguyen duong");
        if (request.getReturnCode() == null
                || !request.getReturnCode().trim().matches("[A-Za-z0-9._-]{1,30}")) {
            throw new IllegalArgumentException("returnCode chi duoc gom ky tu chu, so, dau cham, gach ngang va gach duoi");
        }
        if (request.getNote() == null || request.getNote().isBlank()
                || request.getNote().trim().length() > 300) {
            throw new IllegalArgumentException("note bat buoc de luu ly do hoan tra");
        }
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()
                && !request.getReturnCode().trim().equals(request.getIdempotencyKey().trim())) {
            throw new IllegalArgumentException("Idempotency-Key phai trung voi returnCode");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("Danh sach thuoc hoan ton khong duoc rong");
        }
        Set<Long> requestedLots = new HashSet<>();
        for (SalesReturnLineRequest line : request.getItems()) {
            if (line == null || line.getInvoiceDetailLotId() == null
                    || line.getInvoiceDetailLotId() <= 0 || line.getQuantityBase() == null
                    || line.getQuantityBase().signum() <= 0
                    || !requestedLots.add(line.getInvoiceDetailLotId())) {
                throw new IllegalArgumentException(
                        "Moi dong can co invoiceDetailLotId duy nhat va quantityBase duong");
            }
            try {
                BigDecimal normalized = line.getQuantityBase().setScale(2, RoundingMode.UNNECESSARY);
                if (normalized.precision() > 18) {
                    throw new ArithmeticException("precision exceeds DECIMAL(18,2)");
                }
                line.setQuantityBase(normalized);
            } catch (ArithmeticException ex) {
                throw new IllegalArgumentException("quantityBase phai co toi da 2 chu so thap phan", ex);
            }
        }
    }

    private long parsePositiveLong(String value, String message) {
        try {
            long parsed = Long.parseLong(value == null ? "" : value.trim());
            if (parsed > 0) return parsed;
        } catch (NumberFormatException ignored) {
            // Report the contract validation error below.
        }
        throw new IllegalArgumentException(message);
    }

    private int parsePositiveInt(String value, String message) {
        try {
            int parsed = Integer.parseInt(value == null ? "" : value.trim());
            if (parsed > 0) return parsed;
        } catch (NumberFormatException ignored) {
            // Report the contract validation error below.
        }
        throw new IllegalArgumentException(message);
    }
}