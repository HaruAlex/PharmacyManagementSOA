package services;

import models.reports.*;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * SalesReportService - Provides aggregated sales data for reporting.
 * 
 * This service exposes internal APIs for Report Service to consume,
 * eliminating the need for Report Service to query sales schema directly.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class SalesReportService {
    
    private final Database database;
    
    @Inject
    public SalesReportService(Database database) {
        this.database = database;
    }
    
    /**
     * Get drug sales aggregation for a period.
     * 
     * @param fromDate Start date (inclusive)
     * @param toDate End date (inclusive)
     * @param branchId Optional branch filter
     * @return List of drug sales aggregations
     */
    public List<DrugSalesAggregation> getDrugSalesAggregation(
            LocalDate fromDate, 
            LocalDate toDate, 
            Long branchId) {
        
        StringBuilder sql = new StringBuilder()
            .append("SELECT id.DrugId, ")
            .append("SUM(id.QuantityBase) AS QuantitySold, ")
            .append("SUM(id.LineTotal) AS Revenue ")
            .append("FROM sales.InvoiceDetails id ")
            .append("JOIN sales.Invoices i ON i.InvoiceId = id.InvoiceId ")
            .append("WHERE i.Status = 'COMPLETED' ")
            .append("AND CAST(i.InvoiceDate AS date) BETWEEN ? AND ? ");
        
        if (branchId != null) {
            sql.append("AND i.BranchId = ? ");
        }
        
        sql.append("GROUP BY id.DrugId");
        
        return database.withConnection(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
                stmt.setDate(1, java.sql.Date.valueOf(fromDate));
                stmt.setDate(2, java.sql.Date.valueOf(toDate));
                
                if (branchId != null) {
                    stmt.setLong(3, branchId);
                }
                
                List<DrugSalesAggregation> results = new ArrayList<>();
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new DrugSalesAggregation(
                            rs.getLong("DrugId"),
                            rs.getBigDecimal("QuantitySold"),
                            rs.getBigDecimal("Revenue")
                        ));
                    }
                }
                return results;
            }
        });
    }
    
    /**
     * Get prescription journal aggregation for a period.
     * 
     * @param fromDate Start date (inclusive)
     * @param toDate End date (inclusive)
     * @param branchId Optional branch filter
     * @return List of prescription aggregations
     */
    public List<PrescriptionAggregation> getPrescriptionAggregation(
            LocalDate fromDate,
            LocalDate toDate,
            Long branchId) {
        
        StringBuilder sql = new StringBuilder()
            .append("SELECT p.PrescriptionId, p.PrescriptionCode, p.CustomerId, ")
            .append("p.PrescriberName, p.FacilityName, ")
            .append("CONVERT(varchar(10), p.PrescriptionDate, 23) AS PrescriptionDate, ")
            .append("p.CreatedBy, ")
            .append("CONVERT(varchar(23), p.CreatedAt, 126) AS CreatedAt, ")
            .append("COUNT(DISTINCT i.InvoiceId) AS InvoiceCount, ")
            .append("COALESCE(SUM(CASE WHEN i.Status = 'COMPLETED' THEN i.TotalAmount ELSE 0 END), 0) AS TotalAmount ")
            .append("FROM sales.Prescriptions p ")
            .append("LEFT JOIN sales.Invoices i ON i.PrescriptionId = p.PrescriptionId ")
            .append("AND CAST(i.InvoiceDate AS date) BETWEEN ? AND ? ");
        
        if (branchId != null) {
            sql.append("AND i.BranchId = ? ");
        }
        
        sql.append("WHERE p.PrescriptionDate >= ? AND p.PrescriptionDate <= ? ");
        
        if (branchId != null) {
            sql.append("AND EXISTS (SELECT 1 FROM sales.Invoices bi ")
                .append("WHERE bi.PrescriptionId = p.PrescriptionId AND bi.BranchId = ?) ");
        }
        
        sql.append("GROUP BY p.PrescriptionId, p.PrescriptionCode, p.CustomerId, ")
            .append("p.PrescriberName, p.FacilityName, p.PrescriptionDate, ")
            .append("p.CreatedBy, p.CreatedAt ")
            .append("ORDER BY p.PrescriptionDate DESC, p.PrescriptionId DESC");
        
        return database.withConnection(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
                int paramIdx = 1;
                stmt.setDate(paramIdx++, java.sql.Date.valueOf(fromDate));
                stmt.setDate(paramIdx++, java.sql.Date.valueOf(toDate));
                
                if (branchId != null) {
                    stmt.setLong(paramIdx++, branchId);
                }
                
                stmt.setDate(paramIdx++, java.sql.Date.valueOf(fromDate));
                stmt.setDate(paramIdx++, java.sql.Date.valueOf(toDate));
                
                if (branchId != null) {
                    stmt.setLong(paramIdx++, branchId);
                }
                
                List<PrescriptionAggregation> results = new ArrayList<>();
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        // Get drug IDs for this prescription
                        List<Long> drugIds;
                        try {
                            drugIds = getDrugIdsForPrescription(
                                connection, 
                                rs.getLong("PrescriptionId"),
                                fromDate,
                                toDate,
                                branchId
                            );
                        } catch (Exception e) {
                            // If can't get drug IDs, use empty list
                            drugIds = new ArrayList<>();
                        }
                        
                        results.add(new PrescriptionAggregation(
                            rs.getLong("PrescriptionId"),
                            rs.getString("PrescriptionCode"),
                            rs.getObject("CustomerId") != null ? rs.getLong("CustomerId") : null,
                            rs.getString("PrescriberName"),
                            rs.getString("FacilityName"),
                            rs.getString("PrescriptionDate"),
                            rs.getLong("CreatedBy"),
                            rs.getString("CreatedAt"),
                            rs.getInt("InvoiceCount"),
                            rs.getBigDecimal("TotalAmount"),
                            drugIds
                        ));
                    }
                }
                return results;
            }
        });
    }
    
    /**
     * Get drug IDs for a prescription's invoices.
     */
    private List<Long> getDrugIdsForPrescription(
            Connection connection,
            Long prescriptionId,
            LocalDate fromDate,
            LocalDate toDate,
            Long branchId) throws Exception {
        
        StringBuilder sql = new StringBuilder()
            .append("SELECT DISTINCT id.DrugId ")
            .append("FROM sales.InvoiceDetails id ")
            .append("JOIN sales.Invoices i ON i.InvoiceId = id.InvoiceId ")
            .append("WHERE i.PrescriptionId = ? ")
            .append("AND CAST(i.InvoiceDate AS date) BETWEEN ? AND ? ");
        
        if (branchId != null) {
            sql.append("AND i.BranchId = ? ");
        }
        
        try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
            int paramIdx = 1;
            stmt.setLong(paramIdx++, prescriptionId);
            stmt.setDate(paramIdx++, java.sql.Date.valueOf(fromDate));
            stmt.setDate(paramIdx++, java.sql.Date.valueOf(toDate));
            
            if (branchId != null) {
                stmt.setLong(paramIdx++, branchId);
            }
            
            List<Long> drugIds = new ArrayList<>();
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    drugIds.add(rs.getLong("DrugId"));
                }
            }
            return drugIds;
        }
    }
    
    /**
     * Get revenue aggregation by period, branch, employee, payment method.
     * 
     * @param fromDate Start date (inclusive)
     * @param toDate End date (inclusive)
     * @param branchId Optional branch filter
     * @param groupBy Grouping: "day", "month", "quarter", "year"
     * @param paymentMethod Optional payment method filter
     * @return List of revenue aggregations
     */
    public List<RevenueAggregation> getRevenueAggregation(
            LocalDate fromDate,
            LocalDate toDate,
            Long branchId,
            String groupBy,
            String paymentMethod) {
        
        String periodExpression;
        switch (groupBy != null ? groupBy : "day") {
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
            .append("SELECT ").append(periodExpression).append(" AS period, ")
            .append("i.BranchId, i.UserId, u.FullName AS employeeName, ")
            .append("i.PaymentMethod, COUNT_BIG(*) AS invoiceCount, ")
            .append("SUM(i.TotalAmount) AS revenue ")
            .append("FROM sales.Invoices i ")
            .append("JOIN auth.Users u ON u.UserId = i.UserId ")
            .append("WHERE i.Status = 'COMPLETED' ")
            .append("AND CAST(i.InvoiceDate AS date) BETWEEN ? AND ? ");
        
        if (branchId != null) {
            sql.append("AND i.BranchId = ? ");
        }
        
        if (paymentMethod != null) {
            sql.append("AND i.PaymentMethod = ? ");
        }
        
        sql.append("GROUP BY ").append(periodExpression)
            .append(", i.BranchId, i.UserId, u.FullName, i.PaymentMethod ")
            .append("ORDER BY period DESC, i.BranchId, employeeName, i.PaymentMethod");
        
        return database.withConnection(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
                int paramIdx = 1;
                stmt.setDate(paramIdx++, java.sql.Date.valueOf(fromDate));
                stmt.setDate(paramIdx++, java.sql.Date.valueOf(toDate));
                
                if (branchId != null) {
                    stmt.setLong(paramIdx++, branchId);
                }
                
                if (paymentMethod != null) {
                    stmt.setString(paramIdx++, paymentMethod);
                }
                
                List<RevenueAggregation> results = new ArrayList<>();
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new RevenueAggregation(
                            rs.getString("period"),
                            rs.getLong("BranchId"),
                            rs.getLong("UserId"),
                            rs.getString("employeeName"),
                            rs.getString("PaymentMethod"),
                            rs.getLong("invoiceCount"),
                            rs.getBigDecimal("revenue")
                        ));
                    }
                }
                return results;
            }
        });
    }
    
    /**
     * Get sales KPIs aggregation by branch.
     * 
     * @param fromDate Start date (inclusive)
     * @param toDate End date (inclusive)
     * @param branchId Optional branch filter
     * @return List of sales KPI aggregations
     */
    public List<SalesKpiAggregation> getSalesKpiAggregation(
            LocalDate fromDate,
            LocalDate toDate,
            Long branchId) {
        
        StringBuilder sql = new StringBuilder()
            .append("SELECT i.BranchId, ")
            .append("COUNT_BIG(*) AS completedInvoiceCount, ")
            .append("SUM(i.TotalAmount) AS revenue, ")
            .append("SUM(id.QuantityBase) AS quantitySold ")
            .append("FROM sales.Invoices i ")
            .append("JOIN sales.InvoiceDetails id ON id.InvoiceId = i.InvoiceId ")
            .append("WHERE i.Status = 'COMPLETED' ")
            .append("AND CAST(i.InvoiceDate AS date) BETWEEN ? AND ? ");
        
        if (branchId != null) {
            sql.append("AND i.BranchId = ? ");
        }
        
        sql.append("GROUP BY i.BranchId");
        
        return database.withConnection(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
                stmt.setDate(1, java.sql.Date.valueOf(fromDate));
                stmt.setDate(2, java.sql.Date.valueOf(toDate));
                
                if (branchId != null) {
                    stmt.setLong(3, branchId);
                }
                
                List<SalesKpiAggregation> results = new ArrayList<>();
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new SalesKpiAggregation(
                            rs.getLong("BranchId"),
                            rs.getLong("completedInvoiceCount"),
                            rs.getBigDecimal("revenue"),
                            rs.getBigDecimal("quantitySold")
                        ));
                    }
                }
                return results;
            }
        });
    }
    
    /**
     * Get profit aggregation by drug or drug group.
     * 
     * @param fromDate Start date (inclusive)
     * @param toDate End date (inclusive)
     * @param branchId Optional branch filter
     * @param groupByDrugGroup If true, group by drug group; else by drug
     * @return List of invoice detail aggregations (with profit data)
     */
    public List<InvoiceDetailAggregation> getProfitAggregation(
            LocalDate fromDate,
            LocalDate toDate,
            Long branchId,
            boolean groupByDrugGroup) {
        
        String itemId = groupByDrugGroup ? "g.DrugGroupId" : "d.DrugId";
        String itemName = groupByDrugGroup ? "g.GroupName" : "d.DrugName";
        String branchFilter = branchId != null ? "AND i.BranchId = ? " : "";
        
        String sql = new StringBuilder()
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
            .append("SUM(CASE WHEN allocatedQuantity = soldQuantity THEN 0 ELSE 1 END) AS incompleteLineCount ")
            .append("FROM cost_by_line GROUP BY BranchId, itemId) ")
            .append("SELECT r.BranchId AS branchId, r.itemId, r.itemName, r.groupName, ")
            .append("r.revenue, c.cost, r.revenue - c.cost AS profit, ")
            .append("CASE WHEN c.incompleteLineCount > 0 THEN 1 ELSE 0 END AS hasIncompleteLines ")
            .append("FROM detail_revenue r JOIN detail_cost c ")
            .append("ON c.BranchId = r.BranchId AND c.itemId = r.itemId ")
            .append("ORDER BY profit DESC, r.itemName")
            .toString();
        
        return database.withConnection(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(sql)) {
                int paramIdx = 1;
                stmt.setDate(paramIdx++, java.sql.Date.valueOf(fromDate));
                stmt.setDate(paramIdx++, java.sql.Date.valueOf(toDate));
                
                if (branchId != null) {
                    stmt.setLong(paramIdx++, branchId);
                }
                
                stmt.setDate(paramIdx++, java.sql.Date.valueOf(fromDate));
                stmt.setDate(paramIdx++, java.sql.Date.valueOf(toDate));
                
                if (branchId != null) {
                    stmt.setLong(paramIdx++, branchId);
                }
                
                List<InvoiceDetailAggregation> results = new ArrayList<>();
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new InvoiceDetailAggregation(
                            rs.getLong("branchId"),
                            rs.getLong("itemId"),
                            rs.getString("itemName"),
                            rs.getString("groupName"),
                            rs.getBigDecimal("revenue"),
                            rs.getBigDecimal("cost"),
                            rs.getBigDecimal("profit"),
                            rs.getInt("hasIncompleteLines") == 1
                        ));
                    }
                }
                return results;
            }
        });
    }
}
