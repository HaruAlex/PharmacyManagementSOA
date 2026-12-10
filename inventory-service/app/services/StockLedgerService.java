package services;

import models.common.PagedResponse;
import models.stockLedger.StockLedger;
import models.stockLedger.StockLedgerType;
import play.libs.concurrent.HttpExecutionContext;
import repositories.StockLedgerRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Tầng Service xử lý quy tắc nghiệp vụ thẻ kho (FR-KH-03 / BE-68)
 * và thực thi truy vấn bất đồng bộ trên HttpExecutionContext.
 */
@Singleton
public class StockLedgerService {

    // Danh sách loại biến động kho hợp lệ
    public static final Set<String> VALID_MOVEMENT_TYPES = StockLedgerType.acceptedCodes();

    private final StockLedgerRepository ledgerRepository;
    private final HttpExecutionContext httpExecutionContext;

    @Inject
    public StockLedgerService(StockLedgerRepository ledgerRepository, HttpExecutionContext httpExecutionContext) {
        this.ledgerRepository = ledgerRepository;
        this.httpExecutionContext = httpExecutionContext;
    }

    /**
     * Ghi nhận biến động tồn kho trong cùng transaction của nghiệp vụ gọi.
     */
    public Long recordMovement(
            Connection conn,
            int branchId,
            int drugId,
            int lotId,
            String movementType,
            int quantityChange,
            int balanceAfter,
            BigDecimal unitCost,
            String referenceType,
            Long referenceId,
            String referenceCode,
            String note,
            int userId
    ) throws SQLException {
        return recordMovement(
                conn, branchId, drugId, lotId, movementType,
                BigDecimal.valueOf(quantityChange), BigDecimal.valueOf(balanceAfter),
                unitCost, referenceType, referenceId, referenceCode, note, userId
        );
    }

    public Long recordMovement(
            Connection conn,
            int branchId,
            int drugId,
            int lotId,
            String movementType,
            BigDecimal quantityChange,
            BigDecimal balanceAfter,
            BigDecimal unitCost,
            String referenceType,
            Long referenceId,
            String referenceCode,
            String note,
            int userId
    ) throws SQLException {
        if (!StockLedgerType.isValid(movementType)) {
            throw new IllegalArgumentException("Loại biến động kho không hợp lệ: " + movementType);
        }
        if (quantityChange == null || quantityChange.signum() == 0) {
            throw new IllegalArgumentException("Số lượng biến động kho phải khác 0");
        }
        if (balanceAfter == null || balanceAfter.signum() < 0) {
            throw new IllegalArgumentException("Tồn sau biến động không được âm");
        }
        if (referenceType == null || referenceType.isBlank() || referenceId == null) {
            throw new IllegalArgumentException("Chứng từ tham chiếu bắt buộc phải có loại và ID");
        }
        if (referenceType.length() > 25) {
            throw new IllegalArgumentException("Loại chứng từ tham chiếu không được vượt quá 25 ký tự");
        }
        if (referenceCode != null && referenceCode.length() > 60) {
            throw new IllegalArgumentException("Mã chứng từ tham chiếu không được vượt quá 60 ký tự");
        }
        if (note != null && note.length() > 300) {
            throw new IllegalArgumentException("Ghi chú biến động kho không được vượt quá 300 ký tự");
        }

        StockLedger ledger = new StockLedger();
        ledger.setBranchId(branchId);
        ledger.setDrugId(drugId);
        ledger.setLotId(lotId);
        ledger.setMovementType(StockLedgerType.toDatabaseCode(movementType));
        ledger.setQuantityChange(quantityChange);
        ledger.setBalanceAfter(balanceAfter);
        ledger.setUnitCost(unitCost);
        ledger.setReferenceType(referenceType);
        ledger.setReferenceId(referenceId);
        ledger.setReferenceCode(referenceCode);
        ledger.setNote(note);
        ledger.setCreatedBy(userId);
        ledger.setCreatedAt(LocalDateTime.now());

        return ledgerRepository.insert(conn, ledger);
    }

    /**
     * Kiểm tra tham số bộ lọc, thứ tự sắp xếp và truy vấn thẻ kho bất đồng bộ.
     */
    public CompletionStage<PagedResponse> getStockLedger(
            Integer branchId,
            Integer drugId,
            Integer lotId,
            String type,
            String fromStr,
            String toStr,
            int page,
            int size,
            String sort
    ) {
        LocalDateTime fromDate = parseStartDate(fromStr);
        LocalDateTime toDate = parseEndDate(toStr);

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("Tham số 'from' không được lớn hơn 'to'");
        }

        if (type != null && !type.isBlank() && !StockLedgerType.isValid(type)) {
            throw new IllegalArgumentException("Loại biến động 'type' không hợp lệ");
        }

        String sortOrder = resolveSortOrder(sort);

        return CompletableFuture.supplyAsync(() -> {
            try {
                return ledgerRepository.findLedger(
                        branchId, drugId, lotId, type, fromDate, toDate, page, size, sortOrder
                );
            } catch (SQLException e) {
                throw new RuntimeException("Lỗi truy vấn cơ sở dữ liệu thẻ kho", e);
            }
        }, httpExecutionContext.current());
    }

    private String resolveSortOrder(String sort) {
        if (sort == null || sort.isBlank()) {
            return "DESC";
        }
        String[] parts = sort.split(",");
        String direction = parts.length > 1 ? parts[1].trim().toUpperCase() : parts[0].trim().toUpperCase();
        if ("ASC".equals(direction) || "DESC".equals(direction)) {
            return direction;
        }
        throw new IllegalArgumentException("Tham số 'sort' không hợp lệ (chỉ hỗ trợ asc hoặc desc)");
    }

    private LocalDateTime parseStartDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return null;
        try {
            if (dateStr.length() == 10) {
                return LocalDate.parse(dateStr).atStartOfDay();
            }
            return LocalDateTime.parse(dateStr);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Định dạng ngày 'from' không hợp lệ (dùng yyyy-MM-dd hoặc ISO-8601)");
        }
    }

    private LocalDateTime parseEndDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return null;
        try {
            if (dateStr.length() == 10) {
                return LocalDate.parse(dateStr).atTime(LocalTime.MAX);
            }
            return LocalDateTime.parse(dateStr);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Định dạng ngày 'to' không hợp lệ (dùng yyyy-MM-dd hoặc ISO-8601)");
        }
    }
}