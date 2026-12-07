package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import models.OutOfStockException;
import models.SalesStockAllocation;
import models.SalesStockLine;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.SalesStockService;

import javax.inject.Inject;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

public final class InternalSalesStockController extends Controller {
	private final SalesStockService service;
	private final String serviceToken;

	@Inject
	public InternalSalesStockController(SalesStockService service, Config config) {
		this.service = service;
		this.serviceToken = config.hasPath("sales.service-token")
				? config.getString("sales.service-token") : "";
	}

	public Result deduct(Http.Request request) {
		if (!authorized(request)) return unauthorized(error("UNAUTHORIZED", "Valid Sales service credentials are required"));
		JsonNode body = request.body().asJson();
		if (body == null || !body.isObject()) return badRequest(error("INVALID_REQUEST", "Request body must be a JSON object"));
		try {
			long branchId = positiveLong(body.get("branchId"), "branchId");
			long invoiceId = positiveLong(body.get("invoiceId"), "invoiceId");
			long userId = positiveLong(body.get("userId"), "userId");
			JsonNode items = body.get("items");
			if (items == null || !items.isArray()) return badRequest(error("INVALID_REQUEST", "items must be an array"));
			List<SalesStockLine> lines = parseLines(items);
			List<SalesStockAllocation> allocations = service.deductInvoice(branchId, invoiceId, userId, lines);
			ObjectNode response = Json.newObject();
			response.put("success", true);
			response.put("invoiceId", invoiceId);
			ArrayNode nodes = response.putArray("allocations");
			for (SalesStockAllocation allocation : allocations) {
				ObjectNode node = nodes.addObject();
				node.put("invoiceDetailId", allocation.getInvoiceDetailId());
				node.put("drugId", allocation.getDrugId());
				node.put("lotId", allocation.getLotId());
				node.put("quantityBase", allocation.getQuantityBase());
				node.put("costBaseAtSale", allocation.getCostBaseAtSale());
			}
			return ok(response);
		} catch (IllegalArgumentException e) {
			return badRequest(error("INVALID_REQUEST", e.getMessage()));
		} catch (OutOfStockException e) {
			ObjectNode response = error("OUT_OF_STOCK", e.getMessage());
			ObjectNode details = response.putObject("details");
			details.put("drugId", e.getDrugId());
			details.put("available", e.getAvailable());
			return status(409, response);
		} catch (IllegalStateException e) {
			return status(409, error("INVENTORY_CONFLICT", e.getMessage()));
		} catch (RuntimeException e) {
			play.Logger.error("Internal Sales stock deduction failed", e);
			return internalServerError(error("INVENTORY_ERROR", "Inventory transaction failed"));
		}
	}

	public Result restore(Http.Request request, Long invoiceId) {
		if (!authorized(request)) return unauthorized(error("UNAUTHORIZED", "Valid Sales service credentials are required"));
		JsonNode body = request.body().asJson();
		if (body == null || !body.isObject()) return badRequest(error("INVALID_REQUEST", "Request body must be a JSON object"));
		try {
			long branchId = positiveLong(body.get("branchId"), "branchId");
			long userId = positiveLong(body.get("userId"), "userId");
			service.restoreInvoice(branchId, invoiceId, userId);
			ObjectNode response = Json.newObject();
			response.put("success", true);
			response.put("invoiceId", invoiceId);
			response.put("restored", true);
			return ok(response);
		} catch (IllegalArgumentException e) {
			return badRequest(error("INVALID_REQUEST", e.getMessage()));
		} catch (IllegalStateException e) {
			return status(409, error("INVENTORY_CONFLICT", e.getMessage()));
		} catch (RuntimeException e) {
			play.Logger.error("Internal Sales stock restoration failed for invoice " + invoiceId, e);
			return internalServerError(error("INVENTORY_ERROR", "Inventory restore failed"));
		}
	}

	private List<SalesStockLine> parseLines(JsonNode items) {
		List<SalesStockLine> lines = new ArrayList<>();
		for (JsonNode item : items) {
			if (item == null || !item.isObject()) throw new IllegalArgumentException("Each item must be an object");
			SalesStockLine line = new SalesStockLine();
			line.setInvoiceDetailId(positiveLong(item.get("invoiceDetailId"), "invoiceDetailId"));
			line.setDrugId(positiveLong(item.get("drugId"), "drugId"));
			JsonNode quantity = item.get("quantityBase");
			if (quantity == null || !quantity.isNumber()) throw new IllegalArgumentException("quantityBase must be numeric");
			line.setQuantityBase(quantity.decimalValue());
			lines.add(line);
		}
		return lines;
	}

	private long positiveLong(JsonNode value, String field) {
		if (value == null || !value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() <= 0) {
			throw new IllegalArgumentException(field + " must be a positive integer");
		}
		return value.longValue();
	}

	private boolean authorized(Http.Request request) {
		if (serviceToken.isBlank()) return false;
		String authorization = request.header("Authorization").orElse("");
		byte[] expected = ("Bearer " + serviceToken).getBytes(StandardCharsets.UTF_8);
		return MessageDigest.isEqual(expected, authorization.getBytes(StandardCharsets.UTF_8));
	}

	private ObjectNode error(String code, String message) {
		ObjectNode response = Json.newObject();
		response.put("code", code);
		response.put("message", message == null ? "Inventory request failed" : message);
		return response;
	}
}
