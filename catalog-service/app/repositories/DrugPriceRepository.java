package repositories;

import models.DrugPrice;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Truy cập JDBC để đọc giá toàn chuỗi theo ngày và giá ghi đè của chi nhánh. */
@Singleton
public class DrugPriceRepository extends CatalogRepositorySupport {
    @Inject
    public DrugPriceRepository(Database db) {
        super(db);
    }

    /** Tìm giá từng đơn vị tại ngày yêu cầu, gồm giá chuỗi và giá ghi đè nếu có. */
    public List<DrugPrice> findPrices(long drugId, Long branchId, LocalDate effectiveOn) {
        return db.withConnection(connection -> {
            List<DrugPrice> prices = new ArrayList<>();
            String unitsSql =
                    "SELECT d.DrugId,d.DrugCode,d.DrugName,u.UnitId,u.UnitCode,u.UnitName," +
                    "CAST(1 AS DECIMAL(18,4)) AS ConversionToBase,1 AS IsSaleUnit,0 AS IsDefault," +
                    "CAST(NULL AS DECIMAL(18,2)) AS LegacySalePrice,1 AS IsBaseUnit " +
                    "FROM catalog.Drugs d JOIN catalog.Units u ON u.UnitId=d.BaseUnitId " +
                    "WHERE d.DrugId=? AND u.IsActive=1 " +
                    "UNION ALL " +
                    "SELECT d.DrugId,d.DrugCode,d.DrugName,u.UnitId,u.UnitCode,u.UnitName," +
                    "c.ConversionToBase,c.IsSaleUnit,c.IsDefault,c.SalePrice,0 AS IsBaseUnit " +
                    "FROM catalog.DrugUnitConversions c " +
                    "JOIN catalog.Drugs d ON d.DrugId=c.DrugId " +
                    "JOIN catalog.Units u ON u.UnitId=c.UnitId " +
                    "WHERE d.DrugId=? AND u.IsActive=1 " +
                    "ORDER BY IsBaseUnit DESC, IsDefault DESC, UnitName";
            try (PreparedStatement statement = connection.prepareStatement(unitsSql)) {
                statement.setLong(1, drugId);
                statement.setLong(2, drugId);
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        DrugPrice price = new DrugPrice();
                        price.setDrugId(rows.getLong("DrugId"));
                        price.setDrugCode(rows.getString("DrugCode"));
                        price.setDrugName(rows.getString("DrugName"));
                        price.setUnitId(rows.getLong("UnitId"));
                        price.setUnitCode(rows.getString("UnitCode"));
                        price.setUnitName(rows.getString("UnitName"));
                        price.setConversionToBase(rows.getBigDecimal("ConversionToBase"));
                        price.setBaseUnit(rows.getBoolean("IsBaseUnit"));
                        price.setSaleUnit(rows.getBoolean("IsSaleUnit"));
                        price.setDefaultUnit(rows.getBoolean("IsDefault"));

                        PricePoint defaultPoint = findPricePoint(
                                connection, null, drugId, price.getUnitId(), effectiveOn);
                        PricePoint defaultPrice = defaultPoint != null && defaultPoint.amount != null
                                ? defaultPoint
                                : null;
                        if (defaultPoint == null && !price.isBaseUnit()
                                && !hasAnyPrice(connection, null, drugId, price.getUnitId())) {
                            BigDecimal legacyPrice = rows.getBigDecimal("LegacySalePrice");
                            if (legacyPrice != null) {
                                defaultPrice = new PricePoint(legacyPrice, null);
                            }
                        }
                        PricePoint branchPoint = branchId == null
                                ? null
                                : findPricePoint(connection, branchId, drugId, price.getUnitId(), effectiveOn);
                        // Bản ghi giá chi nhánh không có giá không làm mất hiệu lực giá toàn chuỗi.
                        PricePoint branchPrice = branchPoint != null && branchPoint.amount != null
                                ? branchPoint
                                : null;
                        if (branchPoint == null && branchId != null && price.isBaseUnit()
                                && !hasAnyPrice(connection, branchId, drugId, price.getUnitId())) {
                            branchPrice = findLegacyBranchPrice(connection, branchId, drugId);
                        }

                        if (defaultPrice != null) {
                            price.setDefaultPrice(defaultPrice.amount);
                            price.setDefaultEffectiveFrom(defaultPrice.effectiveFrom);
                        }
                        if (branchPrice != null) {
                            price.setBranchPrice(branchPrice.amount);
                            price.setBranchEffectiveFrom(branchPrice.effectiveFrom);
                        }
                        PricePoint effective = branchPrice != null ? branchPrice : defaultPrice;
                        if (effective != null) {
                            price.setEffectivePrice(effective.amount);
                            price.setPriceSource(branchPrice != null ? "BRANCH" : "CHAIN");
                        }
                        prices.add(price);
                    }
                }
            }
            return prices;
        });
    }

    public boolean hasSaleUnit(long drugId, long unitId) {
        return db.withConnection(connection -> {
            String sql = "SELECT COUNT(*) FROM catalog.Drugs d " +
                    "LEFT JOIN catalog.DrugUnitConversions c ON c.DrugId=d.DrugId AND c.UnitId=? " +
                    "WHERE d.DrugId=? AND (d.BaseUnitId=? OR (c.UnitId IS NOT NULL AND c.IsSaleUnit=1))";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, unitId);
                statement.setLong(2, drugId);
                statement.setLong(3, unitId);
                try (ResultSet rows = statement.executeQuery()) {
                    return rows.next() && rows.getLong(1) > 0;
                }
            }
        });
    }

    /** Lưu giá theo ngày và cập nhật các cột giá cũ trong cùng giao dịch. */
    public void savePrice(Long branchId, long drugId, long unitId, BigDecimal salePrice, LocalDate effectiveFrom) {
        db.withConnection(connection -> {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                int updated = updatePrice(connection, branchId, drugId, unitId, salePrice, effectiveFrom);
                if (updated == 0) {
                    insertPrice(connection, branchId, drugId, unitId, salePrice, effectiveFrom);
                }
                synchronizeLegacyPrice(connection, branchId, drugId, unitId);
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
            return null;
        });
    }

    /** Tìm giá hiện hành của đơn vị cơ sở, ưu tiên giá chi nhánh hơn giá toàn chuỗi. */
    public BigDecimal findCurrentBasePrice(long drugId, Long branchId, LocalDate effectiveOn) {
        return db.withConnection(connection -> {
            long unitId;
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT BaseUnitId FROM catalog.Drugs WHERE DrugId=?")) {
                statement.setLong(1, drugId);
                try (ResultSet rows = statement.executeQuery()) {
                    if (!rows.next()) {
                        return null;
                    }
                    unitId = rows.getLong(1);
                }
            }
            PricePoint branchPrice = branchId == null
                    ? null
                    : findPricePoint(connection, branchId, drugId, unitId, effectiveOn);
            PricePoint defaultPoint = findPricePoint(connection, null, drugId, unitId, effectiveOn);
            if (branchPrice != null && branchPrice.amount == null) branchPrice = null;
            PricePoint defaultPrice = defaultPoint != null && defaultPoint.amount != null
                    ? defaultPoint
                    : null;
            PricePoint effective = branchPrice != null ? branchPrice : defaultPrice;
            if (effective == null && branchId != null
                    && !hasAnyPrice(connection, branchId, drugId, unitId)) {
                effective = findLegacyBranchPrice(connection, branchId, drugId);
            }
            return effective == null ? null : effective.amount;
        });
    }

    private int updatePrice(
            Connection connection,
            Long branchId,
            long drugId,
            long unitId,
            BigDecimal salePrice,
            LocalDate effectiveFrom) throws SQLException {
        String scope = branchId == null ? "BranchId IS NULL" : "BranchId=?";
        String sql = "UPDATE catalog.DrugPrices SET SalePrice=? WHERE " + scope +
                " AND DrugId=? AND UnitId=? AND EffectiveFrom=?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            statement.setBigDecimal(index++, salePrice);
            if (branchId != null) statement.setLong(index++, branchId);
            statement.setLong(index++, drugId);
            statement.setLong(index++, unitId);
            statement.setDate(index, java.sql.Date.valueOf(effectiveFrom));
            return statement.executeUpdate();
        }
    }

    private void insertPrice(
            Connection connection,
            Long branchId,
            long drugId,
            long unitId,
            BigDecimal salePrice,
            LocalDate effectiveFrom) throws SQLException {
        String sql = "INSERT INTO catalog.DrugPrices " +
                "(BranchId,DrugId,UnitId,SalePrice,EffectiveFrom) VALUES (?,?,?,?,?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            if (branchId == null) {
                statement.setNull(1, java.sql.Types.INTEGER);
            } else {
                statement.setLong(1, branchId);
            }
            statement.setLong(2, drugId);
            statement.setLong(3, unitId);
            statement.setBigDecimal(4, salePrice);
            statement.setDate(5, java.sql.Date.valueOf(effectiveFrom));
            statement.executeUpdate();
        }
    }

    /** Duy trì tương thích với các luồng cũ trong khi DrugPrices là nguồn lịch sử giá chính. */
    private void synchronizeLegacyPrice(Connection connection, Long branchId, long drugId, long unitId)
            throws SQLException {
        PricePoint current = findPricePoint(connection, branchId, drugId, unitId, LocalDate.now());
        if (branchId == null) {
            if (current != null) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE catalog.DrugUnitConversions SET SalePrice=? WHERE DrugId=? AND UnitId=?")) {
                    statement.setBigDecimal(1, current.amount);
                    statement.setLong(2, drugId);
                    statement.setLong(3, unitId);
                    statement.executeUpdate();
                }
            }
            return;
        }

        Long baseUnitId = findBaseUnitId(connection, drugId);
        if (baseUnitId == null || baseUnitId != unitId) {
            return;
        }
        PricePoint effective = current != null && current.amount != null
                ? current
                : findPricePoint(connection, null, drugId, unitId, LocalDate.now());
        BigDecimal amount = effective == null ? BigDecimal.ZERO : effective.amount;
        int updated;
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE catalog.BranchDrugSettings SET SalePrice=? WHERE BranchId=? AND DrugId=?")) {
            statement.setBigDecimal(1, amount);
            statement.setLong(2, branchId);
            statement.setLong(3, drugId);
            updated = statement.executeUpdate();
        }
        if (updated == 0) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO catalog.BranchDrugSettings " +
                    "(BranchId,DrugId,MinimumStock,SalePrice,IsAvailable) VALUES (?, ?, 0, ?, 1)")) {
                statement.setLong(1, branchId);
                statement.setLong(2, drugId);
                statement.setBigDecimal(3, amount);
                statement.executeUpdate();
            }
        }
    }

    private Long findBaseUnitId(Connection connection, long drugId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT BaseUnitId FROM catalog.Drugs WHERE DrugId=?")) {
            statement.setLong(1, drugId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? rows.getLong(1) : null;
            }
        }
    }

    private PricePoint findLegacyBranchPrice(Connection connection, long branchId, long drugId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT SalePrice FROM catalog.BranchDrugSettings WHERE BranchId=? AND DrugId=?")) {
            statement.setLong(1, branchId);
            statement.setLong(2, drugId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? new PricePoint(rows.getBigDecimal(1), null) : null;
            }
        }
    }

    private boolean hasAnyPrice(Connection connection, Long branchId, long drugId, long unitId)
            throws SQLException {
        String scope = branchId == null ? "BranchId IS NULL" : "BranchId=?";
        String sql = "SELECT COUNT(*) FROM catalog.DrugPrices WHERE " + scope +
                " AND DrugId=? AND UnitId=?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            if (branchId != null) statement.setLong(index++, branchId);
            statement.setLong(index++, drugId);
            statement.setLong(index, unitId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() && rows.getLong(1) > 0;
            }
        }
    }

    private PricePoint findPricePoint(
            Connection connection, Long branchId, long drugId, long unitId, LocalDate effectiveOn)
            throws SQLException {
        String scope = branchId == null ? "BranchId IS NULL" : "BranchId=?";
        String sql = "SELECT SalePrice,EffectiveFrom FROM catalog.DrugPrices WHERE " + scope +
                " AND DrugId=? AND UnitId=? AND EffectiveFrom<=? " +
                "ORDER BY EffectiveFrom DESC,DrugPriceId DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            if (branchId != null) statement.setLong(index++, branchId);
            statement.setLong(index++, drugId);
            statement.setLong(index++, unitId);
            statement.setDate(index, java.sql.Date.valueOf(effectiveOn));
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next()
                        ? new PricePoint(rows.getBigDecimal("SalePrice"), rows.getDate("EffectiveFrom").toLocalDate())
                        : null;
            }
        }
    }

    private static final class PricePoint {
        private final BigDecimal amount;
        private final LocalDate effectiveFrom;

        private PricePoint(BigDecimal amount, LocalDate effectiveFrom) {
            this.amount = amount;
            this.effectiveFrom = effectiveFrom;
        }
    }
}
