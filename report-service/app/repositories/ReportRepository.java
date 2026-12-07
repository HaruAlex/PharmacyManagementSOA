package repositories;

import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.math.RoundingMode;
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

    // BE-98: tong hop so luong va doanh thu tu hoa don COMPLETED theo tung thuoc.
    public List<DrugSalesRow> drugSales(String from, String to, Long branchId, int limit, String sort) {
        String sql = "SELECT d.DrugId, d.DrugCode, d.DrugName, "
                + "COALESCE(SUM(CASE WHEN i.Status = 'COMPLETED' THEN id.QuantityBase ELSE 0 END), 0) AS QuantitySold, "
                + "COALESCE(SUM(CASE WHEN i.Status = 'COMPLETED' THEN id.LineTotal ELSE 0 END), 0) AS Revenue "
                + "FROM catalog.Drugs d "
                + "LEFT JOIN sales.InvoiceDetails id ON id.DrugId = d.DrugId "
                + "LEFT JOIN sales.Invoices i ON i.InvoiceId = id.InvoiceId "
                + "AND i.InvoiceDate >= CAST(? AS DATETIME2) "
                + "AND i.InvoiceDate < DATEADD(DAY, 1, CAST(? AS DATETIME2)) "
                + (branchId == null ? "" : "AND i.BranchId = ? ")
                + "WHERE d.IsActive = 1 "
                + "GROUP BY d.DrugId, d.DrugCode, d.DrugName "
                + ("slow".equalsIgnoreCase(sort)
                        ? "ORDER BY QuantitySold ASC, d.DrugName ASC "
                        : "ORDER BY QuantitySold DESC, d.DrugName ASC ")
                + "OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY";

        return database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, from);
                statement.setString(2, to);
                int parameter = 3;
                if (branchId != null) {
                    statement.setLong(parameter++, branchId);
                }
                statement.setInt(parameter, limit);

                List<DrugSalesRow> rows = new ArrayList<>();
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        rows.add(new DrugSalesRow(
                                result.getLong("DrugId"),
                                result.getString("DrugCode"),
                                result.getString("DrugName"),
                                result.getBigDecimal("QuantitySold"),
                                result.getBigDecimal("Revenue")));
                    }
                }
                return rows;
            }
        });
    }

    // BE-105: tong hop don thuoc, hoa don lien quan va thuoc ke don/kiem soat da ban.
    public List<PrescriptionJournalRow> prescriptionJournal(String from, String to, Long branchId, int limit) {
        String sql = "SELECT TOP (?) p.PrescriptionId, p.PrescriptionCode, p.CustomerId, "
                + "p.PrescriberName, p.FacilityName, p.PrescriptionDate, p.CreatedBy, p.CreatedAt, "
                + "COUNT(DISTINCT i.InvoiceId) AS InvoiceCount, "
                + "COALESCE((SELECT SUM(x.TotalAmount) FROM sales.Invoices x "
                + "WHERE x.PrescriptionId = p.PrescriptionId AND x.Status = 'COMPLETED' "
                + "AND x.InvoiceDate >= CAST(? AS DATETIME2) "
                + "AND x.InvoiceDate < DATEADD(DAY, 1, CAST(? AS DATETIME2)) "
                + (branchId == null ? "" : "AND x.BranchId = ? ")
                + "), 0) AS TotalAmount, "
                + "COALESCE(SUM(CASE WHEN d.ControlledDrug = 1 THEN id.QuantityBase ELSE 0 END), 0) AS ControlledQuantity, "
                + "COALESCE(SUM(CASE WHEN d.PrescriptionRequired = 1 THEN id.QuantityBase ELSE 0 END), 0) AS PrescriptionQuantity "
                + "FROM sales.Prescriptions p "
                + "LEFT JOIN sales.Invoices i ON i.PrescriptionId = p.PrescriptionId "
                + "AND i.InvoiceDate >= CAST(? AS DATETIME2) "
                + "AND i.InvoiceDate < DATEADD(DAY, 1, CAST(? AS DATETIME2)) "
                + (branchId == null ? "" : "AND i.BranchId = ? ")
                + "LEFT JOIN sales.InvoiceDetails id ON id.InvoiceId = i.InvoiceId "
                + "LEFT JOIN catalog.Drugs d ON d.DrugId = id.DrugId "
                + "WHERE p.PrescriptionDate >= CAST(? AS DATE) "
                + "AND p.PrescriptionDate <= CAST(? AS DATE) "
                + (branchId == null ? "" : "AND EXISTS (SELECT 1 FROM sales.Invoices bi WHERE bi.PrescriptionId = p.PrescriptionId AND bi.BranchId = ?) ")
                + "GROUP BY p.PrescriptionId, p.PrescriptionCode, p.CustomerId, p.PrescriberName, "
                + "p.FacilityName, p.PrescriptionDate, p.CreatedBy, p.CreatedAt "
                + "ORDER BY p.PrescriptionDate DESC, p.PrescriptionId DESC";

        return database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, limit);
                statement.setString(2, from);
                statement.setString(3, to);
                int parameter = 4;
                if (branchId != null) {
                    statement.setLong(parameter++, branchId);
                }
                statement.setString(parameter++, from);
                statement.setString(parameter++, to);
                if (branchId != null) {
                    statement.setLong(parameter++, branchId);
                }
                statement.setString(parameter++, from);
                statement.setString(parameter++, to);
                if (branchId != null) {
                    statement.setLong(parameter, branchId);
                }

                List<PrescriptionJournalRow> rows = new ArrayList<>();
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        rows.add(new PrescriptionJournalRow(
                                result.getLong("PrescriptionId"),
                                result.getString("PrescriptionCode"),
                                result.getObject("CustomerId") == null ? null : result.getLong("CustomerId"),
                                result.getString("PrescriberName"),
                                result.getString("FacilityName"),
                                result.getDate("PrescriptionDate").toLocalDate().toString(),
                                result.getLong("CreatedBy"),
                                result.getTimestamp("CreatedAt").toLocalDateTime().toString(),
                                result.getInt("InvoiceCount"),
                                result.getBigDecimal("TotalAmount"),
                                result.getBigDecimal("ControlledQuantity"),
                                result.getBigDecimal("PrescriptionQuantity")));
                    }
                }
                return rows;
            }
        });
    }

    public List> revenue(LocalDate from, LocalDate to, Long branchId,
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

    public List> profit(LocalDate from, LocalDate to, Long branchId, String groupBy) {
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
                .append("SUM(