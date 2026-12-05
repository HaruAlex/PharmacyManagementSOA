package repository;

import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Singleton
public class ReportRepository {
    private final Database database;

    @Inject
    public ReportRepository(Database database) {
        this.database = database;
    }

    public List<Map<String, Object>> purchaseSummary(String groupBy, Integer supplierId, Integer branchId,
                                                     LocalDate from, LocalDate to) throws SQLException {
        String expression;
        switch (groupBy) {
            case "supplier":
                expression = "CONVERT(VARCHAR(30), r.SupplierId)";
                break;
            case "branch":
                expression = "CONVERT(VARCHAR(30), r.BranchId)";
                break;
            case "day":
                expression = "CONVERT(VARCHAR(10), r.ReceiptDate, 23)";
                break;
            case "month":
                expression = "CONVERT(VARCHAR(7), r.ReceiptDate, 120)";
                break;
            default:
                throw new IllegalArgumentException("Unsupported groupBy value");
        }
        QueryFilter filter = new QueryFilter(supplierId, branchId, from, to);
        String sql = "WITH ReceiptRows AS (" +
                " SELECT r.PurchaseReceiptId, r.SupplierId, r.BranchId, r.ReceiptDate, r.TotalAmount, " +
                " COALESCE(SUM(d.QuantityBase), 0) AS QuantityBase " +
                " FROM purchase.PurchaseReceipts r LEFT JOIN purchase.PurchaseReceiptDetails d " +
                " ON d.PurchaseReceiptId = r.PurchaseReceiptId " +
                " WHERE r.Status = 'APPROVED'" + filter.where +
                " GROUP BY r.PurchaseReceiptId, r.SupplierId, r.BranchId, r.ReceiptDate, r.TotalAmount" +
                ") SELECT " + expression + " AS GroupKey, COUNT(*) AS ReceiptCount, " +
                "SUM(TotalAmount) AS TotalAmount, SUM(QuantityBase) AS TotalQuantityBase " +
                "FROM ReceiptRows r GROUP BY " + expression + " ORDER BY GroupKey";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            filter.bind(statement, 1);
            List<Map<String, Object>> rows = new ArrayList<>();
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("groupBy", groupBy);
                    row.put("key", result.getString("GroupKey"));
                    row.put("receiptCount", result.getInt("ReceiptCount"));
                    row.put("totalAmount", result.getBigDecimal("TotalAmount"));
                    row.put("totalQuantityBase", result.getBigDecimal("TotalQuantityBase"));
                    rows.add(row);
                }
            }
            return rows;
        }
    }

    public Page<Map<String, Object>> purchaseDetails(Integer supplierId, Integer branchId,
                                                    LocalDate from, LocalDate to,
                                                    int page, int size) throws SQLException {
        QueryFilter filter = new QueryFilter(supplierId, branchId, from, to);
        String source = " FROM purchase.PurchaseReceipts r JOIN purchase.PurchaseReceiptDetails d " +
                "ON d.PurchaseReceiptId = r.PurchaseReceiptId WHERE r.Status = 'APPROVED'" + filter.where;
        int total;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*)" + source)) {
            filter.bind(statement, 1);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                total = result.getInt(1);
            }
        }
        String sql = "SELECT r.PurchaseReceiptId, r.ReceiptCode, r.SupplierId, r.BranchId, r.ReceiptDate, r.TotalAmount, " +
                "d.PurchaseReceiptDetailId, d.DrugId, d.LotNumber, d.ExpiryDate, d.ManufactureDate, " +
                "d.QuantityBase, d.UnitCostBase, d.QuantityBase * d.UnitCostBase AS LineAmount" +
                source + " ORDER BY r.ReceiptDate DESC, r.PurchaseReceiptId DESC, d.PurchaseReceiptDetailId " +
                "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        List<Map<String, Object>> items = new ArrayList<>();
        try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            filter.bind(statement, 1);
            statement.setInt(filter.parameterCount() + 1, (page - 1) * size);
            statement.setInt(filter.parameterCount() + 2, size);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("purchaseReceiptId", result.getLong("PurchaseReceiptId"));
                    item.put("receiptCode", result.getString("ReceiptCode"));
                    item.put("supplierId", result.getInt("SupplierId"));
                    item.put("branchId", result.getInt("BranchId"));
                    item.put("receiptDate", result.getTimestamp("ReceiptDate").toInstant().toString());
                    item.put("receiptTotalAmount", result.getBigDecimal("TotalAmount"));
                    item.put("purchaseReceiptDetailId", result.getLong("PurchaseReceiptDetailId"));
                    item.put("drugId", result.getInt("DrugId"));
                    item.put("lotNumber", result.getString("LotNumber"));
                    item.put("expiryDate", result.getDate("ExpiryDate").toLocalDate().toString());
                    item.put("manufactureDate", result.getDate("ManufactureDate") == null
                            ? null : result.getDate("ManufactureDate").toLocalDate().toString());
                    item.put("quantityBase", result.getBigDecimal("QuantityBase"));
                    item.put("unitCostBase", result.getBigDecimal("UnitCostBase"));
                    item.put("lineAmount", result.getBigDecimal("LineAmount"));
                    items.add(item);
                }
            }
        }
        return new Page<>(items, total, page, size);
    }

    private static final class QueryFilter {
        private final String where;
        private final List<Object> parameters = new ArrayList<>();

        private QueryFilter(Integer supplierId, Integer branchId, LocalDate from, LocalDate to) {
            StringBuilder clause = new StringBuilder();
            if (supplierId != null) {
                clause.append(" AND r.SupplierId = ?");
                parameters.add(supplierId);
            }
            if (branchId != null) {
                clause.append(" AND r.BranchId = ?");
                parameters.add(branchId);
            }
            if (from != null) {
                clause.append(" AND r.ReceiptDate >= ?");
                parameters.add(Timestamp.valueOf(from.atStartOfDay()));
            }
            if (to != null) {
                clause.append(" AND r.ReceiptDate < ?");
                parameters.add(Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
            }
            this.where = clause.toString();
        }

        private int parameterCount() {
            return parameters.size();
        }

        private void bind(PreparedStatement statement, int start) throws SQLException {
            for (int i = 0; i < parameters.size(); i++) {
                Object value = parameters.get(i);
                if (value instanceof Integer) statement.setInt(start + i, (Integer) value);
                else statement.setTimestamp(start + i, (Timestamp) value);
            }
        }
    }

    public static final class Page<T> {
        public final List<T> items;
        public final int total;
        public final int page;
        public final int size;

        public Page(List<T> items, int total, int page, int size) {
            this.items = items;
            this.total = total;
            this.page = page;
            this.size = size;
        }
    }
}
