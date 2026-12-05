package repositories;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ReportRepositoryTest {
	@Test
	public void profitQueryChecksAllocatedQuantityForEveryInvoiceLine() {
		String sql = ReportRepository.buildProfitSql(false, false);

		assertTrue(sql.contains("LEFT JOIN sales.InvoiceDetailLots idl ON idl.InvoiceDetailId = id.InvoiceDetailId"));
		assertTrue(sql.contains("COALESCE(SUM(idl.QuantityBase), 0) AS allocatedQuantity"));
		assertTrue(sql.contains("SUM(CASE WHEN allocatedQuantity = soldQuantity THEN 0 ELSE 1 END) AS incompleteLineCount"));
		assertEquals(3, occurrences(sql, "c.incompleteLineCount = 0"));
	}

	@Test
	public void profitQueryUsesOnlyValidatedGroupingsAndAddsBranchFilterToBothSources() {
		String drugQuery = ReportRepository.buildProfitSql(false, true);
		String groupQuery = ReportRepository.buildProfitSql(true, true);

		assertTrue(drugQuery.contains("d.DrugId AS itemId"));
		assertTrue(groupQuery.contains("g.DrugGroupId AS itemId"));
		assertEquals(2, occurrences(drugQuery, "AND i.BranchId = ?"));
		assertEquals(2, occurrences(groupQuery, "AND i.BranchId = ?"));
	}

	private int occurrences(String text, String value) {
		int count = 0;
		int position = 0;
		while ((position = text.indexOf(value, position)) >= 0) {
			count++;
			position += value.length();
		}
		return count;
	}
}
