package repositories;

import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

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

	// BE-105: tong hop don thuoc, hoa don lien quan va thuoc ke don/kiem soat.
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

	public static class DrugSalesRow {
		public final long drugId;
		public final String drugCode;
		public final String drugName;
		public final java.math.BigDecimal quantitySold;
		public final java.math.BigDecimal revenue;

		public DrugSalesRow(long drugId, String drugCode, String drugName,
							java.math.BigDecimal quantitySold, java.math.BigDecimal revenue) {
			this.drugId = drugId;
			this.drugCode = drugCode;
			this.drugName = drugName;
			this.quantitySold = quantitySold;
			this.revenue = revenue;
		}
	}

	public static class PrescriptionJournalRow {
		public final long prescriptionId;
		public final String prescriptionCode;
		public final Long customerId;
		public final String prescriberName;
		public final String facilityName;
		public final String prescriptionDate;
		public final long createdBy;
		public final String createdAt;
		public final int invoiceCount;
		public final java.math.BigDecimal totalAmount;
		public final java.math.BigDecimal controlledQuantity;
		public final java.math.BigDecimal prescriptionQuantity;

		public PrescriptionJournalRow(long prescriptionId, String prescriptionCode, Long customerId,
									  String prescriberName, String facilityName, String prescriptionDate,
									  long createdBy, String createdAt, int invoiceCount,
									  java.math.BigDecimal totalAmount,
									  java.math.BigDecimal controlledQuantity,
									  java.math.BigDecimal prescriptionQuantity) {
			this.prescriptionId = prescriptionId;
			this.prescriptionCode = prescriptionCode;
			this.customerId = customerId;
			this.prescriberName = prescriberName;
			this.facilityName = facilityName;
			this.prescriptionDate = prescriptionDate;
			this.createdBy = createdBy;
			this.createdAt = createdAt;
			this.invoiceCount = invoiceCount;
			this.totalAmount = totalAmount;
			this.controlledQuantity = controlledQuantity;
			this.prescriptionQuantity = prescriptionQuantity;
		}
	}
}
