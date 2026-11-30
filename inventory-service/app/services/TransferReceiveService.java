package services;



import repositories.transferReceive.TransferReceiveRepository.TransferSnapshot;
import repositories.transferReceive.TransferReceiveRepository.TransferLineSnapshot;
import models.transferReceive.TransferReceive;
import models.transferReceive.TransferReceiveItem;
import models.transferReceive.TransferReceiveItemRequest;
import models.transferReceive.TransferReceiveRequest;
import repositories.transferReceive.TransferReceiveRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service xử lý nghiệp vụ BE-32: Xác nhận nhận hàng chuyển kho (TransferReceive - FR-KH-05 / UC-KH-03).
 */
@Singleton
public class TransferReceiveService {

    private final TransferReceiveRepository receiveRepository;

    @Inject
    public TransferReceiveService(TransferReceiveRepository receiveRepository) {
        this.receiveRepository = receiveRepository;
    }

    /**
     * Xác nhận nhận hàng chuyển kho tại chi nhánh nhận.
     *
     * @param transferId      ID phiếu chuyển kho cần xác nhận nhận
     * @param currentBranchId ID chi nhánh hiện hành (lấy từ header X-Branch-Id)
     * @param userId          ID nhân viên thực hiện nhận hàng
     * @param request         Danh sách số lượng thực nhận từng lô và lý do chênh lệch
     * @return Đối tượng TransferReceive chứa kết quả nhận hàng, trạng thái và tồn kho mới
     */
    public TransferReceive confirmReceive(
            Long transferId,
            Long currentBranchId,
            Long userId,
            TransferReceiveRequest request) {

        // Bước 1: Kiểm tra header chi nhánh và nội dung request cơ bản
        if (currentBranchId == null) {
            throw new IllegalArgumentException("Thiếu thông tin chi nhánh nhận (X-Branch-Id).");
        }
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("Danh sách hàng thực nhận không được để trống.");
        }

