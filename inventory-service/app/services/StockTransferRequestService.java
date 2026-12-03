package services;

import models.common.PagedResponse;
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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Service xử lý nghiệp vụ Yêu cầu bổ sung hàng (Stock Transfer Requests - BE-70).
 * Kiểm tra ràng buộc chi nhánh, danh sách thuốc, số lượng yêu cầu và phân trang.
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
     * Tạo mới phiếu yêu cầu bổ sung hàng cho chi nhánh hiện hành (requestingBranchId).
     */
    public CompletionStage<StockTransferRequestDto> createRequest(
            int requestingBranchId,
            Integer sourceBranchId,
            String note,
            int userId,
            List<StockTransferRequestItem> items
    ) {
        if (requestingBranchId <= 0) {
            throw new IllegalArgumentException("Chi nhánh yêu cầu bổ sung (requestingBranchId) không hợp lệ");
        }
        if (sourceBranchId != null) {
            if (sourceBranchId <= 0) {
                throw new IllegalArgumentException("Chi nhánh nguồn dự kiến (sourceBranchId) không hợp lệ");
            }
            if (sourceBranchId == requestingBranchId) {
                throw new IllegalArgumentException("Chi nhánh nguồn và chi nhánh yêu cầu bổ sung phải khác nhau");
            }
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Yêu cầu bổ sung hàng phải có ít nhất 1 dòng thuốc");
        }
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
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                LocalDateTime now = LocalDateTime.now();
                String code = "TRQ-" + now.format(CODE_FORMATTER);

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
     * Tra cứu danh sách yêu cầu bổ sung hàng có phân trang.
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
     * Lấy chi tiết yêu cầu bổ sung hàng theo ID.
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
     * Từ chối yêu cầu bổ sung hàng (chuyển sang trạng thái REJECTED).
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