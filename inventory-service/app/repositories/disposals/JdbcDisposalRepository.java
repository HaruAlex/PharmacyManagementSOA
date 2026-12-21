package repositories.disposals;

import models.disposals.Disposal;
import models.disposals.DisposalDetail;
import models.disposals.DisposalResult;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Singleton
public class JdbcDisposalRepository implements DisposalRepository {

    private final Database database;

    @Inject
    public JdbcDisposalRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<LotStockSnapshot> findLotStock(Long branchId, Long lotId) {
        String sql = "SELECT l.BranchId, l.DrugId, l.LotId, l.LotNumber, s.QuantityBase " +
                "FROM inventory.DrugLots l " +
                "JOIN inventory.StockByLot s ON s.LotId = l.LotId " +
                "WHERE l.BranchId = ? AND l.LotId = ?";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, branchId);
            statement.setLong(2, lotId);
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return Optional.empty();
                }
                return Optional.of(new LotStockSnapshot(
                        results.getLong("BranchId"),
                        results.getLong("DrugId"),
                        results.getLong("LotId"),
                        results.getString("LotNumber"),
                        toWholeQuantity(results.getBigDecimal("QuantityBase"))));
            }
        } catch (SQLException e) {
            throw databaseFailure("tra cứu tồn kho lô thuốc để lập phiếu hủy", e);
        }
    }

    @Override
    public DisposalResult commitDisposal(Disposal disposal) {
        validateDisposal(disposal);
        String insertDisposal = "INSERT INTO inventory.Disposals " +
                "(DisposalCode, BranchId, CreatedBy, ApprovedBy, Status, Reason, Note) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";
        String insertDetail = "INSERT INTO inventory.DisposalDetails " +
                "(DisposalId, LotId, QuantityBase, BeforeQuantity, AfterQuantity, DisposalReason, Note) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";
        String updateStock = "UPDATE inventory.StockByLot SET QuantityBase = QuantityBase - ?, " +
                "UpdatedAt = SYSDATETIME() WHERE LotId = ? AND QuantityBase = ?";
        String insertLedger = "INSERT INTO inventory.StockLedger " +
                "(BranchId, DrugId, LotId, TransactionType, ReferenceType, ReferenceId, " +
                "QuantityChange, UnitCostBase, CreatedBy, Note) " +
                "VALUES (?, ?, ?, 'DISPOSAL', 'DISPOSAL', ?, ?, ?, ?, ?)";

        try (Connection connection = database.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                Map<Long, LockedLot> lockedLots = lockLots(connection, disposal);
                try (PreparedStatement statement = connection.prepareStatement(
                        insertDisposal, Statement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, disposal.getDisposalCode());
                    statement.setLong(2, disposal.getBranchId());
                    statement.setLong(3, disposal.getCreatedBy());
                    statement.setLong(4, disposal.getCreatedBy());
                    statement.setString(5, Disposal.STATUS_COMPLETED);
                    statement.setString(6, disposal.getReason());
                    setNullableString(statement, 7, disposal.getNote());
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("SQL Server không trả về DisposalId vừa tạo");
                        }
                        disposal.setId(keys.getLong(1));
                    }
                }

                List<DisposalDetail> savedDetails = new ArrayList<>();
                for (int i = 0; i < disposal.getDetails().size(); i++) {
                    DisposalDetail detail = disposal.getDetails().get(i);
                    LockedLot lot = lockedLots.get(detail.getLotId());
                    detail.setDisposalId(disposal.getId());
                    detail.setDrugId(lot.drugId);
                    detail.setLotNumber(lot.lotNumber);
                    detail.setCreatedAt(Instant.now());

                    try (PreparedStatement statement = connection.prepareStatement(
                            insertDetail, Statement.RETURN_GENERATED_KEYS)) {
                        statement.setLong(1, disposal.getId());
                        statement.setLong(2, detail.getLotId());
                        statement.setBigDecimal(3, BigDecimal.valueOf(detail.getQuantity()));
                        statement.setBigDecimal(4, BigDecimal.valueOf(detail.getBeforeQuantity()));
                        statement.setBigDecimal(5, BigDecimal.valueOf(detail.getAfterQuantity()));
                        statement.setString(6, detail.getDisposalReason());
                        setNullableString(statement, 7, detail.getNote());
                        statement.executeUpdate();
                        try (ResultSet keys = statement.getGeneratedKeys()) {
                            if (!keys.next()) {
                                throw new SQLException("SQL Server không trả về DisposalDetailId vừa tạo");
                            }
                            detail.setId(keys.getLong(1));
                        }
                    }

                    try (PreparedStatement statement = connection.prepareStatement(updateStock)) {
                        statement.setBigDecimal(1, BigDecimal.valueOf(detail.getQuantity()));
                        statement.setLong(2, detail.getLotId());
                        statement.setBigDecimal(3, BigDecimal.valueOf(detail.getBeforeQuantity()));
                        if (statement.executeUpdate() != 1) {
                            throw new IllegalStateException("Tồn kho lô thuốc đã thay đổi, hãy tải lại dữ liệu");
                        }
                    }

                    try (PreparedStatement statement = connection.prepareStatement(insertLedger)) {
                        statement.setLong(1, disposal.getBranchId());
                        statement.setLong(2, lot.drugId);
                        statement.setLong(3, detail.getLotId());
                        statement.setLong(4, disposal.getId());
                        statement.setBigDecimal(5, BigDecimal.valueOf(-detail.getQuantity()));
                        statement.setBigDecimal(6, lot.unitCostBase);
                        statement.setLong(7, disposal.getCreatedBy());
                        setNullableString(statement, 8, detail.getNote() == null ? disposal.getNote() : detail.getNote());
                        statement.executeUpdate();
                    }
                    savedDetails.add(detail);
                }
                connection.commit();
                connection.setAutoCommit(previousAutoCommit);
                disposal.setStatus(Disposal.STATUS_COMPLETED);
                disposal.setDetails(savedDetails);
                return new DisposalResult(disposal, savedDetails);
            } catch (Exception e) {
                rollback(connection, previousAutoCommit, e);
                if (e instanceof SQLException) {
                    throw databaseFailure("lưu phiếu hủy và cập nhật tồn kho", (SQLException) e);
                }
                if (e instanceof RuntimeException) {
                    throw (RuntimeException) e;
                }
                throw new IllegalStateException("Không thể lưu phiếu hủy thuốc", e);
            }
        } catch (SQLException e) {
            throw databaseFailure("lưu phiếu hủy và cập nhật tồn kho", e);
        }
    }

    @Override
    public Optional<Disposal> findById(Long disposalId) {
        String sql = disposalSelect() + "WHERE d.DisposalId = ?";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, disposalId);
            Disposal disposal;
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return Optional.empty();
                }
                disposal = mapDisposal(results);
            }
            attachDetails(connection, disposal);
            return Optional.of(disposal);
        } catch (SQLException e) {
            throw databaseFailure("tra cứu phiếu hủy", e);
        }
    }

    @Override
    public Optional<Disposal> findById(Long disposalId, Long branchScope) {
        String sql = disposalSelect() + "WHERE d.DisposalId = ?" +
                (branchScope == null ? "" : " AND d.BranchId = ?");
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, disposalId);
            if (branchScope != null) {
                statement.setLong(2, branchScope);
            }
            Disposal disposal;
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return Optional.empty();
                }
                disposal = mapDisposal(results);
            }
            attachDetails(connection, disposal);
            return Optional.of(disposal);
        } catch (SQLException e) {
            throw databaseFailure("tra cứu phiếu hủy theo chi nhánh", e);
        }
    }

    @Override
    public List<Disposal> findByBranchId(Long branchId) {
        String sql = disposalSelect() + (branchId == null ? "" : "WHERE d.BranchId = ?") +
                " ORDER BY d.DisposalDate DESC, d.DisposalId DESC";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (branchId != null) {
                statement.setLong(1, branchId);
            }

            List<Disposal> disposals = new ArrayList<>();
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    disposals.add(mapDisposal(results));
                }
            }

            for (Disposal disposal : disposals) {
                attachDetails(connection, disposal);
            }
            return disposals;
        } catch (SQLException e) {
            throw databaseFailure("tra cứu danh sách phiếu hủy", e);
        }
    }

    @Override
    public Optional<Disposal> approveDisposal(Long disposalId, Long branchScope, Long actorId) {
        Optional<Disposal> found = findById(disposalId, branchScope);
        if (found.isEmpty()) return Optional.empty();
        Disposal disposal = found.get();
        if (Disposal.STATUS_COMPLETED.equals(disposal.getStatus())) return found;
        if (!"DRAFT".equals(disposal.getStatus())) {
            throw new IllegalStateException("Phiếu hủy không ở trạng thái DRAFT");
        }
        if (!transitionStatus(disposalId, branchScope, "DRAFT", Disposal.STATUS_COMPLETED)) {
            throw new IllegalStateException("Phiếu hủy đã thay đổi trạng thái");
        }
        disposal.setStatus(Disposal.STATUS_COMPLETED);
        return Optional.of(disposal);
    }

    @Override
    public Optional<Disposal> cancelDisposal(Long disposalId, Long branchScope, Long actorId) {
        Optional<Disposal> found = findById(disposalId, branchScope);
        if (found.isEmpty()) return Optional.empty();
        Disposal disposal = found.get();
        if (Disposal.STATUS_CANCELLED.equals(disposal.getStatus())) return found;
        if (!Disposal.STATUS_COMPLETED.equals(disposal.getStatus())) {
            throw new IllegalStateException("Chỉ hủy được phiếu hủy đã duyệt");
        }
        try (Connection connection = database.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement lock = connection.prepareStatement(
                        "SELECT DisposalId FROM inventory.Disposals WITH (UPDLOCK, HOLDLOCK) " +
                                "WHERE DisposalId=? AND Status=?"
                                + (branchScope == null ? "" : " AND BranchId=?"))) {
                    lock.setLong(1, disposalId);
                    lock.setString(2, Disposal.STATUS_COMPLETED);
                    if (branchScope != null) lock.setLong(3, branchScope);
                    try (ResultSet rs = lock.executeQuery()) {
                        if (!rs.next()) throw new IllegalStateException("Phiếu hủy đã thay đổi");
                    }
                }
                for (DisposalDetail detail : findDetails(connection, disposalId)) {
                    try (PreparedStatement restore = connection.prepareStatement(
                            "UPDATE inventory.StockByLot SET QuantityBase=QuantityBase+?, " +
                                    "UpdatedAt=SYSDATETIME() WHERE LotId=? AND QuantityBase=?")) {
                        restore.setBigDecimal(1, BigDecimal.valueOf(detail.getQuantity()));
                        restore.setLong(2, detail.getLotId());
                        restore.setBigDecimal(3, BigDecimal.valueOf(detail.getAfterQuantity()));
                        if (restore.executeUpdate() != 1) {
                            throw new IllegalStateException("Tồn kho lô đã thay đổi");
                        }
                    }
                    try (PreparedStatement ledger = connection.prepareStatement(
                            "INSERT INTO inventory.StockLedger " +
                                    "(BranchId,DrugId,LotId,TransactionType,ReferenceType,ReferenceId," +
                                    "QuantityChange,UnitCostBase,CreatedBy,Note) " +
                                    "SELECT ?,DrugId,LotId,'DISPOSAL_CANCEL','DISPOSAL',?, ?,UnitCostBase,?,?" +
                                    " FROM inventory.DrugLots WHERE LotId=?")) {
                        ledger.setLong(1, disposal.getBranchId());
                        ledger.setLong(2, disposalId);
                        ledger.setBigDecimal(3, BigDecimal.valueOf(detail.getQuantity()));
                        ledger.setLong(4, actorId);
                        ledger.setString(5, "Hủy phiếu hủy thuốc");
                        ledger.setLong(6, detail.getLotId());
                        ledger.executeUpdate();
                    }
                }
                try (PreparedStatement status = connection.prepareStatement(
                        "UPDATE inventory.Disposals SET Status=?, ApprovedBy=NULL " +
                                "WHERE DisposalId=? AND Status=?")) {
                    status.setString(1, Disposal.STATUS_CANCELLED);
                    status.setLong(2, disposalId);
                    status.setString(3, Disposal.STATUS_COMPLETED);
                    if (status.executeUpdate() != 1) {
                        throw new IllegalStateException("Phiếu hủy đã thay đổi");
                    }
                }
                connection.commit();
                connection.setAutoCommit(previousAutoCommit);
                disposal.setStatus(Disposal.STATUS_CANCELLED);
                return Optional.of(disposal);
            } catch (Exception e) {
                rollback(connection, previousAutoCommit, e);
                if (e instanceof RuntimeException) throw (RuntimeException) e;
                throw new IllegalStateException("Không thể hủy phiếu hủy thuốc", e);
            }
        } catch (SQLException e) {
            throw databaseFailure("hủy phiếu hủy thuốc", e);
        }
    }

    @Override
    public Optional<Disposal> markDisposed(Long disposalId, Long branchScope, Long actorId) {
        Optional<Disposal> found = findById(disposalId, branchScope);
        if (found.isEmpty()) return Optional.empty();
        Disposal disposal = found.get();
        if (Disposal.STATUS_MARKED_DISPOSED.equals(disposal.getStatus())) return found;
        if (!Disposal.STATUS_COMPLETED.equals(disposal.getStatus())) {
            throw new IllegalStateException("Chỉ đánh dấu hoàn tất phiếu đã duyệt");
        }
        if (!transitionStatus(disposalId, branchScope,
                Disposal.STATUS_COMPLETED, Disposal.STATUS_MARKED_DISPOSED)) {
            throw new IllegalStateException("Phiếu hủy đã thay đổi trạng thái");
        }
        disposal.setStatus(Disposal.STATUS_MARKED_DISPOSED);
        return Optional.of(disposal);
    }

    private boolean transitionStatus(Long disposalId, Long branchScope,
                                     String expectedStatus, String newStatus) {
        String sql = "UPDATE inventory.Disposals SET Status=? " +
                "WHERE DisposalId=? AND Status=?"
                + (branchScope == null ? "" : " AND BranchId=?");
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newStatus);
            statement.setLong(2, disposalId);
            statement.setString(3, expectedStatus);
            if (branchScope != null) statement.setLong(4, branchScope);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw databaseFailure("chuyển trạng thái phiếu hủy", e);
        }
    }

    private Map<Long, LockedLot> lockLots(Connection connection, Disposal disposal) throws SQLException {
        String sql = "SELECT l.DrugId, l.LotNumber, l.UnitCostBase, s.QuantityBase " +
                "FROM inventory.DrugLots l WITH (UPDLOCK, ROWLOCK) " +
                "JOIN inventory.StockByLot s WITH (UPDLOCK, ROWLOCK) ON s.LotId = l.LotId " +
                "WHERE l.BranchId = ? AND l.LotId = ?";
        Map<Long, LockedLot> lots = new HashMap<>();
        Set<Long> lotIds = new HashSet<>();
        List<DisposalDetail> orderedDetails = new ArrayList<>(disposal.getDetails());
        orderedDetails.sort(Comparator.comparing(DisposalDetail::getLotId));
        for (DisposalDetail detail : orderedDetails) {
            if (!lotIds.add(detail.getLotId())) {
                throw new IllegalArgumentException("Không thể hủy cùng một lô nhiều lần trong một phiếu");
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, disposal.getBranchId());
                statement.setLong(2, detail.getLotId());
                try (ResultSet results = statement.executeQuery()) {
                    if (!results.next()) {
                        throw new IllegalArgumentException("Không tìm thấy lô thuốc trong tồn kho chi nhánh");
                    }
                    int currentQuantity = toWholeQuantity(results.getBigDecimal("QuantityBase"));
                    if (currentQuantity != detail.getBeforeQuantity()) {
                        throw new IllegalStateException("Tồn kho lô thuốc đã thay đổi, hãy tải lại dữ liệu");
                    }
                    if (detail.getQuantity() <= 0 || currentQuantity < detail.getQuantity()
                            || detail.getAfterQuantity() != currentQuantity - detail.getQuantity()) {
                        throw new IllegalStateException("Số lượng hủy không còn hợp lệ với tồn kho hiện tại");
                    }
                    lots.put(detail.getLotId(), new LockedLot(
                            results.getLong("DrugId"), results.getString("LotNumber"),
                            results.getBigDecimal("UnitCostBase")));
                }
            }
        }
        return lots;
    }

    private List<DisposalDetail> findDetails(Connection connection, Long disposalId) throws SQLException {
        String sql = "SELECT dd.DisposalDetailId, dd.DisposalId, l.DrugId, dd.LotId, l.LotNumber, " +
                "dd.BeforeQuantity, dd.QuantityBase, dd.AfterQuantity, dd.DisposalReason, dd.Note, dd.CreatedAt " +
                "FROM inventory.DisposalDetails dd " +
                "JOIN inventory.DrugLots l ON l.LotId = dd.LotId " +
                "WHERE dd.DisposalId = ? ORDER BY dd.DisposalDetailId";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, disposalId);
            try (ResultSet results = statement.executeQuery()) {
                List<DisposalDetail> details = new ArrayList<>();
                while (results.next()) {
                    DisposalDetail detail = new DisposalDetail();
                    detail.setId(results.getLong("DisposalDetailId"));
                    detail.setDisposalId(results.getLong("DisposalId"));
                    detail.setDrugId(results.getLong("DrugId"));
                    detail.setLotId(results.getLong("LotId"));
                    detail.setLotNumber(results.getString("LotNumber"));
                    detail.setBeforeQuantity(nullableWholeQuantity(results, "BeforeQuantity"));
                    detail.setQuantity(toWholeQuantity(results.getBigDecimal("QuantityBase")));
                    detail.setAfterQuantity(nullableWholeQuantity(results, "AfterQuantity"));
                    detail.setDisposalReason(results.getString("DisposalReason"));
                    detail.setNote(results.getString("Note"));
                    Timestamp createdAt = results.getTimestamp("CreatedAt");
                    detail.setCreatedAt(createdAt == null ? null : createdAt.toInstant());
                    details.add(detail);
                }

                return details;
            }
        }
    }

    private void attachDetails(Connection connection, Disposal disposal) throws SQLException {
        List<DisposalDetail> details = findDetails(connection, disposal.getId());
        disposal.setDetails(details);
        disposal.setTotalQuantity(details.stream()
                .map(DisposalDetail::getQuantity)
                .reduce(0, Math::addExact));
    }

    private String disposalSelect() {
        return "SELECT d.DisposalId, d.DisposalCode, d.BranchId, d.CreatedBy, d.DisposalDate, " +
                "d.Status, d.Reason, d.Note FROM inventory.Disposals d ";
    }

    private Disposal mapDisposal(ResultSet results) throws SQLException {
        Disposal disposal = new Disposal();
        disposal.setId(results.getLong("DisposalId"));
        disposal.setDisposalCode(results.getString("DisposalCode"));
        disposal.setBranchId(results.getLong("BranchId"));
        disposal.setCreatedBy(results.getLong("CreatedBy"));
        Timestamp createdAt = results.getTimestamp("DisposalDate");
        disposal.setCreatedAt(createdAt == null ? null : createdAt.toInstant());
        disposal.setStatus(results.getString("Status"));
        disposal.setReason(results.getString("Reason"));
        disposal.setNote(results.getString("Note"));
        return disposal;
    }

    private Integer nullableWholeQuantity(ResultSet results, String column) throws SQLException {
        BigDecimal value = results.getBigDecimal(column);
        return value == null ? null : toWholeQuantity(value);
    }

    private int toWholeQuantity(BigDecimal value) {
        try {
            return value.intValueExact();
        } catch (ArithmeticException e) {
            throw new DisposalPersistenceException(
                    "BE-74 chỉ hỗ trợ số lượng hủy nguyên trong hệ thống hiện tại", e);
        }
    }

    private void validateDisposal(Disposal disposal) {
        if (disposal == null || disposal.getBranchId() == null || disposal.getCreatedBy() == null
                || disposal.getDetails() == null || disposal.getDetails().isEmpty()) {
            throw new IllegalArgumentException("Thông tin phiếu hủy không hợp lệ");
        }
        for (DisposalDetail detail : disposal.getDetails()) {
            if (detail == null || detail.getLotId() == null || detail.getBeforeQuantity() == null
                    || detail.getAfterQuantity() == null || detail.getDisposalReason() == null) {
                throw new IllegalArgumentException("Chi tiết phiếu hủy không hợp lệ");
            }
        }
    }

    private void setNullableString(PreparedStatement statement, int index, String value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.NVARCHAR);
        } else {
            statement.setString(index, value);
        }
    }

    private void rollback(Connection connection, boolean previousAutoCommit, Exception original) {
        try {
            connection.rollback();
            connection.setAutoCommit(previousAutoCommit);
        } catch (SQLException rollbackException) {
            original.addSuppressed(rollbackException);
        }
    }

    private DisposalPersistenceException databaseFailure(String operation, SQLException cause) {
        return new DisposalPersistenceException("Lỗi cơ sở dữ liệu khi " + operation, cause);
    }

    private static final class LockedLot {
        private final Long drugId;
        private final String lotNumber;
        private final BigDecimal unitCostBase;

        private LockedLot(Long drugId, String lotNumber, BigDecimal unitCostBase) {
            this.drugId = drugId;
            this.lotNumber = lotNumber;
            this.unitCostBase = unitCostBase;
        }
    }
}
