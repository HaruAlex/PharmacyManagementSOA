package controllers;

import clients.CatalogClient;
import clients.CatalogClient.CatalogClientException;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import security.BranchContext.BranchContextException;
import security.SalesBranchSupport;

import javax.inject.Inject;
import java.util.Locale;

public class SalesDrugController extends Controller {
	private final CatalogClient catalogClient;

	@Inject
	public SalesDrugController(CatalogClient catalogClient) {
		this.catalogClient = catalogClient;
	}

	// BE-84: Sales exposes Catalog drug lookup to the sales UI without owning a drug data copy.
	public Result search(Http.Request request) {
		try {
			Long branchId = authorizeLookup(request);
			String query = request.getQueryString("q");
			Long groupId = optionalPositiveLong(request.getQueryString("groupId"), "groupId");
			String type = normalizeType(request.getQueryString("type"));
			int page = positiveInt(request.getQueryString("page"), 1, "page");
			int size = positiveInt(request.getQueryString("size"), 20, "size");
			if (size > 100) {
				throw new IllegalArgumentException("size must not exceed 100");
			}
			String body = catalogClient.searchDrugs(query, groupId, type, page, size, branchId, request);
			return ok(body).as("application/json");
		} catch (BranchContextException e) {
			return SalesBranchSupport.error(request, e);
		} catch (IllegalArgumentException e) {
			return badRequest(errorBody(e.getMessage())).as("application/json");
		} catch (CatalogClientException e) {
			return status(e.getStatusCode(), e.getResponseBody()).as("application/json");
		} catch (Exception e) {
			play.Logger.error("Sales drug search failed", e);
			return internalServerError(errorBody("Unable to search Catalog drugs")).as("application/json");
		}
	}

	public Result getByBarcode(Http.Request request, String code) {
		try {
			Long branchId = authorizeLookup(request);
			if (code == null || code.isBlank()) {
				throw new IllegalArgumentException("barcode is required");
			}
			String body = catalogClient.getDrugByBarcode(code, branchId, request);
			return ok(body).as("application/json");
		} catch (BranchContextException e) {
			return SalesBranchSupport.error(request, e);
		} catch (IllegalArgumentException e) {
			return badRequest(errorBody(e.getMessage())).as("application/json");
		} catch (CatalogClientException e) {
			return status(e.getStatusCode(), e.getResponseBody()).as("application/json");
		} catch (Exception e) {
			play.Logger.error("Sales barcode lookup failed", e);
			return internalServerError(errorBody("Unable to look up Catalog barcode")).as("application/json");
		}
	}

	public Result getDetails(Http.Request request, Long drugId) {
		try {
			Long branchId = authorizeLookup(request);
			if (drugId == null || drugId <= 0) {
				throw new IllegalArgumentException("drugId must be a positive integer");
			}
			String body = catalogClient.getDrugDetails(drugId, branchId, request);
			return ok(body).as("application/json");
		} catch (BranchContextException e) {
			return SalesBranchSupport.error(request, e);
		} catch (IllegalArgumentException e) {
			return badRequest(errorBody(e.getMessage())).as("application/json");
		} catch (CatalogClientException e) {
			return status(e.getStatusCode(), e.getResponseBody()).as("application/json");
		} catch (Exception e) {
			play.Logger.error("Sales drug detail lookup failed for id " + drugId, e);
			return internalServerError(errorBody("Unable to load Catalog drug details")).as("application/json");
		}
	}

	private Long authorizeLookup(Http.Request request) {
		BranchContext context = SalesBranchSupport.context(request);
		context.requireRole("AD", "SP");
		Integer branchId = context.readScope();
		return branchId == null ? null : branchId.longValue();
	}

	private Long optionalPositiveLong(String value, String field) {
		if (value == null || value.isBlank()) return null;
		try {
			long parsed = Long.parseLong(value.trim());
			if (parsed < 1) throw new IllegalArgumentException(field + " must be a positive integer");
			return parsed;
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException(field + " must be a positive integer");
		}
	}

	private int positiveInt(String value, int defaultValue, String field) {
		if (value == null || value.isBlank()) return defaultValue;
		try {
			int parsed = Integer.parseInt(value.trim());
			if (parsed < 1) throw new IllegalArgumentException(field + " must be a positive integer");
			return parsed;
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException(field + " must be a positive integer");
		}
	}

	private String normalizeType(String value) {
		if (value == null || value.isBlank()) return null;
		String normalized = value.trim().toUpperCase(Locale.ROOT);
		if ("PRESCRIPTION".equals(normalized)) return "RX";
		if ("OTC".equals(normalized) || "RX".equals(normalized) || "CONTROLLED".equals(normalized)) {
			return normalized;
		}
		throw new IllegalArgumentException("type must be OTC, RX, or CONTROLLED");
	}

	private String errorBody(String message) {
		com.fasterxml.jackson.databind.node.ObjectNode body = Json.newObject();
		body.put("success", false);
		body.put("message", message);
		return Json.stringify(body);
	}
}
