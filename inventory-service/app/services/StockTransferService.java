package services;

import models.common.PagedResponse;
import models.stockTransfers.StockTransfer;
import models.stockTransfers.StockTransferDto;
import models.stockTransfers.StockTransferItem;
import play.libs.concurrent.HttpExecutionContext;
import repositories.StockTransferRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Tầng Service xử lý nghiệp vụ chuyển kho giữa các chi nhánh (BE-31 / Stock Transfers),
 * ghi nhận xuất kho theo lô; tồn tại chi nhánh nhận chỉ tăng khi xác nhận nhận hàng.
 */
@Singleton
public class StockTransferService {

    private final StockTransferRepository transferRepository;
    private final StockLedgerService ledgerService;
    private final HttpExecutionContext httpExecutionContext;

    @Inject
    public StockTransferService(
            StockTransferRepository transferRepository,
            StockLedgerService ledgerService,
            HttpExecutionContext httpExecutionContext
    ) {
        this.transferRepository = transferRepository;
        this.ledgerService = ledgerService;
        this.httpExecutionContext = httpExecutionContext;
    }

    /**
     * Tạo phiếu đang vận chuyển, trừ tồn nguồn và ghi thẻ kho trong cùng transaction.
     */
    public CompletionStage<StockTransferDto> createTransfer(
            int sourceBranchId,
            int targetBranchId,
            String note,
            int userId,
            List<StockTransferItem> items
    ) {
        // Kiểm tra ràng buộc nghiệp vụ trước khi mở transaction
        if (sourceBranchId <= 0 || targetBranchId <= 0) {
            throw new IllegalArgumentException("Chi nhánh xuất/nhận không hợp lệ");
        }
        if (sourceBranchId == targetBranchId) {
            throw new IllegalArgumentException("Chi nhánh xuất và chi nhánh nhận phải khác nhau");
        }
        if (userId <= 0) {
            throw new IllegalArgumentException("Người thực hiện không hợp lệ");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Phiếu chuyển kho phải có ít nhất 1 dòng thuốc");
        }
        if (note != null && note.length() > 300) {
            throw new IllegalArgumentException("Ghi chú không được vượt quá 300 ký tự");
        }
        Set<Integer> lotIds = new HashSet<>();
        for (StockTransferItem item : items) {
            if (item == null) {
                throw new IllegalArgumentException("Dòng chuyển kho không được để trống");
            }
            if (item.getDrugId() == null || item.getDrugId() <= 0) {
                throw new IllegalArgumentException("Mã thuốc (drugId) không hợp lệ");
            }
            if (item.getLotId() == null || item.getLotId() <= 0) {
                throw new IllegalArgumentException("Mã lô thuốc (lotId) không hợp lệ");
            }
            if (item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new IllegalArgumentException("Số lượng chuyển phải lớn hơn 0");
            }
            if (!lotIds.add(item.getLotId())) {
                throw new IllegalArgumentException("Không được lặp lại lô thuốc trong cùng phiếu chuyển");
            }
        }

        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = transferRepository.getDatabase().getConnection()) {
                boolean prevAutoCommit = conn.getAutoCommit();
                conn.setAutoCommit(false);

                try {
                    LocalDateTime now = LocalDateTime.now();
                    String transferCode = "TF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 27);
                    long transferId = transferRepository.createInTransitTransfer(
                            conn, transferCode, sourceBranchId, targetBranchId, userId, null, note, items
                    );

                    for (StockTransferItem item : items) {
                        int qty = item.getQuantity();
                        StockTransferRepository.LotStockChange sourceChange = transferRepository.debitSourceLot(
                                conn, sourceBranchId, item.getDrugId(), item.getLotId(), qty
                        );
                        ledgerService.recordMovement(
                                conn,
                                sourceBranchId,
                                item.getDrugId(),
                                item.getLotId(),
                                "TRANSFER_OUT",
                                BigDecimal.valueOf(-qty),
                                sourceChange.balanceAfter,
                                sourceChange.unitCost,
                                "TRANSFER",
                                transferId,
                                transferCode,
                                note != null ? note : "Chuyển kho đến chi nhánh #" + targetBranchId,
                                userId
                        );
                    }

                    conn.commit();
                    conn.setAutoCommit(prevAutoCommit);

                    StockTransferDto dto = new StockTransferDto();
                    dto.id = transferId;
                    dto.transferCode = transferCode;
                    dto.sourceBranchId = sourceBranchId;
                    dto.targetBranchId = targetBranchId;
                    dto.status = "IN_TRANSIT";
                    dto.note = note;
                    dto.createdBy = userId;
                    dto.createdAt = now;
                    dto.items = items;
                    return dto;
                } catch (Exception ex) {
                    try {
                        conn.rollback();
                        conn.setAutoCommit(prevAutoCommit);
                    } catch (SQLException rollbackException) {
                        ex.addSuppressed(rollbackException);
                    }
                    if (ex instanceof RuntimeException) {
                        throw (RuntimeException) ex;
                    }
                    if (ex instanceof SQLException) {
                        throw new RuntimeException("Lỗi SQL khi tạo phiếu chuyển kho", ex);
                    }
                    throw new RuntimeException("Lỗi khi xử lý giao dịch chuyển kho", ex);
                }
            } catch (SQLException e) {
                throw new RuntimeException("Lỗi kết nối cơ sở dữ liệu khi chuyển kho", e);
            }
        }, httpExecutionContext.current());
    }

    /**
     * Tra cứu danh sách phiếu chuyển kho (Stock Transfers) có phân trang.
     */
    public CompletionStage<PagedResponse> listTransfers(
            Integer branchId,
            Integer targetBranchId,
            String status,
            int page,
            int size,
            String sort
    ) {
        String sortOrder = "DESC";
        if (sort != null && sort.contains(",")) {
            String[] parts = sort.split(",");
            if (parts.length > 1) {
                sortOrder = parts[1].trim().toUpperCase();
            }
        }

        final String finalSortOrder = sortOrder;
        return CompletableFuture.supplyAsync(() -> {
            try {
                return transferRepository.findTransfers(
                        branchId, targetBranchId, status, page, size, finalSortOrder
                );
            } catch (SQLException e) {
                throw new RuntimeException("Lỗi truy vấn danh sách chuyển kho", e);
            }
        }, httpExecutionContext.current());
    }

    /**
     * Lấy chi tiết một phiếu chuyển kho theo ID.
     */
    public CompletionStage<Optional<StockTransferDto>> getTransferById(long transferId, Integer branchScope) {
        if (transferId <= 0) {
            throw new IllegalArgumentException("ID phiếu chuyển kho không hợp lệ");
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                return transferRepository.findById(transferId, branchScope);
            } catch (SQLException e) {
                throw new RuntimeException("Lỗi truy vấn chi tiết phiếu chuyển kho", e);
            }
        }, httpExecutionContext.current());
    }

    public CompletionStage<Boolean> updateTransfer(
            long transferId, Integer branchScope, String note) {
        if (transferId <= 0) throw new IllegalArgumentException("ID phiếu chuyển kho không hợp lệ");
        if (note != null && note.length() > 300) {
            throw new IllegalArgumentException("Ghi chú không được vượt quá 300 ký tự");
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                return transferRepository.updateNote(transferId, branchScope, note);
            } catch (SQLException e) {
                throw new RuntimeException("Lỗi cập nhật phiếu chuyển kho", e);
            }
        }, httpExecutionContext.current());
    }

    public CompletionStage<Boolean> cancelTransfer(
            long transferId, Integer branchScope, int actorId) {
        if (transferId <= 0) throw new IllegalArgumentException("ID phiếu chuyển kho không hợp lệ");
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = transferRepository.getDatabase().getConnection()) {
                boolean previousAutoCommit = conn.getAutoCommit();
                conn.setAutoCommit(false);
                try {
                    StockTransferRepository.CancellationData data =
                            transferRepository.lockForCancellation(conn, transferId, branchScope);
                    if (data == null) return false;
                    for (StockTransferItem item : data.items) {
                        StockTransferRepository.LotStockChange restored =
                                transferRepository.restoreSourceLot(
                                        conn, data.sourceBranchId, item.getLotId(), item.getQuantity());
                        ledgerService.recordMovement(
                                conn,
                                data.sourceBranchId,
                                restored.drugId,
                                item.getLotId(),
                                "TRANSFER_CANCEL",
                                BigDecimal.valueOf(item.getQuantity()),
                                restored.balanceAfter,
                                restored.unitCost,
                                "TRANSFER",
                                transferId,
                                data.transferCode,
                                "Hủy phiếu chuyển kho",
                                actorId);
                    }
                    if (!transferRepository.markCancelled(conn, transferId)) {
                        throw new IllegalStateException("Phiếu chuyển kho đã thay đổi");
                    }
                    conn.commit();
                    conn.setAutoCommit(previousAutoCommit);
                    return true;
                } catch (Exception e) {
                    conn.rollback();
                    conn.setAutoCommit(previousAutoCommit);
                    if (e instanceof RuntimeException) throw (RuntimeException) e;
                    throw new RuntimeException("Lỗi hủy phiếu chuyển kho", e);
                }
            } catch (SQLException e) {
                throw new RuntimeException("Lỗi kết nối cơ sở dữ liệu khi hủy chuyển kho", e);
            }
        }, httpExecutionContext.current());
    }
}