package repositories;

import models.MinimumStockSetting;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/** Lưu ngưỡng tồn tối thiểu theo chi nhánh trong bảng cấu hình Catalog dùng chung. */
@Singleton
public class MinimumStockRepository extends CatalogRepositorySupport {
    @Inject
    public MinimumStockRepository(Database db) {
        super(db);
    }

    /** Liệt kê ngưỡng của thuốc và chi nhánh đang hoạt động, có thể giới hạn theo một chi nhánh. */
    public List<MinimumStockSetting> find(Long branchId) {
        return db.withConnection(connection -> {
            List<MinimumStockSetting> settings = new ArrayList<>();
            String sql = "SELECT s.BranchId,b.BranchName,d.DrugId,d.DrugCode,d.DrugName,s.MinimumStock " +
                    "FROM catalog.BranchDrugSettings s " +
                    "JOIN catalog.Branches b ON b.BranchId=s.BranchId " +
                    "JOIN catalog.Drugs d ON d.DrugId=s.DrugId " +
                    "WHERE b.IsActive=1 AND d.IsActive=1 " +
                    (branchId == null ? "" : "AND s.BranchId=? ") +
                    "ORDER BY b.BranchName,d.DrugName";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                if (branchId != null) statement.setLong(1, branchId);
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        MinimumStockSetting setting = new MinimumStockSetting();
                        setting.setBranchId(rows.getLong("BranchId"));
                        setting.setBranchName(rows.getString("BranchName"));
                        setting.setDrugId(rows.getLong("DrugId"));
                        setting.setDrugCode(rows.getString("DrugCode"));
                        setting.setDrugName(rows.getString("DrugName"));
                        setting.setMinimumStock(rows.getBigDecimal("MinimumStock"));
                        settings.add(setting);
                    }
                }
            }
            return settings;
        });
    }

    /**
     * Lưu ngưỡng tồn và tạo dòng cấu hình cũ nếu chưa có.
     * Giá mặc định chỉ được dùng để điền các cột bắt buộc của dòng cấu hình cũ đó.
     */
    public void save(long branchId, long drugId, BigDecimal minimumStock, BigDecimal defaultSalePrice) {
        db.withConnection(connection -> {
            String updateSql = "UPDATE catalog.BranchDrugSettings SET MinimumStock=? " +
                    "WHERE BranchId=? AND DrugId=?";
            try (PreparedStatement update = connection.prepareStatement(updateSql)) {
                update.setBigDecimal(1, minimumStock);
                update.setLong(2, branchId);
                update.setLong(3, drugId);
                if (update.executeUpdate() == 0) {
                    String insertSql = "INSERT INTO catalog.BranchDrugSettings " +
                            "(BranchId,DrugId,MinimumStock,SalePrice,IsAvailable) VALUES (?,?,?,?,1)";
                    try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
                        insert.setLong(1, branchId);
                        insert.setLong(2, drugId);
                        insert.setBigDecimal(3, minimumStock);
                        insert.setBigDecimal(4, defaultSalePrice == null ? BigDecimal.ZERO : defaultSalePrice);
                        insert.executeUpdate();
                    }
                }
            }
            return null;
        });
    }
}
