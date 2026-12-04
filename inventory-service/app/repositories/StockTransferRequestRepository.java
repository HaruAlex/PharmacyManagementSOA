package repositories;

import models.common.PagedResponse;
import models.stockTransfers.ApproveStockTransferRequestResult;
import models.stockTransfers.StockTransferRequestDto;
import models.stockTransfers.StockTransferRequestEntity;
import models.stockTransfers.StockTransferRequestItem;
import models.stockTransfers.StockTransfer;
import models.stockTransfers.StockTransferItem;
import play.db.Database;
import services.StockLedgerService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Repository dùng các bảng inventory.StockTransferRequests và
 * inventory.StockTransferRequestDetails; yêu cầu chỉ xuất kho khi được duyệt.
 */
@Singleton
public class StockTransferRequestRepository {

    private final Database db;
    private final StockTransferRepository transferRepository;
    private final StockLedgerService ledgerService;

    @Inject
    public StockTransferRequestRepository(
            Database db,
            StockTransferRepository transferRepository,
            StockLedgerService ledgerService
    ) {
        this.db = db;
        this.transferRepository = transferRepository;
        this.ledgerService = ledgerService;
    }

    /**
     * [BE-70] Lưu phiếu yêu cầu bổ sung hàng và danh sách dòng thuốc trong một transaction.
     */
    public Long insertRequest(StockTransferRequestEntity entity) throws SQLException {
        String headerSql = "INSERT INTO inventory.StockTransferRequests (" +
                "RequestCode, RequestingBranchId, SourceBranchId, Status, Note, CreatedBy, CreatedAt) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";

        String itemSql = "INSERT INTO inventory.StockTransferRequestDetails " +
                "(RequestId, DrugId, PreferredLotId, RequestedQuantity) VALUES (?, ?, ?, ?)";

        try (Connection conn = db.getConnection()) {
            boolean prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                Long requestId;
                try (PreparedStatement ps = conn.prepareStatement(headerSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, entity.getRequestCode());
                    ps.setInt(2, entity.getRequestingBranchId());
                    if (entity.getSourceBranchId() != null) {
                        ps.setInt(3, entity.getSourceBranchId());
                    } else {
                        ps.setNull(3, Types.INTEGER);
                    }
                    ps.setString(4, entity.getStatus());
                    ps.setString(5, entity.getNote());
                    ps.setInt(6, entity.getCreatedBy());
                    ps.setTimestamp(7, Timestamp.valueOf(
                            entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now()
                    ));
                    ps.executeUpdate();

                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (!rs.next()) {
                            throw new SQLException("Không thể lấy ID yêu cầu bổ sung hàng vừa tạo");
                        }
                        requestId = rs.getLong(1);
                        entity.setId(requestId);
                    }
                }

                try (PreparedStatement itemPs = conn.prepareStatement(itemSql)) {
                    for (StockTransferRequestItem item : entity.getItems()) {
                        item.setRequestId(requestId);
                        itemPs.setLong(1, requestId);
                        itemPs.setInt(2, item.getDrugId());
                        if (item.getLotId() != null) {
                            itemPs.setLong(3, item.getLotId());
                        } else {
                            itemPs.setNull(3, Types.BIGINT);
                        }
                        itemPs.setBigDecimal(4, java.math.BigDecimal.valueOf(item.getRequestedQuantity()));
                        itemPs.addBatch();
                    }
                    itemPs.executeBatch();
                }

                conn.commit();
                conn.setAutoCommit(prevAutoCommit);
                return requestId;
            } catch (Exception ex) {
                try {
                    conn.rollback();
                    conn.setAutoCommit(prevAutoCommit);
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof SQLException) {
                    throw (SQLException) ex;
                }
                throw new RuntimeException("Lỗi khi lưu yêu cầu bổ sung hàng", ex);
            }
        }
    }

    /**
     * [BE-70] Truy vấn danh sách yêu cầu bổ sung hàng liên quan tới chi nhánh, có phân trang chuẩn PagedResponse.
     */
    public PagedResponse findRequests(
            int branchId,
            Integer sourceBranchId,
            String status,
            int page,
            int size,
            String sortOrder
    ) throws SQLException {
        // Lấy các yêu cầu do chi nhánh hiện hành gửi đi hoặc dự kiến cấp hàng từ chi nhánh hiện hành
        StringBuilder whereClause = new StringBuilder(
                " WHERE (r.RequestingBranchId = ? OR r.SourceBranchId = ?) "
        );
        List<Object> params = new ArrayList<>();
        params.add(branchId);
        params.add(branchId);

        if (sourceBranchId != null) {
            whereClause.append(" AND r.SourceBranchId = ? ");
            params.add(sourceBranchId);
        }
        if (status != null && !status.isBlank()) {
            whereClause.append(" AND r.Status = ? ");
            params.add(status.trim().toUpperCase());
        }

        String direction = "ASC".equalsIgnoreCase(sortOrder) ? "ASC" : "DESC";
        int offset = (page - 1) * size;

        String countSql = "SELECT COUNT(*) FROM inventory.StockTransferRequests r " + whereClause;
        String dataSql = "SELECT r.RequestId AS id, r.RequestCode AS ma_yeu_cau, " +
                "r.RequestingBranchId AS chi_nhanh_yeu_cau_id, r.SourceBranchId AS chi_nhanh_nguon_id, " +
                "r.Status AS trang_thai, r.Note AS ghi_chu, r.CreatedBy AS nguoi_tao, r.CreatedAt AS ngay_tao " +
                "FROM inventory.StockTransferRequests r " + whereClause +
                " ORDER BY r.CreatedAt " + direction + ", r.RequestId " + direction +
                " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = db.getConnection()) {
            long total = 0;
            try (PreparedStatement countPs = conn.prepareStatement(countSql)) {
                setParameters(countPs, params);
                try (ResultSet rs = countPs.executeQuery()) {
                    if (rs.next()) {
                        total = rs.getLong(1);
                    }
                }
            }

            List<StockTransferRequestDto> dtos = new ArrayList<>();
            List<Long> requestIds = new ArrayList<>();

            try (PreparedStatement dataPs = conn.prepareStatement(dataSql)) {
                setParameters(dataPs, params);
                int idx = params.size() + 1;
                dataPs.setInt(idx++, offset);
                dataPs.setInt(idx, size);

                try (ResultSet rs = dataPs.executeQuery()) {
                    while (rs.next()) {
                        StockTransferRequestDto dto = mapRowToDto(rs);
                        dtos.add(dto);
                        requestIds.add(dto.id);
                    }
                }
            }

            if (!requestIds.isEmpty()) {
                Map<Long, List<StockTransferRequestItem>> itemsMap = findItemsByRequestIds(conn, requestIds);
                for (StockTransferRequestDto dto : dtos) {
                    dto.items = itemsMap.getOrDefault(dto.id, Collections.emptyList());
                }
            }

            return new PagedResponse(new ArrayList<>(dtos), page, size, total);
        }
    }

    /**
     * [BE-70] Lấy chi tiết một yêu cầu bổ sung hàng theo ID.
     */
    public Optional<StockTransferRequestDto> findById(long id) throws SQLException {
        String sql = "SELECT RequestId AS id, RequestCode AS ma_yeu_cau, " +
                "RequestingBranchId AS chi_nhanh_yeu_cau_id, SourceBranchId AS chi_nhanh_nguon_id, " +
                "Status AS trang_thai, Note AS ghi_chu, CreatedBy AS nguoi_tao, CreatedAt AS ngay_tao " +
                "FROM inventory.StockTransferRequests WHERE RequestId = ?";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            StockTransferRequestDto dto;
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                dto = mapRowToDto(rs);
            }
            Map<Long, List<StockTransferRequestItem>> itemsMap = findItemsByRequestIds(conn, List.of(id));
            dto.items = itemsMap.getOrDefault(id, Collections.emptyList());
            return Optional.of(dto);
        }
    }

    /**
     * [BE-70] Cập nhật trạng thái yêu cầu bổ sung hàng (ví dụ: REJECTED / CANCELLED).
     */
    public Optional<StockTransferRequestDto> updateStatus(
            int branchId,
            long id,
            String newStatus,
            String reasonOrNote
    ) throws SQLException {
        String selectSql = "SELECT RequestingBranchId, SourceBranchId, Status, Note " +
                "FROM inventory.StockTransferRequests WITH (UPDLOCK, ROWLOCK) WHERE RequestId = ?";
        String updateSql = "UPDATE inventory.StockTransferRequests " +
                "SET Status = ?, Note = ?, DecisionNote = ?, DecidedAt = SYSDATETIME() " +
                "WHERE RequestId = ? AND Status = 'REQUESTED'";

        try (Connection conn = db.getConnection()) {
            boolean prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                String currentStatus;
                int reqBranchId;
                Integer srcBranchId;
                String oldNote;

                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setLong(1, id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            conn.setAutoCommit(prevAutoCommit);
                            return Optional.empty();
                        }
                        reqBranchId = rs.getInt("RequestingBranchId");
                        int rawSrc = rs.getInt("SourceBranchId");
                        srcBranchId = rs.wasNull() ? null : rawSrc;
                        currentStatus = rs.getString("Status");
                        oldNote = rs.getString("Note");
                    }
                }

                // Chỉ chi nhánh yêu cầu hoặc chi nhánh nguồn dự kiến mới được cập nhật trạng thái yêu cầu
                boolean branchInvolved = (reqBranchId == branchId) || (srcBranchId != null && srcBranchId == branchId);
                if (!branchInvolved) {
                    throw new IllegalArgumentException(
                            "Yêu cầu bổ sung #" + id + " không thuộc phạm vi chi nhánh X-Branch-Id = " + branchId
                    );
                }

                if (!"REQUESTED".equalsIgnoreCase(currentStatus)) {
                    throw new IllegalStateException(
                            "Chỉ có thể cập nhật yêu cầu ở trạng thái REQUESTED (hiện tại: " + currentStatus + ")"
                    );
                }

                String mergedNote = (reasonOrNote != null && !reasonOrNote.isBlank())
                        ? (oldNote != null && !oldNote.isBlank() ? oldNote + " | " + reasonOrNote.trim() : reasonOrNote.trim())
                        : oldNote;

                try (PreparedStatement upPs = conn.prepareStatement(updateSql)) {
                    upPs.setString(1, newStatus);
                    upPs.setString(2, mergedNote);
                    upPs.setString(3, reasonOrNote);
                    upPs.setLong(4, id);
                    if (upPs.executeUpdate() != 1) {
                        throw new IllegalStateException("Yêu cầu đã được xử lý bởi một giao dịch khác");
                    }
                }

                conn.commit();
                conn.setAutoCommit(prevAutoCommit);
                return findById(id);
            } catch (Exception ex) {
                try {
                    conn.rollback();
                    conn.setAutoCommit(prevAutoCommit);
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof RuntimeException) {
                    throw (RuntimeException) ex;
                }
                if (ex instanceof SQLException) {
                    throw (SQLException) ex;
                }
                throw new RuntimeException("Lỗi khi cập nhật trạng thái yêu cầu bổ sung hàng", ex);
            }
        }
    }

    /**
     * [BE-71] Duyệt yêu cầu bổ sung hàng và sinh phiếu chuyển kho trong cùng một transaction SQL Server.
     */
    public ApproveStockTransferRequestResult approveAndCreateTransfer(
            int actorBranchId,
            int userId,
            long requestId,
            Integer sourceBranchId,
            String transferCode,
            String approvalNote,
            Map<Long, Integer> approvedQuantities
    ) throws SQLException {
        try (Connection conn = db.getConnection()) {
            boolean prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                StockTransferRequestDto currentDto;
                String selectSql = "SELECT RequestId AS id, RequestCode AS ma_yeu_cau, " +
                        "RequestingBranchId AS chi_nhanh_yeu_cau_id, SourceBranchId AS chi_nhanh_nguon_id, " +
                        "Status AS trang_thai, Note AS ghi_chu, CreatedBy AS nguoi_tao, CreatedAt AS ngay_tao " +
                        "FROM inventory.StockTransferRequests WITH (UPDLOCK, ROWLOCK) WHERE RequestId = ?";
                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setLong(1, requestId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Không tìm thấy yêu cầu bổ sung hàng #" + requestId);
                        }
                        currentDto = mapRowToDto(rs);
                    }
                }

                // Kiểm tra trạng thái hiện tại: chỉ cho phép duyệt khi đang là REQUESTED
                if (!"REQUESTED".equalsIgnoreCase(currentDto.status)) {
                    throw new IllegalStateException(
                            "Chỉ có thể duyệt yêu cầu ở trạng thái REQUESTED (hiện tại: " + currentDto.status + ")"
                    );
                }

                // Xác định chi nhánh nguồn và kiểm tra tính hợp lệ
                int effectiveSourceBranchId = (sourceBranchId != null && sourceBranchId > 0)
                        ? sourceBranchId
                        : (currentDto.sourceBranchId != null ? currentDto.sourceBranchId : actorBranchId);

                if (effectiveSourceBranchId <= 0) {
                    throw new IllegalArgumentException("Chi nhánh nguồn xuất hàng không hợp lệ");
                }
                if (effectiveSourceBranchId == currentDto.requestingBranchId) {
                    throw new IllegalArgumentException("Chi nhánh nguồn và chi nhánh yêu cầu bổ sung phải khác nhau");
                }
                if (effectiveSourceBranchId != actorBranchId) {
                    throw new IllegalArgumentException("Chỉ chi nhánh nguồn đang đăng nhập mới được duyệt và xuất hàng");
                }

                List<StockTransferRequestItem> items = findItemsByRequestIds(conn, List.of(requestId))
                        .getOrDefault(requestId, Collections.emptyList());
                if (items.isEmpty()) {
                    throw new IllegalArgumentException("Yêu cầu bổ sung hàng #" + requestId + " không có dòng thuốc nào");
                }
                String mergedNote = (approvalNote != null && !approvalNote.isBlank())
                        ? (currentDto.note != null && !currentDto.note.isBlank()
                        ? currentDto.note + " | " + approvalNote.trim()
                        : approvalNote.trim())
                        : currentDto.note;

                List<StockTransferItem> allocatedItems = allocateRequestItems(
                        conn, effectiveSourceBranchId, items, approvedQuantities);
                StockTransfer transfer = new StockTransfer();
                transfer.setTransferCode(transferCode);
                transfer.setSourceBranchId(effectiveSourceBranchId);
                transfer.setTargetBranchId(currentDto.requestingBranchId);
                transfer.setCreatedBy(userId);
                transfer.setCreatedAt(LocalDateTime.now());
                transfer.setStatus("IN_TRANSIT");
                transfer.setNote(mergedNote);
                transfer.setItems(allocatedItems);

                Long generatedTransferId = transferRepository.insertTransfer(conn, transfer);
                for (StockTransferItem item : allocatedItems) {
                    int balanceAfter = transferRepository.upsertLotStock(
                            conn, effectiveSourceBranchId, item.getDrugId(), item.getLotId(), -item.getQuantity());
                    ledgerService.recordMovement(
                            conn,
                            effectiveSourceBranchId,
                            item.getDrugId(),
                            item.getLotId(),
                            "TRANSFER_OUT",
                            -item.getQuantity(),
                            balanceAfter,
                            null,
                            "TRANSFER",
                            generatedTransferId,
                            transferCode,
                            "Xuất chuyển kho theo yêu cầu " + currentDto.requestCode,
                            userId
                    );
                }

                String updateRequestSql = "UPDATE inventory.StockTransferRequests " +
                        "SET SourceBranchId = ?, Status = 'APPROVED', ApprovedBy = ?, DecidedAt = SYSDATETIME(), " +
                        "Note = ?, DecisionNote = ? WHERE RequestId = ? AND Status = 'REQUESTED'";
                try (PreparedStatement upPs = conn.prepareStatement(updateRequestSql)) {
                    upPs.setInt(1, effectiveSourceBranchId);
                    upPs.setInt(2, userId);
                    upPs.setString(3, mergedNote);
                    upPs.setString(4, approvalNote);
                    upPs.setLong(5, requestId);
                    if (upPs.executeUpdate() != 1) {
                        throw new IllegalStateException("Yêu cầu đã được xử lý bởi một giao dịch khác");
                    }
                    String updateDetailSql = "UPDATE inventory.StockTransferRequestDetails " +
                            "SET ApprovedQuantity = ? WHERE RequestDetailId = ? AND RequestId = ?";
                    try (PreparedStatement detailPs = conn.prepareStatement(updateDetailSql)) {
                        for (StockTransferRequestItem item : items) {
                            int approved = approvedQuantities.getOrDefault(
                                    item.getId(), item.getRequestedQuantity());
                            item.setApprovedQuantity(approved);
                            detailPs.setBigDecimal(1, java.math.BigDecimal.valueOf(approved));
                            detailPs.setLong(2, item.getId());
                            detailPs.setLong(3, requestId);
                            if (detailPs.executeUpdate() != 1) {
                                throw new IllegalStateException("Không cập nhật được dòng yêu cầu #" + item.getId());
                            }
                        }
                    }
                }

                StockTransferRequestDto updatedDto = new StockTransferRequestDto();
                updatedDto.id = currentDto.id;
                updatedDto.requestCode = currentDto.requestCode;
                updatedDto.requestingBranchId = currentDto.requestingBranchId;
                updatedDto.sourceBranchId = effectiveSourceBranchId;
                updatedDto.status = "APPROVED";
                updatedDto.note = mergedNote;
                updatedDto.createdBy = currentDto.createdBy;
                updatedDto.createdAt = currentDto.createdAt;
                updatedDto.items = items;

                conn.commit();
                conn.setAutoCommit(prevAutoCommit);

                ApproveStockTransferRequestResult result = new ApproveStockTransferRequestResult();
                result.request = updatedDto;
                result.generatedTransferCode = transferCode;
                result.generatedTransferId = generatedTransferId;
                return result;
            } catch (Exception ex) {
                try {
                    conn.rollback();
                    conn.setAutoCommit(prevAutoCommit);
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof RuntimeException) {
                    throw (RuntimeException) ex;
                }
                if (ex instanceof SQLException) {
                    throw (SQLException) ex;
                }
                throw new RuntimeException("Lỗi khi duyệt yêu cầu bổ sung hàng và sinh phiếu chuyển kho", ex);
            }
        }
    }

    private List<StockTransferItem> allocateRequestItems(
            Connection conn,
            int sourceBranchId,
            List<StockTransferRequestItem> requestedItems,
            Map<Long, Integer> approvedQuantities
    ) throws SQLException {
        Map<Long, java.math.BigDecimal> remainingByLot = new HashMap<>();
        Map<String, StockTransferItem> allocatedByLot = new LinkedHashMap<>();

        String sql = "SELECT l.LotId, l.DrugId, l.LotNumber, s.QuantityBase " +
                "FROM inventory.DrugLots l " +
                "JOIN inventory.StockByLot s WITH (UPDLOCK, ROWLOCK) ON s.LotId = l.LotId " +
                "WHERE l.BranchId = ? AND l.DrugId = ? AND l.IsBlocked = 0 " +
                "AND l.ExpiryDate >= CAST(SYSDATETIME() AS DATE) AND s.QuantityBase > 0 " +
                "AND (? IS NULL OR l.LotId = ?) ORDER BY l.ExpiryDate, l.LotId";

        for (StockTransferRequestItem requestItem : requestedItems) {
            int needed = approvedQuantities.getOrDefault(
                    requestItem.getId(), requestItem.getRequestedQuantity());
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, sourceBranchId);
                ps.setInt(2, requestItem.getDrugId());
                if (requestItem.getLotId() == null) {
                    ps.setNull(3, Types.BIGINT);
                    ps.setNull(4, Types.BIGINT);
                } else {
                    ps.setLong(3, requestItem.getLotId());
                    ps.setLong(4, requestItem.getLotId());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next() && needed > 0) {
                        long lotId = rs.getLong("LotId");
                        java.math.BigDecimal availableDecimal = remainingByLot.get(lotId);
                        if (availableDecimal == null) {
                            availableDecimal = rs.getBigDecimal("QuantityBase");
                        }
                        int available;
                        try {
                            available = availableDecimal.intValueExact();
                        } catch (ArithmeticException e) {
                            throw new IllegalStateException("Tồn kho lô " + lotId + " không phải số nguyên", e);
                        }
                        int amount = Math.min(needed, available);
                        if (amount <= 0) {
                            continue;
                        }
                        int drugId = rs.getInt("DrugId");
                        String allocationKey = drugId + ":" + lotId;
                        StockTransferItem transferItem = allocatedByLot.get(allocationKey);
                        if (transferItem == null) {
                            transferItem = new StockTransferItem();
                            transferItem.setDrugId(drugId);
                            transferItem.setLotId(Math.toIntExact(lotId));
                            transferItem.setLotNumber(rs.getString("LotNumber"));
                            transferItem.setQuantity(0);
                            allocatedByLot.put(allocationKey, transferItem);
                        }
                        transferItem.setQuantity(Math.addExact(transferItem.getQuantity(), amount));
                        remainingByLot.put(lotId, availableDecimal.subtract(java.math.BigDecimal.valueOf(amount)));
                        needed -= amount;
                    }
                }
            }
            if (needed > 0) {
                throw new IllegalArgumentException(
                        "Không đủ tồn kho hợp lệ tại chi nhánh nguồn cho thuốc " + requestItem.getDrugId());
            }
        }
        return new ArrayList<>(allocatedByLot.values());
    }

    private Map<Long, List<StockTransferRequestItem>> findItemsByRequestIds(Connection conn, List<Long> requestIds) throws SQLException {
        String placeholders = String.join(",", Collections.nCopies(requestIds.size(), "?"));
        String sql = "SELECT c.RequestDetailId AS id, c.RequestId AS yeu_cau_id, " +
                "c.DrugId AS drug_id, c.PreferredLotId AS lot_id, l.LotNumber AS so_lo, " +
                "c.RequestedQuantity AS so_luong_yeu_cau, c.ApprovedQuantity AS so_luong_duyet " +
                "FROM inventory.StockTransferRequestDetails c " +
                "LEFT JOIN inventory.DrugLots l ON c.PreferredLotId = l.LotId " +
                "WHERE c.RequestId IN (" + placeholders + ")";

        Map<Long, List<StockTransferRequestItem>> result = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < requestIds.size(); i++) {
                ps.setLong(i + 1, requestIds.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StockTransferRequestItem item = new StockTransferRequestItem();
                    item.setId(rs.getLong("id"));
                    item.setRequestId(rs.getLong("yeu_cau_id"));
                    item.setDrugId(rs.getInt("drug_id"));
                    long rawLot = rs.getLong("lot_id");
                    item.setLotId(rs.wasNull() ? null : Math.toIntExact(rawLot));
                    item.setLotNumber(rs.getString("so_lo"));
                    item.setRequestedQuantity(rs.getBigDecimal("so_luong_yeu_cau").intValueExact());
                    java.math.BigDecimal approved = rs.getBigDecimal("so_luong_duyet");
                    item.setApprovedQuantity(approved == null ? null : approved.intValueExact());

                    result.computeIfAbsent(item.getRequestId(), k -> new ArrayList<>()).add(item);
                }
            }
        }
        return result;
    }

    private void setParameters(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object p = params.get(i);
            if (p instanceof Integer) {
                ps.setInt(i + 1, (Integer) p);
            } else if (p instanceof String) {
                ps.setString(i + 1, (String) p);
            }
        }
    }

    private StockTransferRequestDto mapRowToDto(ResultSet rs) throws SQLException {
        StockTransferRequestDto dto = new StockTransferRequestDto();
        dto.id = rs.getLong("id");
        dto.requestCode = rs.getString("ma_yeu_cau");
        dto.requestingBranchId = rs.getInt("chi_nhanh_yeu_cau_id");
        int rawSrc = rs.getInt("chi_nhanh_nguon_id");
        dto.sourceBranchId = rs.wasNull() ? null : rawSrc;
        dto.status = rs.getString("trang_thai");
        dto.note = rs.getString("ghi_chu");
        dto.createdBy = rs.getInt("nguoi_tao");
        Timestamp created = rs.getTimestamp("ngay_tao");
        dto.createdAt = (created != null) ? created.toLocalDateTime() : null;
        return dto;
    }
}