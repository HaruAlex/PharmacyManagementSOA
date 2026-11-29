package services;

import exceptions.BusinessException;
import models.*;
import repositories.InventoryRepository;
import repositories.StockLedgerRepository;
import repositories.TransferReceiveRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service chuyên trách nghiệp vụ BE-32: Xác nhận nhận hàng chuyển kho (Transfer Receive - FR-KH-05).
 */
@Singleton
public class TransferReceiveService {

    private final TransferReceiveRepository receiveRepository;
    private final InventoryRepository inventoryRepository;
    private final StockLedgerRepository ledgerRepository;

    @Inject
    public TransferReceiveService(
            TransferReceiveRepository receiveRepository,
            InventoryRepository inventoryRepository,
            StockLedgerRepository ledgerRepository) {
        this.receiveRepository = receiveRepository;
        this.inventoryRepository = inventoryRepository;
        this.ledgerRepository = ledgerRepository;
    }

    /**
     * Thực hiện xác nhận nhận hàng chuyển kho tại chi nhánh đích.
     *
     * @param transferId      ID phiếu chuyển kho
     * @param currentBranchId ID chi nhánh nhận hàng hiện hành (từ header X-Branch-Id)
     * @param userId          ID nhân viên kho/quản lý xác nhận nhận hàng
     * @param request         Dữ liệu số lượng thực nhận từng lô và lý do chênh lệch
     * @return Đối tượng TransferReceive chứa kết quả nhận hàng và tồn kho mới
     */
    public TransferReceive confirmReceive(
            Long transferId,
            Long currentBranchId,
            Long userId,
            TransferReceiveRequest request) {

        // 1. Validate dữ liệu đầu vào cơ bản
        if (currentBranchId == null) {
            throw new BusinessException(400, "MISSING_BRANCH_HEADER", "Thiếu thông tin chi nhánh nhận (X-Branch-Id).");
        }
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new BusinessException(400, "INVALID_PAYLOAD", "Danh sách hàng thực nhận không được để trống.");
        }

        // 2. Kiểm tra phiếu chuyển kho có tồn tại không
        StockTransfer transfer = receiveRepository.findTransferById(transferId)
                .orElseThrow(() -> new BusinessException(404, "TRANSFER_NOT_FOUND",
                        "Không tìm thấy phiếu chuyển kho ID: " + transferId));

        // 3. Kiểm tra chi nhánh hiện hành có phải là chi nhánh nhận (toBranchId) hay không
        if (!currentBranchId.equals(transfer.getToBranchId())) {
            throw new BusinessException(403, "FORBIDDEN_BRANCH",
                    "Chi nhánh hiện tại không phải là chi nhánh nhận của phiếu chuyển kho này.");
        }

        // 4. Chống nhận hai lần (trả HTTP 409 Conflict nếu đã nhận rồi)
        if (receiveRepository.findReceiveByTransferId(transferId).isPresent()
                || TransferReceive.STATUS_RECEIVED.equals(transfer.getStatus())
                || TransferReceive.STATUS_RECEIVED_PARTIAL.equals(transfer.getStatus())) {
            throw new BusinessException(409, "TRANSFER_ALREADY_RECEIVED",
                    "Phiếu chuyển kho này đã được xác nhận nhận hàng trước đó.");
        }

        // 5. Chỉ cho phép nhận hàng khi phiếu đang ở trạng thái DANG_CHUYEN
        if (!"DANG_CHUYEN".equals(transfer.getStatus())) {
            throw new BusinessException(409, "INVALID_TRANSFER_STATUS",
                    "Phiếu chuyển kho phải ở trạng thái DANG_CHUYEN mới có thể nhận hàng. Trạng thái hiện tại: " + transfer.getStatus());
        }

        // 6. Đối chiếu danh sách dòng nhận với danh sách dòng xuất gốc của phiếu
        Map<Long, StockTransferItem> shippedItemMap = transfer.getItems().stream()
                .collect(Collectors.toMap(StockTransferItem::getId, item -> item));

        if (request.getItems().size() != transfer.getItems().size()) {
            throw new BusinessException(422, "INCOMPLETE_ITEMS",
                    "Vui lòng xác nhận đầy đủ số lượng cho tất cả các dòng lô thuốc trong phiếu.");
        }

        boolean hasDiscrepancy = false;

