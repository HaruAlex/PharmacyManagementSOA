package repositories;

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

    public List<Map<String, Object>> revenue(LocalDate from, LocalDate to, Long branchId,
                                             String groupBy, String paymentMethod) {
        String periodExpression;
        switch (groupBy) {
            case "month":
                periodExpression = "CONVERT(varchar(7), i.InvoiceDate, 23)";
                break;
            case "quarter":
                periodExpression = "CONCAT(YEAR(i.InvoiceDate), '-Q', DATEPART(QUARTER, i.InvoiceDate))";
                break;
            case "year":
                periodExpression = "CAST(YEAR(i.InvoiceDate) AS varchar(4))";
                break;
            default:
                periodExpression = "CONVERT(varchar(10), CAST(i.InvoiceDate AS date), 23)";
        }
        StringBuilder sql = new StringBuilder()
                .append("SELECT ").append(periodExpression).append(" AS period, i.BranchId, i.UserId, ")
                .append("u.FullName AS employeeName, i.PaymentMethod, COUNT_BIG(*) AS invoiceCount, ")
                .append("SUM(i.TotalAmount) AS revenue ")
                .append("FROM sales.Invoices i JOIN auth.Users u ON u.UserId = i.UserId ")
                .append("WHERE i.Status = 'COMPLETED' AND CAST(i.InvoiceDate AS date) BETWEEN ? AND ? ");
        List<Object> parameters = new ArrayList<>();
        parameters.add(from);
        parameters.add(to);
        if (branchId != null) {
            sql.append("AND i.BranchId = ? ");
            parameters.add(branchId.intValue());
        }
        if (paymentMethod != null) {
            sql.append("AND i.PaymentMethod = ? ");
            parameters.add(paymentMethod);
        }
        sql.append("GROUP BY ").append(periodExpression)
                .append(", i.BranchId, i.UserId, u.FullName, i.PaymentMethod ")
                .append("ORDER BY period DESC, i.BranchId, employeeName, i.PaymentMethod");
        return queryRows(sql.toString(), parameters);
    }

    public List<Map<String, Object>> profit(LocalDate from, LocalDate to, Long branchId, String groupBy) {
        boolean groupByDrugGroup = "group".equals(groupBy);
        List<Object> parameters = new ArrayList<>();
        parameters.add(from);
        parameters.add(to);
        if (branchId != null) {
            parameters.add(branchId.intValue());
        }
        parameters.add(from);
        parameters.add(to);
        if (branchId != null) {
            parameters.add(branchId.intValue());
        }
        return queryRows(buildProfitSql(groupByDrugGroup, branchId != null), parameters);
    }

    static String buildProfitSql(boolean groupByDrugGroup, boolean filterBranch) {
        String itemId = groupByDrugGroup ? "g.DrugGroupId" : "d.DrugId";
        String itemName = groupByDrugGroup ? "g.GroupName" : "d.DrugName";
        String branchFilter = filterBranch ? "AND i.BranchId = ? " : "";
        return new StringBuilder()
                .append("WITH detail_revenue AS (")
                .append("SELECT i.BranchId, ").append(itemId).append(" AS itemId, ")
                .append(itemName).append(" AS itemName, g.GroupName AS groupName, ")
                .append("SUM(CASE WHEN i.Subtotal > 0 THEN id.LineTotal * i.TotalAmount / NULLIF(i.Subtotal, 0) ")
                .append("ELSE id.LineTotal END) AS revenue, COUNT_BIG(DISTINCT id.InvoiceDetailId) AS lineCount ")
                .append("FROM sales.Invoices i JOIN sales.InvoiceDetails id ON id.InvoiceId = i.InvoiceId ")
                .append("JOIN catalog.Drugs d ON d.DrugId = id.DrugId ")
                .append("LEFT JOIN catalog.DrugGroups g ON g.DrugGroupId = d.DrugGroupId ")
                .append("WHERE i.Status = 'COMPLETED' AND CAST(i.InvoiceDate AS date) BETWEEN ? AND ? ")
                .append(branchFilter)
                .append("GROUP BY i.BranchId, ").append(itemId).append(", ").append(itemName)
                .append(", g.GroupName), ")
                .append("cost_by_line AS (")
                .append("SELECT i.BranchId, ").append(itemId).append(" AS itemId, id.InvoiceDetailId, ")
                .append("id.QuantityBase AS soldQuantity, COALESCE(SUM(idl.QuantityBase), 0) AS allocatedQuantity, ")
                .append("SUM(idl.CostBaseAtSale * idl.QuantityBase) AS lineCost ")
                .append("FROM sales.Invoices i JOIN sales.InvoiceDetails id ON id.InvoiceId = i.InvoiceId ")
                .append("JOIN catalog.Drugs d ON d.DrugId = id.DrugId ")
                .append("LEFT JOIN catalog.DrugGroups g ON g.DrugGroupId = d.DrugGroupId ")
                .append("LEFT JOIN sales.InvoiceDetailLots idl ON idl.InvoiceDetailId = id.InvoiceDetailId ")
                .append("WHERE i.Status = 'COMPLETED' AND CAST(i.InvoiceDate AS date) BETWEEN ? AND ? ")
                .append(branchFilter)
                .append("GROUP BY i.BranchId, ").append(itemId).append(", id.InvoiceDetailId, id.QuantityBase), ")
                .append("detail_cost AS (")
                .append("SELECT BranchId, itemId, SUM(lineCost) AS cost, ")
                .append("SUM(CASE WHEN allocatedQuantity = soldQuantity THEN 0 ELSE 1 END) AS incompleteLineCount, ")
                .append("COUNT_BIG(*) AS allocatedLineCount FROM cost_by_line GROUP BY BranchId, itemId) ")
                .append("SELECT r.BranchId, r.itemId, r.itemName, r.groupName, r.revenue, ")
                .append("CASE WHEN c.allocatedLineCount = r.lineCount AND c.incompleteLineCount = 0 THEN c.cost END AS cost, ")
                .append("CASE WHEN c.allocatedLineCount = r.lineCount AND c.incompleteLineCount = 0 THEN r.revenue - c.cost END AS profit, ")
                .append("CASE WHEN c.allocatedLineCount = r.lineCount AND c.incompleteLineCount = 0 THEN CAST(1 AS bit) ELSE CAST(0 AS bit) END AS costComplete ")
                .append("FROM detail_revenue r LEFT JOIN detail_cost c ")
                .append("ON c.BranchId = r.BranchId AND c.itemId = r.itemId ")
                .append("ORDER BY profit DESC, r.itemName")
                .toString();
    }

    private List<Map<String, Object>> queryRows(String sql, List<Object> parameters) {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.size(); i++) {
                Object parameter = parameters.get(i);
                if (parameter instanceof LocalDate) {
                    statement.setDate(i + 1, java.sql.Date.valueOf((LocalDate) parameter));
                } else {
                    statement.setObject(i + 1, parameter);
                }
            }
            try (ResultSet result = statement.executeQuery()) {
                int columnCount = result.getMetaData().getColumnCount();
                while (result.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= columnCount; i++) {
                        Object value = result.getObject(i);
                        if (value instanceof BigDecimal) {
                            value = ((BigDecimal) value).setScale(2, BigDecimal.ROUND_HALF_UP);
                        }
                        row.put(result.getMetaData().getColumnLabel(i), value);
                    }
                    rows.add(row);
                }
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Không thể truy vấn báo cáo", exception);
        }
        return rows;
    }
}