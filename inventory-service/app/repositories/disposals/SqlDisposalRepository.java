package repositories.disposals;

import models.disposals.Disposal;
import models.disposals.DisposalDetail;
import play.db.Database;
import services.StockLedgerService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Singleton
public class SqlDisposalRepository implements DisposalRepository {

    private final Database db;
    private final StockLedgerService ledgerService;

    @Inject
    public SqlDisposalRepository(Database db, StockLedgerService ledgerService) {
        this.db = db;
        this.ledgerService = ledgerService;
    }

    @Override
    public Optional<LotStockSnapshot> findLotStock(Long branchId, Long lotId) {
        String sql = "SELECT l.BranchId, l.DrugId, l.LotId, l.LotNumber, s.QuantityBase " +
                "FROM inventory.DrugLots l JOIN inventory.StockByLot s ON s.LotId = l.LotId " +
                "WHERE l.BranchId = ? AND l.LotId = ?";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, branchId);
            ps.setLong(2, lotId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new LotStockSnapshot(
                        rs.getLong("BranchId"),
                        rs.getLong("DrugId"),
                        rs.getLong("LotId"),
                        rs.getString("LotNumber"),
                        rs.getBigDecimal("QuantityBase").intValueExact()));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi đọc tồn lô #" + lotId, e);
        }
    }

    @Override
    public int updateLotStock(Long branchId, Long drugId, Long lotId, int newQuantity) {
        String sql = "UPDATE s SET QuantityBase = ?, UpdatedAt = SYSDATETIME() " +
                "FROM inventory.StockByLot s JOIN inventory.DrugLots l ON l.LotId = s.LotId " +
                "WHERE l.BranchId = ? AND l.DrugId = ? AND l.LotId = ?";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, newQuantity);
            ps.setLong(2, branchId);
            ps.setLong(3, drugId);
            ps.setLong(4, lotId);
            if (ps.executeUpdate() != 1) {
                throw new IllegalStateException("Không tìm thấy lô #" + lotId + " tại chi nhánh #" + branchId);
            }
            return newQuantity;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi cập nhật tồn lô #" + lotId, e);
        }
    }

    @Override
    public Disposal saveDisposal(Disposal disposal) {
        return persistDisposal(disposal, false);
    }

    @Override
    public Disposal saveDisposalAtomically(Disposal disposal) {
        return persistDisposal(disposal, true);
    }

    private Disposal persistDisposal(Disposal disposal, boolean updateStock) {
        try (Connection conn = db.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                if (updateStock) {
                    validateAndLockStock(conn, disposal);
                }
                insertHeader(conn, disposal);
                insertDetails(conn, disposal);
                if (updateStock) {
                    applyStockAndLedger(conn, disposal);
                }
                conn.commit();
                conn.setAutoCommit(previousAutoCommit);
                return disposal;
            } catch (Exception e) {
                rollback(conn, previousAutoCommit, e);
                if (e instanceof RuntimeException) throw (RuntimeException) e;
                throw new IllegalStateException("Lỗi khi lưu phiếu hủy", e);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể kết nối cơ sở dữ liệu khi lưu phiếu hủy", e);
        }
    }

    @Override
    public Optional<Disposal> findById(Long disposalId) {
        String sql = "SELECT DisposalId, DisposalCode, BranchId, CreatedBy, DisposalDate, Status, Reason, Note " +
                "FROM inventory.Disposals WHERE DisposalId = ?";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, disposalId);
            Disposal disposal;
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                disposal = mapHeader(rs);
            }
            List<DisposalDetail> details = findDetails(conn, disposalId);
            disposal.setDetails(details);
            disposal.setTotalQuantity(details.stream().mapToInt(DisposalDetail::getQuantity).sum());
            return Optional.of(disposal);
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi đọc phiếu hủy #" + disposalId, e);
        }
    }

    @Override
    public List<Disposal> findByBranchId(Long branchId) {
        String sql = "SELECT DisposalId, DisposalCode, BranchId, CreatedBy, DisposalDate, Status, Reason, Note " +
                "FROM inventory.Disposals WHERE BranchId = ? ORDER BY DisposalDate DESC, DisposalId DESC";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, branchId);
            List<Disposal> disposals = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) disposals.add(mapHeader(rs));
            }
            for (Disposal disposal : disposals) {
                List<DisposalDetail> details = findDetails(conn, disposal.getId());
                disposal.setDetails(details);
                disposal.setTotalQuantity(details.stream().mapToInt(DisposalDetail::getQuantity).sum());
            }
            return disposals;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi tra cứu phiếu hủy tại chi nhánh #" + branchId, e);
        }
    }

    @Override
    public List<DisposalDetail> findDetailsByDisposalId(Long disposalId) {
        try (Connection conn = db.getConnection()) {
            return findDetails(conn, disposalId);
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi đọc chi tiết phiếu hủy #" + disposalId, e);
        }
    }

    private void validateAndLockStock(Connection conn, Disposal disposal) throws SQLException {
        String sql = "SELECT s.QuantityBase FROM inventory.StockByLot s WITH (UPDLOCK, ROWLOCK) " +
                "JOIN inventory.DrugLots l ON l.LotId = s.LotId " +
                "WHERE l.BranchId = ? AND l.DrugId = ? AND l.LotId = ?";
        for (DisposalDetail detail : disposal.getDetails()) {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, disposal.getBranchId());
                ps.setLong(2, detail.getDrugId());
                ps.setLong(3, detail.getLotId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("Không tìm thấy tồn lô #" + detail.getLotId());
                    }
                    int current = rs.getBigDecimal("QuantityBase").intValueExact();
                    if (current != detail.getBeforeQuantity()) {
                        throw new IllegalStateException("Tồn lô #" + detail.getLotId() +
                                " đã thay đổi; hãy tải lại và lập phiếu hủy mới");
                    }
                    if (detail.getQuantity() <= 0 || current < detail.getQuantity()) {
                        throw new IllegalArgumentException("Số lượng hủy vượt quá tồn lô #" + detail.getLotId());
                    }
                }
            }
        }
    }

    private void insertHeader(Connection conn, Disposal disposal) throws SQLException {
        String sql = "INSERT INTO inventory.Disposals " +
                "(DisposalCode, BranchId, CreatedBy, ApprovedBy, DisposalDate, Status, Reason, Note) " +
                "VALUES (?, ?, ?, ?, ?, 'APPROVED', ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, disposal.getDisposalCode());
            ps.setLong(2, disposal.getBranchId());
            ps.setLong(3, disposal.getCreatedBy());
            ps.setLong(4, disposal.getCreatedBy());
            ps.setTimestamp(5, Timestamp.from(disposal.getCreatedAt() == null ? Instant.now() : disposal.getCreatedAt()));
            ps.setString(6, disposal.getReason());
            ps.setString(7, disposal.getNote());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Không lấy được DisposalId vừa tạo");
                disposal.setId(keys.getLong(1));
            }
        }
    }

    private void insertDetails(Connection conn, Disposal disposal) throws SQLException {
        String sql = "INSERT INTO inventory.DisposalDetails " +
                "(DisposalId, LotId, QuantityBase, BeforeQuantity, AfterQuantity, LineReason, Note) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (DisposalDetail detail : disposal.getDetails()) {
                ps.setLong(1, disposal.getId());
                ps.setLong(2, detail.getLotId());
                ps.setBigDecimal(3, java.math.BigDecimal.valueOf(detail.getQuantity()));
                ps.setInt(4, detail.getBeforeQuantity());
                ps.setInt(5, detail.getAfterQuantity());
                ps.setString(6, detail.getDisposalReason());
                ps.setString(7, detail.getNote());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Không lấy được DisposalDetailId");
                    detail.setId(keys.getLong(1));
                }
                detail.setDisposalId(disposal.getId());
            }
        }
    }

    private void applyStockAndLedger(Connection conn, Disposal disposal) throws SQLException {
        String sql = "UPDATE s SET QuantityBase = ?, UpdatedAt = SYSDATETIME() " +
                "FROM inventory.StockByLot s JOIN inventory.DrugLots l ON l.LotId = s.LotId " +
                "WHERE l.BranchId = ? AND l.DrugId = ? AND l.LotId = ? AND s.QuantityBase = ?";
        for (DisposalDetail detail : disposal.getDetails()) {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, detail.getAfterQuantity());
                ps.setLong(2, disposal.getBranchId());
                ps.setLong(3, detail.getDrugId());
                ps.setLong(4, detail.getLotId());
                ps.setInt(5, detail.getBeforeQuantity());
                if (ps.executeUpdate() != 1) {
                    throw new IllegalStateException("Tồn lô #" + detail.getLotId() + " đã thay đổi trong lúc hủy");
                }
            }
            ledgerService.recordMovement(
                    conn,
                    Math.toIntExact(disposal.getBranchId()),
                    Math.toIntExact(detail.getDrugId()),
                    Math.toIntExact(detail.getLotId()),
                    "DISPOSAL",
                    -detail.getQuantity(),
                    detail.getAfterQuantity(),
                    null,
                    "DISPOSAL",
                    disposal.getId(),
                    disposal.getDisposalCode(),
                    detail.getDisposalReason(),
                    Math.toIntExact(disposal.getCreatedBy()));
        }
    }

    private List<DisposalDetail> findDetails(Connection conn, Long disposalId) throws SQLException {
        String sql = "SELECT d.DisposalDetailId, d.DisposalId, l.DrugId, d.LotId, l.LotNumber, " +
                "d.BeforeQuantity, d.QuantityBase, d.AfterQuantity, d.LineReason, d.Note " +
                "FROM inventory.DisposalDetails d JOIN inventory.DrugLots l ON l.LotId = d.LotId " +
                "WHERE d.DisposalId = ? ORDER BY d.DisposalDetailId";
        List<DisposalDetail> details = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, disposalId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DisposalDetail detail = new DisposalDetail();
                    detail.setId(rs.getLong("DisposalDetailId"));
                    detail.setDisposalId(rs.getLong("DisposalId"));
                    detail.setDrugId(rs.getLong("DrugId"));
                    detail.setLotId(rs.getLong("LotId"));
                    detail.setLotNumber(rs.getString("LotNumber"));
                    detail.setBeforeQuantity(rs.getBigDecimal("BeforeQuantity").intValueExact());
                    detail.setQuantity(rs.getBigDecimal("QuantityBase").intValueExact());
                    detail.setAfterQuantity(rs.getBigDecimal("AfterQuantity").intValueExact());
                    detail.setDisposalReason(rs.getString("LineReason"));
                    detail.setNote(rs.getString("Note"));
                    details.add(detail);
                }
            }
        }
        return details;
    }

    private Disposal mapHeader(ResultSet rs) throws SQLException {
        Disposal disposal = new Disposal();
        disposal.setId(rs.getLong("DisposalId"));
        disposal.setDisposalCode(rs.getString("DisposalCode"));
        disposal.setBranchId(rs.getLong("BranchId"));
        disposal.setCreatedBy(rs.getLong("CreatedBy"));
        disposal.setCreatedAt(rs.getTimestamp("DisposalDate").toInstant());
        disposal.setReason(rs.getString("Reason"));
        disposal.setNote(rs.getString("Note"));
        String status = rs.getString("Status");
        disposal.setStatus("APPROVED".equalsIgnoreCase(status)
                ? Disposal.STATUS_COMPLETED
                : "CANCELLED".equalsIgnoreCase(status) ? Disposal.STATUS_CANCELLED : status);
        return disposal;
    }

    private void rollback(Connection conn, boolean previousAutoCommit, Exception failure) {
        try {
            conn.rollback();
            conn.setAutoCommit(previousAutoCommit);
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }
}