        // 7. Kiểm tra hợp lệ toàn bộ các dòng trước khi ghi tồn kho (đảm bảo tính nguyên tử)
        for (TransferReceiveItemRequest reqItem : request.getItems()) {
            StockTransferItem shippedItem = shippedItemMap.get(reqItem.getTransferItemId());
            if (shippedItem == null) {
                throw new BusinessException(400, "INVALID_TRANSFER_ITEM",
                        "Dòng chi tiết phiếu không hợp lệ: " + reqItem.getTransferItemId());
            }

            int shippedQty = shippedItem.getQuantityShipped();
            int receivedQty = reqItem.getQuantityReceived();

            if (receivedQty < 0) {
                throw new BusinessException(422, "NEGATIVE_QUANTITY",
                        "Số lượng thực nhận không được âm (Lô ID: " + shippedItem.getLotId() + ").");
            }

            // Ngoại lệ UC-KH-03: Số thực nhận lớn hơn số xuất -> từ chối
            if (receivedQty > shippedQty) {
                Map<String, Object> details = new HashMap<>();
                details.put("transferItemId", shippedItem.getId());
                details.put("lotId", shippedItem.getLotId());
                details.put("quantityShipped", shippedQty);
                details.put("quantityReceived", receivedQty);
                throw new BusinessException(422, "RECEIVED_EXCEEDS_SHIPPED",
                        "Số lượng thực nhận (" + receivedQty + ") không được lớn hơn số lượng xuất (" + shippedQty + ").",
                        details);
            }

            if (receivedQty < shippedQty) {
                hasDiscrepancy = true;
            }
        }

        // 8. Nếu có chênh lệch thiếu hàng -> bắt buộc phải nhập lý do
        String cleanedReason = request.getDiscrepancyReason() != null ? request.getDiscrepancyReason().trim() : "";
        if (hasDiscrepancy && cleanedReason.isEmpty()) {
            throw new BusinessException(422, "MISSING_DISCREPANCY_REASON",
                    "Số lượng thực nhận ít hơn số xuất. Bắt buộc phải nhập lý do chênh lệch.");
        }

        // 9. Cộng tồn kho chi nhánh nhận & ghi thẻ kho (StockLedger) cho từng lô
        LocalDateTime now = LocalDateTime.now();
        List<TransferReceiveItem> receiveItems = new ArrayList<>();

        for (TransferReceiveItemRequest reqItem : request.getItems()) {
            StockTransferItem shippedItem = shippedItemMap.get(reqItem.getTransferItemId());
            int shippedQty = shippedItem.getQuantityShipped();
            int receivedQty = reqItem.getQuantityReceived();

            int newBranchStock;
            if (receivedQty > 0) {
                // Cộng tồn lô tại chi nhánh nhận
                newBranchStock = inventoryRepository.addStockToBranchLot(
                        currentBranchId,
                        shippedItem.getDrugId(),
                        shippedItem.getLotId(),
                        receivedQty
                );

                // Ghi thẻ kho loại CHUYEN_NHAN
                StockLedger ledger = new StockLedger();
                ledger.setBranchId(currentBranchId);
                ledger.setDrugId(shippedItem.getDrugId());
                ledger.setLotId(shippedItem.getLotId());
                ledger.setTransactionType("CHUYEN_NHAN");
                ledger.setReferenceType("STOCK_TRANSFER");
                ledger.setReferenceId(transfer.getId());
                ledger.setQuantityChange(receivedQty);
                ledger.setBalanceAfter(newBranchStock);
                ledger.setCreatedBy(userId);
                ledger.setCreatedAt(now);
                ledger.setNote(hasDiscrepancy ? cleanedReason : "Nhận hàng chuyển kho đủ");

                ledgerRepository.insert(ledger);
            } else {
                newBranchStock = inventoryRepository.getBranchLotStock(currentBranchId, shippedItem.getLotId());
            }

            // Tạo dòng chi tiết kết quả TransferReceiveItem
            TransferReceiveItem resultItem = new TransferReceiveItem();
            resultItem.setTransferItemId(shippedItem.getId());
            resultItem.setDrugId(shippedItem.getDrugId());
            resultItem.setLotId(shippedItem.getLotId());
            resultItem.setQuantityShipped(shippedQty);
            resultItem.setQuantityReceived(receivedQty);
            resultItem.setDiscrepancy(shippedQty - receivedQty);
            resultItem.setNewBranchLotStock(newBranchStock);
            receiveItems.add(resultItem);
        }

        // 10. Xác định trạng thái cuối cùng (DA_NHAN hoặc NHAN_THIEU) và lưu kết quả TransferReceive
        String finalStatus = hasDiscrepancy
                ? TransferReceive.STATUS_RECEIVED_PARTIAL
                : TransferReceive.STATUS_RECEIVED;

        receiveRepository.updateTransferStatus(transfer.getId(), finalStatus);

        TransferReceive transferReceive = new TransferReceive();
        transferReceive.setTransferId(transfer.getId());
        transferReceive.setTransferCode(transfer.getCode());
        transferReceive.setFromBranchId(transfer.getFromBranchId());
        transferReceive.setToBranchId(transfer.getToBranchId());
        transferReceive.setStatus(finalStatus);
        transferReceive.setDiscrepancyReason(hasDiscrepancy ? cleanedReason : null);
        transferReceive.setNote(request.getNote());
        transferReceive.setReceivedBy(userId);
        transferReceive.setReceivedAt(now);
        transferReceive.setItems(receiveItems);

        return receiveRepository.saveReceiveRecord(transferReceive);
    }
}