package services;

import models.stockTransfers.ReceiveTransferRequest;
import models.stockTransfers.ReceiveTransferResponse;
import play.libs.concurrent.HttpExecutionContext;
import repositories.StockTransferReceiveRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Service kiểm tra dữ liệu và ghi nhận chênh lệch khi nhận hàng chuyển kho (BE-69).
 */
@Singleton
public class StockTransferReceiveService {

    private final StockTransferReceiveRepository receiveRepository;
    private final StockLedgerService ledgerService;
    private final HttpExecutionContext httpExecutionContext;

    @Inject
    public StockTransferReceiveService(
            StockTransferReceiveRepository receiveRepository,
            StockLedgerService ledgerService,
            HttpExecutionContext httpExecutionContext
    ) {
        this.receiveRepository = receiveRepository;
        this.ledgerService = ledgerService;
        this.httpExecutionContext = httpExecutionContext;
    }

    /**
     * Ghi nhận số thực nhận, số thiếu/hỏng và lý do cho phiếu chuyển kho.
     */
    public CompletionStage<ReceiveTransferResponse> receiveWithDiscrepancy(
            int branchId,
            long transferId,
            int userId,
            ReceiveTransferRequest request
    ) {
        if (branchId <= 0 || userId <= 0) {
            throw new IllegalArgumentException("Chi nhánh nhận hoặc người thực hiện không hợp lệ");
        }
        validateRequest(transferId, request);

        return CompletableFuture.supplyAsync(() -> {
            try {
                return receiveRepository.recordReceiptDiscrepancy(
                        branchId, transferId, userId, request, ledgerService
                );
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException("Lỗi cơ sở dữ liệu khi ghi nhận chênh lệch nhận hàng chuyển kho", e);
            }
        }, httpExecutionContext.current());
    }

    private void validateRequest(long transferId, ReceiveTransferRequest request) {
        if (transferId <= 0) {
            throw new IllegalArgumentException("Mã phiếu chuyển kho (transferId) không hợp lệ");
        }
        if (request == null || request.items == null || request.items.isEmpty()) {
            throw new IllegalArgumentException("Danh sách dòng nhận hàng không được để trống");
        }
        if (request.note != null && request.note.length() > 300) {
            throw new IllegalArgumentException("Ghi chú nhận hàng không được vượt quá 300 ký tự");
        }

        for (ReceiveTransferRequest.ItemDiscrepancy item : request.items) {
            if (item == null || item.drugId == null || item.drugId <= 0 || item.lotId == null || item.lotId <= 0) {
                throw new IllegalArgumentException("Thiếu hoặc sai mã thuốc (drugId) / mã lô (lotId)");
            }
            if (item.receivedQuantity == null || item.missingQuantity == null || item.damagedQuantity == null) {
                throw new IllegalArgumentException("Bắt buộc cung cấp đầy đủ receivedQuantity, missingQuantity và damagedQuantity");
            }
            if (item.receivedQuantity < 0 || item.missingQuantity < 0 || item.damagedQuantity < 0) {
                throw new IllegalArgumentException("Số thực nhận, số thiếu và số hỏng không được âm");
            }

            boolean hasDiscrepancy = item.missingQuantity > 0 || item.damagedQuantity > 0;
            if (hasDiscrepancy && (item.reason == null || item.reason.isBlank())) {
                throw new IllegalArgumentException(
                        "Bắt buộc nhập lý do khi có hàng thiếu hoặc hỏng (drugId=" + item.drugId + ", lotId=" + item.lotId + ")"
                );
            }
            if (item.reason != null && item.reason.length() > 300) {
                throw new IllegalArgumentException("Lý do chênh lệch không được vượt quá 300 ký tự");
            }
        }
    }
}