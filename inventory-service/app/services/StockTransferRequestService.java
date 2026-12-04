package services;

import models.common.PagedResponse;
import models.stockTransfers.ApproveStockTransferRequestPayload;
import models.stockTransfers.ApproveStockTransferRequestResult;
import models.stockTransfers.StockTransferRequestDto;
import models.stockTransfers.StockTransferRequestEntity;
import models.stockTransfers.StockTransferRequestItem;
import play.libs.concurrent.HttpExecutionContext;
import repositories.StockTransferRequestRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Service xử lý nghiệp vụ Yêu cầu bổ sung hàng (BE-70) và Duyệt yêu cầu + sinh phiếu chuyển kho (BE-71).
 * Kiểm tra ràng buộc chi nhánh, danh sách thuốc, số lượng, trạng thái xử lý và phân trang.
 */
@Singleton
public class StockTransferRequestService {

    private static final DateTimeFormatter CODE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final StockTransferRequestRepository requestRepository;
    private final HttpExecutionContext httpExecutionContext;

    @Inject
    public StockTransferRequestService(
            StockTransferRequestRepository requestRepository,
            HttpExecutionContext httpExecutionContext
    ) {
        this.requestRepository = requestRepository;
        this.httpExecutionContext = httpExecutionContext;
    }

    /**
     * [BE-70] Tạo mới phiếu yêu cầu bổ sung hàng cho chi nhánh hiện hành (requestingBranchId).
     */
    public CompletionStage<StockTransferRequestDto> createRequest(
            int requestingBranchId,
            Integer sourceBranchId,
            String note,
            int userId,
            List<StockTransferRequestItem> items
    ) {
        // Kiểm tra chi nhánh yêu cầu bổ sung hợp lệ
        if (requestingBranchId <= 0) {
            throw new IllegalArgumentException("Chi nhánh yêu cầu bổ sung (requestingBranchId) không hợp lệ");
        }
        // Nếu có chỉ định chi nhánh nguồn dự kiến thì phải hợp lệ và khác chi nhánh yêu cầu
        if (sourceBranchId != null) {
            if (sourceBranchId <= 0) {
                throw new IllegalArgumentException("Chi nhánh nguồn dự kiến (sourceBranchId) không hợp lệ");
            }
            if (sourceBranchId == requestingBranchId) {
                throw new IllegalArgumentException("Chi nhánh nguồn và chi nhánh yêu cầu bổ sung phải khác nhau");
            }
        }
        // Kiểm tra danh sách thuốc không rỗng và từng dòng thuốc hợp lệ
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Yêu cầu bổ sung hàng phải có ít nhất 1 dòng thuốc");
        }
        Set<String> requestLines = new HashSet<>();
        for (StockTransferRequestItem item : items) {
            if (item == null || item.getDrugId() == null || item.getDrugId() <= 0) {
                throw new IllegalArgumentException("Mã thuốc (drugId) không hợp lệ");
            }
            if (item.getLotId() != null && item.getLotId() <= 0) {
                throw new IllegalArgumentException("Mã lô thuốc (lotId) không hợp lệ");
            }
            if (item.getRequestedQuantity() == null || item.getRequestedQuantity() <= 0) {
                throw new IllegalArgumentException("Số lượng yêu cầu bổ sung (requestedQuantity) phải lớn hơn 0");
            }
            String lineKey = item.getDrugId() + ":" + item.getLotId();
            if (!requestLines.add(lineKey)) {
                throw new IllegalArgumentException("Không được lặp thuốc/lô trong cùng yêu cầu bổ sung");
            }
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                LocalDateTime now = LocalDateTime.now();
                String code = "TRQ-" + now.format(CODE_FORMATTER) + "-" +
                        UUID.randomUUID().toString().substring(0, 6).toUpperCase();

                StockTransferRequestEntity entity = new StockTransferRequestEntity();
                entity.setRequestCode(code);
                entity.setRequestingBranchId(requestingBranchId);
                entity.setSourceBranchId(sourceBranchId);
                entity.setStatus("REQUESTED");
                entity.setNote(note);
                entity.setCreatedBy(userId > 0 ? userId : 1);
                entity.setCreatedAt(now);
                entity.setItems(items);

                Long id = requestRepository.insertRequest(entity);

                StockTransferRequestDto dto = new StockTransferRequestDto();
                dto.id = id;
                dto.requestCode = code;
                dto.requestingBranchId = requestingBranchId;
                dto.sourceBranchId = sourceBranchId;
                dto.status = entity.getStatus();
                dto.note = note;
                dto.createdBy = entity.getCreatedBy();
                dto.createdAt = now;
                dto.items = items;
                return dto;
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException("Lỗi cơ sở dữ liệu khi tạo yêu cầu bổ sung hàng", e);
            }
        }, httpExecutionContext.current());
    }

    /**
     * [BE-70] Tra cứu danh sách yêu cầu bổ sung hàng có phân trang.
     */
    public CompletionStage<PagedResponse> listRequests(
            int branchId,
            Integer sourceBranchId,
            String status,
            int page,
            int size,
            String sort
    ) {
        if (branchId <= 0) {
            throw new IllegalArgumentException("Mã chi nhánh (branchId) không hợp lệ");
        }
        if (page < 1 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Tham số phân trang phải có page >= 1 và 1 <= size <= 100");
        }

        String sortDirection = parseSortDirection(sort);

        return CompletableFuture.supplyAsync(() -> {
            try {
                return requestRepository.findRequests(branchId, sourceBranchId, status, page, size, sortDirection);
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException("Lỗi cơ sở dữ liệu khi tra cứu yêu cầu bổ sung hàng", e);
            }
        }, httpExecutionContext.current());
    }

    /**
     * [BE-70] Lấy chi tiết yêu cầu bổ sung hàng theo ID.
     */
    public CompletionStage<Optional<StockTransferRequestDto>> getRequestById(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Mã yêu cầu bổ sung (id) phải lớn hơn 0");
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                return requestRepository.findById(id);
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException("Lỗi cơ sở dữ liệu khi lấy chi tiết yêu cầu bổ sung hàng", e);
            }
        }, httpExecutionContext.current());
    }

    /**
     * [BE-70] Từ chối yêu cầu bổ sung hàng (chuyển sang trạng thái REJECTED).
     */
    public CompletionStage<Optional<StockTransferRequestDto>> rejectRequest(int branchId, long id, String reason) {
        if (branchId <= 0 || id <= 0) {
            throw new IllegalArgumentException("Tham số branchId hoặc id không hợp lệ");
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                return requestRepository.updateStatus(branchId, id, "REJECTED", reason);
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException("Lỗi cơ sở dữ liệu khi từ chối yêu cầu bổ sung hàng", e);
            }
        }, httpExecutionContext.current());
    }

    /**
     * [BE-71] Duyệt yêu cầu bổ sung hàng và sinh phiếu chuyển kho mới.
     */
    public CompletionStage<ApproveStockTransferRequestResult> approveRequestAndCreateTransfer(
            int actorBranchId,
            long id,
            int userId,
            ApproveStockTransferRequestPayload payload
    ) {
        // Kiểm tra tham số định danh cơ bản
        if (actorBranchId <= 0 || id <= 0) {
            throw new IllegalArgumentException("Tham số branchId hoặc id không hợp lệ");
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                // 1. Lấy chi tiết yêu cầu bổ sung hàng hiện tại
                StockTransferRequestDto current = requestRepository.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy yêu cầu bổ sung hàng với id = " + id));

                // 2. Chỉ cho phép duyệt khi yêu cầu đang ở trạng thái REQUESTED
                if (!"REQUESTED".equalsIgnoreCase(current.status)) {
                    throw new IllegalStateException("Chỉ có thể duyệt yêu cầu đang ở trạng thái REQUESTED");
                }

                // 3. Xác định chi nhánh nguồn xuất hàng (ưu tiên payload nếu có, mặc định lấy từ phiếu yêu cầu)
                Integer resolvedSourceBranchId = (payload != null && payload.sourceBranchId != null)
                        ? payload.sourceBranchId
                        : (current.sourceBranchId != null ? current.sourceBranchId : actorBranchId);

                if (resolvedSourceBranchId == null || resolvedSourceBranchId <= 0) {
                    throw new IllegalArgumentException("Thiếu thông tin chi nhánh nguồn xuất hàng (sourceBranchId)");
                }
                if (current.requestingBranchId != null && resolvedSourceBranchId.equals(current.requestingBranchId)) {
                    throw new IllegalArgumentException("Chi nhánh nguồn và chi nhánh yêu cầu bổ sung phải khác nhau");
                }

                // 4. Đảm bảo có danh sách dòng thuốc để sinh phiếu chuyển kho
                if (current.items == null || current.items.isEmpty()) {
                    throw new IllegalArgumentException("Yêu cầu bổ sung hàng không có dòng thuốc nào để sinh phiếu chuyển kho");
                }
                Map<Long, Integer> approvedQuantities = resolveApprovedQuantities(current.items, payload);

                // 5. Sinh mã phiếu chuyển kho và gọi repository lưu giao dịch duyệt + sinh phiếu
                LocalDateTime now = LocalDateTime.now();
                String transferCode = "STF-" + now.format(CODE_FORMATTER) + "-" +
                        UUID.randomUUID().toString().substring(0, 6).toUpperCase();
                String approvalNote = (payload != null && payload.note != null && !payload.note.isBlank())
                        ? payload.note.trim()
                        : current.note;

                return requestRepository.approveAndCreateTransfer(
                        actorBranchId,
                        userId > 0 ? userId : 1,
                        id,
                        resolvedSourceBranchId,
                        transferCode,
                        approvalNote,
                        approvedQuantities
                );
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException("Lỗi cơ sở dữ liệu khi duyệt yêu cầu và sinh phiếu chuyển kho", e);
            }
        }, httpExecutionContext.current());
    }

    private Map<Long, Integer> resolveApprovedQuantities(
            List<StockTransferRequestItem> requestedItems,
            ApproveStockTransferRequestPayload payload
    ) {
        Map<Long, Integer> quantities = new HashMap<>();
        if (payload == null || payload.items == null) {
            return quantities;
        }
        if (payload.items.isEmpty()) {
            throw new IllegalArgumentException("Danh sách dòng duyệt không được để trống");
        }
        for (ApproveStockTransferRequestPayload.ApprovedItemInput input : payload.items) {
            if (input == null || input.requestItemId == null || input.requestItemId <= 0
                    || input.approvedQuantity == null || input.approvedQuantity <= 0) {
                throw new IllegalArgumentException(
                        "Mỗi dòng duyệt cần requestItemId và approvedQuantity lớn hơn 0");
            }
            StockTransferRequestItem requested = requestedItems.stream()
                    .filter(item -> input.requestItemId.equals(item.getId()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "requestItemId không thuộc yêu cầu bổ sung này: " + input.requestItemId));
            if (input.drugId != null && !input.drugId.equals(requested.getDrugId())) {
                throw new IllegalArgumentException("drugId không khớp dòng yêu cầu " + input.requestItemId);
            }
            if (input.lotId != null && !input.lotId.equals(requested.getLotId())) {
                throw new IllegalArgumentException("lotId không khớp dòng yêu cầu " + input.requestItemId);
            }
            if (input.approvedQuantity > requested.getRequestedQuantity()) {
                throw new IllegalArgumentException(
                        "Số lượng duyệt không được lớn hơn số lượng yêu cầu ở dòng " + input.requestItemId);
            }
            if (quantities.put(input.requestItemId, input.approvedQuantity) != null) {
                throw new IllegalArgumentException("Dòng yêu cầu chỉ được duyệt một lần");
            }
        }
        return quantities;
    }

    /**
     * Chuẩn hóa chiều sắp xếp từ tham số query sort (mặc định DESC).
     */
    private String parseSortDirection(String sort) {
        if (sort == null || sort.isBlank()) {
            return "DESC";
        }
        String[] parts = sort.split(",");
        if (parts.length >= 2 && "asc".equalsIgnoreCase(parts[1].trim())) {
            return "ASC";
        }
        if ("asc".equalsIgnoreCase(sort.trim())) {
            return "ASC";
        }
        return "DESC";
    }
}