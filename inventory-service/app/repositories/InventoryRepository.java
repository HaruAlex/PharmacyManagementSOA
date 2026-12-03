package repositories;

import models.stockByLot.StockLot;
import models.stockByLot.BranchDrugStock;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Đọc tồn kho theo lô và số liệu tổng hợp theo chi nhánh. Đối tượng có Database
 * truy vấn các bảng tồn kho chính; constructor không tham số được giữ cho dữ liệu mẫu cũ.
 */
@Singleton
public class InventoryRepository {

    private final Database database;
    private final List<StockLot> sampleLots;

    @Inject
    public InventoryRepository(Database database) {
        this.database = database;
        this.sampleLots = List.of();
    }

    public InventoryRepository() {
        this.database = null;
        this.sampleLots = List.of(
                new StockLot(
                        "LOT-PARA-01",
                        "MED-01",
                        "Paracetamol 500mg",
                        "Hop",
                        15,
                        20,
                        LocalDate.parse("2027-06-30"),
                        Instant.parse("2026-11-20T08:00:00Z")
                ),
                new StockLot(
                        "LOT-PARA-02",
                        "MED-01",
                        "Paracetamol 500mg",
                        "Hop",
                        45,
                        20,
                        LocalDate.parse("2027-12-15"),
                        Instant.parse("2026-11-22T09:00:00Z")
                ),
                new StockLot(
                        "LOT-AMOX-01",
                        "MED-02",
                        "Amoxicillin 500mg",
                        "Vi",
                        120,
                        30,
                        LocalDate.parse("2027-09-01"),
                        Instant.parse("2026-11-21T09:30:00Z")
                ),
                new StockLot(
                        "LOT-VITC-01",
                        "MED-03",
                        "Vitamin C 1000mg",
                        "Chai",
                        8,
                        15,
                        LocalDate.parse("2026-10-01"),
                        Instant.parse("2026-11-22T14:15:00Z")
                ),
                new StockLot(
                        "LOT-OMEP-01",
                        "MED-04",
                        "Omeprazole 20mg",
                        "Hop",
                        65,
                        25,
                        LocalDate.parse("2028-03-20"),
                        Instant.parse("2026-11-23T10:00:00Z")
                )
        );
    }

    /**
     * Lấy danh sách tồn kho theo lô, hỗ trợ lọc theo keyword (mã lô, mã thuốc hoặc tên thuốc)
     * và sắp xếp ưu tiên hạn sử dụng gần nhất rồi tới tên thuốc.
     */
    public List<StockLot> findAllLots(String keyword) {
        return findAllLots(keyword, null);
    }

    public List<StockLot> findAllLots(String keyword, Long branchId) {
        if (database != null) {
            return queryLots(branchId, keyword, null);
        }
        String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);

