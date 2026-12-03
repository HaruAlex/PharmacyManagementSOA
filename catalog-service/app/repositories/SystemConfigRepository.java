package repositories;

import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.LinkedHashMap;
import java.util.Map;

/** Đọc và ghi cấu hình Catalog ở phạm vi toàn chuỗi hoặc từng chi nhánh. */
@Singleton
public class SystemConfigRepository extends CatalogRepositorySupport {
    @Inject
    public SystemConfigRepository(Database db) {
        super(db);
    }

    /** Đọc cấu hình của một phạm vi; branchId null biểu thị cấu hình toàn chuỗi. */
    public Map<String, String> find(Long branchId) {
        return db.withConnection(connection -> {
            Map<String, String> values = new LinkedHashMap<>();
            String scope = branchId == null ? "BranchId IS NULL" : "BranchId=?";
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT ConfigKey,ConfigValue FROM catalog.SystemConfigs WHERE " + scope +
                            " ORDER BY ConfigKey")) {
                if (branchId != null) statement.setLong(1, branchId);
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        values.put(rows.getString("ConfigKey"), rows.getString("ConfigValue"));
                    }
                }
            }
            return values;
        });
    }

    /** Ghi các khóa được cung cấp trong cùng transaction để tránh cập nhật dở dang. */
    public void save(Long branchId, Map<String, String> values) {
        db.withConnection(connection -> {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                for (Map.Entry<String, String> entry : values.entrySet()) {
                    String scope = branchId == null ? "BranchId IS NULL" : "BranchId=?";
                    String updateSql = "UPDATE catalog.SystemConfigs SET ConfigValue=?,UpdatedAt=GETDATE() " +
                            "WHERE " + scope + " AND ConfigKey=?";
                    int updated;
                    try (PreparedStatement update = connection.prepareStatement(updateSql)) {
                        int index = 1;
                        update.setString(index++, entry.getValue());
                        if (branchId != null) update.setLong(index++, branchId);
                        update.setString(index, entry.getKey());
                        updated = update.executeUpdate();
                    }
                    if (updated == 0) {
                        String insertSql = "INSERT INTO catalog.SystemConfigs (BranchId,ConfigKey,ConfigValue) " +
                                "VALUES (?,?,?)";
                        try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
                            if (branchId == null) {
                                insert.setNull(1, java.sql.Types.INTEGER);
                            } else {
                                insert.setLong(1, branchId);
                            }
                            insert.setString(2, entry.getKey());
                            insert.setString(3, entry.getValue());
                            insert.executeUpdate();
                        }
                    }
                }
                connection.commit();
            } catch (java.sql.SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
            return null;
        });
    }
}