        // Bước 2: Tìm phiếu chuyển kho gốc theo ID
        TransferSnapshot transfer = receiveRepository.findTransferSnapshotById(transferId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu chuyển kho ID: " + transferId));

        // Bước 3: Đảm bảo chi nhánh đang thao tác đúng là chi nhánh nhận của phiếu
        if (!currentBranchId.equals(transfer.toBranchId)) {
            throw new IllegalArgumentException("Chi nhánh hiện tại không phải là chi nhánh nhận của phiếu chuyển kho này.");
        }

        // Bước 4: Kiểm tra phiếu đã nhận trước đó chưa để chống nhận trùng lặp 2 lần
        if (receiveRepository.findReceiveByTransferId(transferId).isPresent()
                || TransferReceive.STATUS_RECEIVED.equals(transfer.status)
                || TransferReceive.STATUS_RECEIVED_PARTIAL.equals(transfer.status)) {
            throw new IllegalStateException("Phiếu chuyển kho này đã được xác nhận nhận hàng trước đó.");
        }

        // Bước 5: Chỉ cho phép nhận hàng khi phiếu đang ở trạng thái DANG_CHUYEN
        if (!"DANG_CHUYEN".equals(transfer.status)) {
            throw new IllegalStateException("Chỉ có thể nhận hàng khi phiếu ở trạng thái DANG_CHUYEN. Hiện tại: " + transfer.status);
        }

        // Bước 6: Lập map các dòng xuất gốc theo itemId để đối chiếu và kiểm tra đủ số dòng
        Map<Long, TransferLineSnapshot> lineMap = transfer.items.stream()
                .collect(Collectors.toMap(line -> line.itemId, line -> line));

        if (request.getItems().size() != transfer.items.size()) {
            throw new IllegalArgumentException("Vui lòng xác nhận đầy đủ tất cả các dòng lô thuốc trong phiếu chuyển.");
        }

        // Bước 7: Validate toàn bộ các dòng trước khi cập nhật tồn kho (tránh cộng dồn dở dang khi có lỗi)
        boolean hasDiscrepancy = false;
        for (TransferReceiveItemRequest reqItem : request.getItems()) {
            TransferLineSnapshot line = lineMap.get(reqItem.getTransferItemId());
            if (line == null) {
                throw new IllegalArgumentException("Dòng chi tiết phiếu không hợp lệ: " + reqItem.getTransferItemId());
            }

            int shipped = line.quantityShipped;
            int received = reqItem.getQuantityReceived();

            if (received < 0) {
                throw new IllegalArgumentException("Số lượng thực nhận không được âm (Lô ID: " + line.lotId + ").");
            }
            // Theo UC-KH-03: không cho phép số lượng thực nhận lớn hơn số lượng đã xuất
            if (received > shipped) {
                throw new IllegalArgumentException(
                        "Số lượng thực nhận (" + received + ") không được lớn hơn số lượng xuất (" + shipped + ")."
                );
            }
            // Nếu có bất kỳ dòng nào nhận ít hơn số xuất -> đánh dấu có chênh lệch thiếu hàng
            if (received < shipped) {
                hasDiscrepancy = true;
            }
        }

        // Bước 8: Nếu có thiếu hàng thì bắt buộc nhập lý do chênh lệch
        String cleanedReason = request.getDiscrepancyReason() != null ? request.getDiscrepancyReason().trim() : "";
        if (hasDiscrepancy && cleanedReason.isEmpty()) {
            throw new IllegalArgumentException("Số lượng thực nhận ít hơn số xuất. Bắt buộc phải nhập lý do chênh lệch.");
        }

        // Bước 9: Cộng tồn kho tại chi nhánh nhận, ghi thẻ kho CHUYEN_NHAN và dựng chi tiết kết quả
        LocalDateTime now = LocalDateTime.now();
        List<TransferReceiveItem> resultItems = new ArrayList<>();

        for (TransferReceiveItemRequest reqItem : request.getItems()) {
            TransferLineSnapshot line = lineMap.get(reqItem.getTransferItemId());
            int shipped = line.quantityShipped;
            int received = reqItem.getQuantityReceived();

            int newStock;
            if (received > 0) {
                // Cộng tồn kho cho lô tại chi nhánh nhận
                newStock = receiveRepository.addBranchLotStock(currentBranchId, line.drugId, line.lotId, received);
                // Ghi thẻ kho loại CHUYEN_NHAN cho biến động nhận hàng
                receiveRepository.recordTransferReceiveLedger(
                        currentBranchId,
                        line.drugId,
                        line.lotId,
                        transfer.transferId,
                        received,
                        newStock,
                        userId,
                        hasDiscrepancy ? cleanedReason : "Nhận hàng chuyển kho đủ"
                );
            } else {
                // Nếu nhận 0 cho lô này: lấy tồn hiện tại mà không cộng thêm
                newStock = receiveRepository.getBranchLotStock(currentBranchId, line.lotId);
            }

            TransferReceiveItem itemDto = new TransferReceiveItem();
            itemDto.setTransferItemId(line.itemId);
            itemDto.setDrugId(line.drugId);
            itemDto.setLotId(line.lotId);
            itemDto.setQuantityShipped(shipped);
            itemDto.setQuantityReceived(received);
            itemDto.setDiscrepancy(shipped - received);
            itemDto.setNewBranchLotStock(newStock);
            resultItems.add(itemDto);
        }

        // Bước 10: Cập nhật trạng thái phiếu (DA_NHAN hoặc NHAN_THIEU) và lưu bản ghi TransferReceive
        String finalStatus = hasDiscrepancy
                ? TransferReceive.STATUS_RECEIVED_PARTIAL
                : TransferReceive.STATUS_RECEIVED;

        receiveRepository.updateTransferStatus(transfer.transferId, finalStatus);

        TransferReceive receiveRecord = new TransferReceive();
        receiveRecord.setTransferId(transfer.transferId);
        receiveRecord.setTransferCode(transfer.transferCode);
        receiveRecord.setFromBranchId(transfer.fromBranchId);
        receiveRecord.setToBranchId(transfer.toBranchId);
        receiveRecord.setStatus(finalStatus);
        receiveRecord.setDiscrepancyReason(hasDiscrepancy ? cleanedReason : null);
        receiveRecord.setNote(request.getNote());
        receiveRecord.setReceivedBy(userId);
        receiveRecord.setReceivedAt(now);
        receiveRecord.setItems(resultItems);

        return receiveRepository.saveReceiveRecord(receiveRecord);
    }
}