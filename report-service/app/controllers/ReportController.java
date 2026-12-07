package controllers;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Result;
import repositories.ReportRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

@Singleton
public class ReportController extends Controller {
	private final ReportRepository repository;

	@Inject
	public ReportController(ReportRepository repository) {
		this.repository = repository;
	}

	// BE-98: tra ve thuoc ban chay/bán chậm theo ngay va chi nhanh.
	public Result drugSales(String from, String to, Long branchId, String sort, Integer limit) {
		try {
			validateDateRange(from, to);
			int pageLimit = normalizeLimit(limit);
			if (!"fast".equalsIgnoreCase(sort) && !"slow".equalsIgnoreCase(sort)) {
				return badRequest(error("INVALID_SORT", "sort must be fast or slow"));
			}

			java.util.List<ReportRepository.DrugSalesRow> rows =
					repository.drugSales(from, to, branchId, pageLimit, sort);
			if ("slow".equalsIgnoreCase(sort)) {
				rows.sort((left, right) -> left.quantitySold.compareTo(right.quantitySold));
			}

			ArrayNode data = Json.newArray();
			for (ReportRepository.DrugSalesRow row : rows) {
				ObjectNode item = Json.newObject();
				item.put("drugId", row.drugId);
				item.put("drugCode", row.drugCode);
				item.put("drugName", row.drugName);
				item.put("quantitySold", row.quantitySold);
				item.put("revenue", row.revenue);
				data.add(item);
			}

			ObjectNode response = Json.newObject();
			response.put("from", from);
			response.put("to", to);
			if (branchId != null) {
				response.put("branchId", branchId);
			}
			response.put("sort", sort.toLowerCase(java.util.Locale.ROOT));
			response.set("items", data);
			return ok(response);
		} catch (DateTimeParseException | IllegalArgumentException e) {
			return badRequest(error("INVALID_REQUEST", e.getMessage()));
		} catch (Exception e) {
			play.Logger.error("Failed to load drug sales report", e);
			return internalServerError(error("REPORT_ERROR", "Không thể tải báo cáo thuốc bán chạy/bán chậm"));
		}
	}

	// BE-105: lap so theo doi don thuoc va so luong thuoc ke don/kiem soat da ban.
	public Result prescriptionJournal(String from, String to, Long branchId, Integer limit) {
		try {
			validateDateRange(from, to);
			int pageLimit = normalizeLimit(limit);
			java.util.List<ReportRepository.PrescriptionJournalRow> rows =
					repository.prescriptionJournal(from, to, branchId, pageLimit);

			ArrayNode data = Json.newArray();
			for (ReportRepository.PrescriptionJournalRow row : rows) {
				ObjectNode item = Json.newObject();
				item.put("prescriptionId", row.prescriptionId);
				item.put("prescriptionCode", row.prescriptionCode);
				if (row.customerId == null) {
					item.putNull("customerId");
				} else {
					item.put("customerId", row.customerId);
				}
				item.put("prescriberName", row.prescriberName);
				item.put("facilityName", row.facilityName);
				item.put("prescriptionDate", row.prescriptionDate);
				item.put("createdBy", row.createdBy);
				item.put("createdAt", row.createdAt);
				item.put("invoiceCount", row.invoiceCount);
				item.put("totalAmount", row.totalAmount);
				item.put("controlledQuantity", row.controlledQuantity);
				item.put("prescriptionQuantity", row.prescriptionQuantity);
				data.add(item);
			}

			ObjectNode response = Json.newObject();
			response.put("from", from);
			response.put("to", to);
			if (branchId != null) {
				response.put("branchId", branchId);
			}
			response.set("items", data);
			return ok(response);
		} catch (DateTimeParseException | IllegalArgumentException e) {
			return badRequest(error("INVALID_REQUEST", e.getMessage()));
		} catch (Exception e) {
			play.Logger.error("Failed to load prescription journal", e);
			return internalServerError(error("REPORT_ERROR", "Không thể tải sổ theo dõi đơn thuốc"));
		}
	}

	private void validateDateRange(String from, String to) {
		if (from == null || to == null) {
			throw new IllegalArgumentException("from and to are required in YYYY-MM-DD format");
		}
		LocalDate start = LocalDate.parse(from);
		LocalDate end = LocalDate.parse(to);
		if (end.isBefore(start)) {
			throw new IllegalArgumentException("to must not be before from");
		}
	}

	private int normalizeLimit(Integer limit) {
		if (limit == null) {
			return 20;
		}
		if (limit < 1 || limit > 200) {
			throw new IllegalArgumentException("limit must be from 1 to 200");
		}
		return limit;
	}

	private ObjectNode error(String code, String message) {
		ObjectNode result = Json.newObject();
		result.put("success", false);
		result.put("code", code);
		result.put("message", message);
		return result;
	}
}