        return sampleLots.stream()
                .filter(lot -> normalizedKeyword.isEmpty()
                        || (lot.getLotNumber() != null
                        && lot.getLotNumber().toLowerCase(Locale.ROOT).contains(normalizedKeyword))
                        || (lot.getMedicineId() != null
                        && lot.getMedicineId().toLowerCase(Locale.ROOT).contains(normalizedKeyword))
                        || (lot.getMedicineName() != null
                        && lot.getMedicineName().toLowerCase(Locale.ROOT).contains(normalizedKeyword)))
                .sorted(Comparator.comparing(
                        StockLot::getExpiryDate,
                        Comparator.nullsLast(Comparator.naturalOrder())
                ).thenComparing(
                        StockLot::getMedicineName,
                        Comparator.nullsLast(String::compareToIgnoreCase)
                ))
                .collect(Collectors.toList());
    }

    /**
     * Lấy toàn bộ các lô tồn kho thuộc một mã thuốc cụ thể (không phân biệt chữ hoa/thường).
     */
    public List<StockLot> findLotsByMedicineId(String medicineId) {
        return findLotsByMedicineId(medicineId, null);
    }

    public List<StockLot> findLotsByMedicineId(String medicineId, Long branchId) {
        if (medicineId == null || medicineId.trim().isEmpty()) {
            return List.of();
        }
        if (database != null) {
            return queryLots(branchId, null, medicineId.trim());
        }
        String targetMedicineId = medicineId.trim();

        return sampleLots.stream()
                .filter(lot -> lot.getMedicineId() != null
                        && targetMedicineId.equalsIgnoreCase(lot.getMedicineId()))
                .sorted(Comparator.comparing(
                        StockLot::getExpiryDate,
                        Comparator.nullsLast(Comparator.naturalOrder())
                ))
                .collect(Collectors.toList());
    }

    /**
     * Chỉ trả số lượng tồn tổng hợp, không trả mã lô, khi tra cứu giữa các chi nhánh.
     * Controller cho phép các vai trò nhà thuốc đã xác thực sử dụng API này.
     */
    public Optional<BranchDrugStock> findBranchDrugStock(long branchId, long drugId) {
        if (database == null) {
            throw new IllegalStateException("Database connection is required for cross-branch stock lookup");
        }
        // Cộng số lượng ở các lô không bị khóa và không để lộ mã lô cho bên gọi.
        String sql = "SELECT b.BranchId,b.BranchName,d.DrugId,d.DrugCode,d.DrugName," +
                "u.UnitCode AS BaseUnitCode,u.UnitName AS BaseUnitName," +
                "COALESCE(SUM(s.QuantityBase),0) AS OnHandQuantity," +
                "COALESCE(MAX(bs.MinimumStock),0) AS MinimumStock " +
                "FROM catalog.Branches b " +
                "JOIN catalog.Drugs d ON d.DrugId=? AND d.IsActive=1 " +
                "JOIN catalog.Units u ON u.UnitId=d.BaseUnitId " +
                "LEFT JOIN inventory.DrugLots l ON l.BranchId=b.BranchId AND l.DrugId=d.DrugId AND l.IsBlocked=0 " +
                "LEFT JOIN inventory.StockByLot s ON s.LotId=l.LotId " +
                "LEFT JOIN catalog.BranchDrugSettings bs ON bs.BranchId=b.BranchId AND bs.DrugId=d.DrugId " +
                "WHERE b.BranchId=? AND b.IsActive=1 " +
                "GROUP BY b.BranchId,b.BranchName,d.DrugId,d.DrugCode,d.DrugName,u.UnitCode,u.UnitName";
        return database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, drugId);
                statement.setLong(2, branchId);
                try (ResultSet rows = statement.executeQuery()) {
                    if (!rows.next()) return Optional.empty();
                    BranchDrugStock stock = new BranchDrugStock();
                    stock.setBranchId(rows.getLong("BranchId"));
                    stock.setBranchName(rows.getString("BranchName"));
                    stock.setDrugId(rows.getLong("DrugId"));
                    stock.setDrugCode(rows.getString("DrugCode"));
                    stock.setDrugName(rows.getString("DrugName"));
                    stock.setBaseUnitCode(rows.getString("BaseUnitCode"));
                    stock.setBaseUnitName(rows.getString("BaseUnitName"));
                    stock.setOnHandQuantity(rows.getBigDecimal("OnHandQuantity"));
                    stock.setMinimumStock(rows.getBigDecimal("MinimumStock"));
                    return Optional.of(stock);
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Could not read cross-branch stock", e);
            }
        });
    }

    private List<StockLot> queryLots(Long branchId, String keyword, String medicineId) {
        StringBuilder sql = new StringBuilder(
                "SELECT l.LotId,l.BranchId,l.LotNumber,d.DrugCode,d.DrugName,u.UnitName," +
                        "COALESCE(s.QuantityBase,0) AS QuantityBase,COALESCE(bs.MinimumStock,0) AS MinimumStock," +
                        "l.ExpiryDate,COALESCE(s.UpdatedAt,l.ReceivedAt) AS UpdatedAt,b.BranchName " +
                        "FROM inventory.DrugLots l " +
                        "JOIN catalog.Drugs d ON d.DrugId=l.DrugId " +
                        "JOIN catalog.Units u ON u.UnitId=d.BaseUnitId " +
                        "JOIN catalog.Branches b ON b.BranchId=l.BranchId " +
                        "LEFT JOIN inventory.StockByLot s ON s.LotId=l.LotId " +
                        "LEFT JOIN catalog.BranchDrugSettings bs ON bs.BranchId=l.BranchId AND bs.DrugId=l.DrugId " +
                        "WHERE l.IsBlocked=0");
        if (branchId != null) sql.append(" AND l.BranchId=?");
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (l.LotNumber LIKE ? OR d.DrugCode LIKE ? OR d.DrugName LIKE ?)");
        }
        if (medicineId != null) {
            sql.append(" AND (d.DrugCode=? OR CONVERT(varchar(20),d.DrugId)=?)");
        }
        sql.append(" ORDER BY l.ExpiryDate,l.LotId");

        return database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
                int index = 1;
                if (branchId != null) statement.setLong(index++, branchId);
                if (keyword != null && !keyword.isBlank()) {
                    String pattern = "%" + keyword.trim() + "%";
                    statement.setString(index++, pattern);
                    statement.setString(index++, pattern);
                    statement.setString(index++, pattern);
                }
                if (medicineId != null) {
                    statement.setString(index++, medicineId);
                    statement.setString(index, medicineId);
                }
                try (ResultSet rows = statement.executeQuery()) {
                    List<StockLot> lots = new ArrayList<>();
                    while (rows.next()) {
                        Timestamp updatedAt = rows.getTimestamp("UpdatedAt");
                        StockLot lot = new StockLot(
                                rows.getLong("LotId"),
                                rows.getLong("BranchId"),
                                rows.getString("LotNumber"),
                                rows.getString("DrugCode"),
                                rows.getString("DrugName"),
                                rows.getString("UnitName"),
                                rows.getBigDecimal("QuantityBase"),
                                rows.getBigDecimal("MinimumStock"),
                                rows.getDate("ExpiryDate").toLocalDate(),
                                updatedAt == null ? null : updatedAt.toInstant());
                        lot.setBranchName(rows.getString("BranchName"));
                        lots.add(lot);
                    }
                    return lots;
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Could not read branch inventory lots", e);
            }
        });
    }
}