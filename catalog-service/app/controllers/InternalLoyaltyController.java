package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import repositories.ConflictException;
import repositories.LoyaltyPointsRepository;

import javax.inject.Inject;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class InternalLoyaltyController extends Controller {
	private final LoyaltyPointsRepository repository;
	private final String serviceToken;

	@Inject
	public InternalLoyaltyController(LoyaltyPointsRepository repository, Config config) {
		this.repository = repository;
		this.serviceToken = config.hasPath("loyalty.sales-service-token")
				? config.getString("loyalty.sales-service-token") : "";
	}

	// BE-82: This internal endpoint applies a per-invoice ledger entry, never a caller-supplied balance.
	public Result earn(Http.Request request) {
		if (serviceToken.isBlank()) {
			return status(Http.Status.SERVICE_UNAVAILABLE, ApiSupport.error(
					"LOYALTY_INTEGRATION_UNCONFIGURED", "Sales-to-Catalog loyalty authentication is not configured"));
		}
		if (!authorized(request)) {
			return unauthorized(ApiSupport.error("UNAUTHORIZED", "Valid Sales service credentials are required"));
		}
		try {
			JsonNode body = ApiSupport.jsonBody(request.body().asJson());
			long customerId = ApiSupport.requiredPositiveLong(body, "customerId");
			long invoiceId = ApiSupport.requiredPositiveLong(body, "invoiceId");
			if (!"VND".equals(ApiSupport.requiredText(body, "currency"))) {
				throw new IllegalArgumentException("currency must be VND");
			}
			JsonNode amountNode = body.get("amountPaid");
			if (amountNode == null || !amountNode.isNumber() || amountNode.decimalValue().signum() < 0) {
				throw new IllegalArgumentException("amountPaid must be a non-negative number");
			}
			BigDecimal amountPaid = amountNode.decimalValue().setScale(2, java.math.RoundingMode.UNNECESSARY);
			LoyaltyPointsRepository.AwardResult award = repository.earn(customerId, invoiceId, amountPaid);
			ObjectNode response = Json.newObject();
			response.put("customerId", award.customerId);
			response.put("invoiceId", award.invoiceId);
			response.put("amountPaid", award.amountPaid);
			response.put("pointsEarned", award.pointsEarned);
			response.put("balance", award.balance);
			response.put("replayed", award.replayed);
			return ok(response).as("application/json");
		} catch (IllegalArgumentException e) {
			return badRequest(ApiSupport.error("INVALID_REQUEST", e.getMessage()));
		} catch (ConflictException e) {
			return status(Http.Status.CONFLICT, ApiSupport.error("CONFLICT", e.getMessage()));
		} catch (ArithmeticException e) {
			return badRequest(ApiSupport.error("INVALID_AMOUNT", "amountPaid must have at most two decimal places"));
		} catch (Exception e) {
			play.Logger.error("Catalog request failed: earn loyalty points", e);
			return internalServerError(ApiSupport.error(
					"INTERNAL_ERROR", "Catalog request could not be completed"));
		}
	}

	public Result reverse(Http.Request request) {
		if (serviceToken.isBlank()) {
			return status(Http.Status.SERVICE_UNAVAILABLE, ApiSupport.error(
					"LOYALTY_INTEGRATION_UNCONFIGURED", "Sales-to-Catalog loyalty authentication is not configured"));
		}
		if (!authorized(request)) {
			return unauthorized(ApiSupport.error("UNAUTHORIZED", "Valid Sales service credentials are required"));
		}
		try {
			JsonNode body = ApiSupport.jsonBody(request.body().asJson());
			long customerId = ApiSupport.requiredPositiveLong(body, "customerId");
			long invoiceId = ApiSupport.requiredPositiveLong(body, "invoiceId");
			String eventId = ApiSupport.requiredText(body, "eventId");
			if (eventId.length() > 128) throw new IllegalArgumentException("eventId must not exceed 128 characters");
			LoyaltyPointsRepository.TransactionType type;
			try {
				type = LoyaltyPointsRepository.TransactionType.valueOf(
						ApiSupport.requiredText(body, "eventType").toUpperCase(java.util.Locale.ROOT));
			} catch (IllegalArgumentException e) {
				throw new IllegalArgumentException("eventType must be RETURN or CANCEL");
			}
			if (type == LoyaltyPointsRepository.TransactionType.EARN) {
				throw new IllegalArgumentException("eventType must be RETURN or CANCEL");
			}
			if (!"VND".equals(ApiSupport.requiredText(body, "currency"))) {
				throw new IllegalArgumentException("currency must be VND");
			}
			JsonNode amountNode = body.get("refundAmount");
			if (amountNode == null || !amountNode.isNumber() || amountNode.decimalValue().signum() < 0) {
				throw new IllegalArgumentException("refundAmount must be a non-negative number");
			}
			BigDecimal refundAmount = amountNode.decimalValue()
					.setScale(2, java.math.RoundingMode.UNNECESSARY);
			LoyaltyPointsRepository.AwardResult adjustment =
					repository.reverse(customerId, invoiceId, eventId, type, refundAmount);
			ObjectNode response = Json.newObject();
			response.put("customerId", adjustment.customerId);
			response.put("invoiceId", adjustment.invoiceId);
			response.put("eventId", eventId);
			response.put("eventType", adjustment.transactionType.name());
			response.put("refundAmount", adjustment.amountPaid);
			response.put("pointsDelta", adjustment.pointsEarned);
			response.put("balance", adjustment.balance);
			response.put("replayed", adjustment.replayed);
			return ok(response).as("application/json");
		} catch (IllegalArgumentException e) {
			return badRequest(ApiSupport.error("INVALID_REQUEST", e.getMessage()));
		} catch (ConflictException e) {
			return status(Http.Status.CONFLICT, ApiSupport.error("CONFLICT", e.getMessage()));
		} catch (ArithmeticException e) {
			return badRequest(ApiSupport.error("INVALID_AMOUNT", "refundAmount must have at most two decimal places"));
		} catch (Exception e) {
			play.Logger.error("Catalog request failed: reverse loyalty points", e);
			return internalServerError(ApiSupport.error(
					"INTERNAL_ERROR", "Catalog request could not be completed"));
		}
	}

	private boolean authorized(Http.Request request) {
		String authorization = request.header("Authorization").orElse("");
		byte[] expected = ("Bearer " + serviceToken).getBytes(StandardCharsets.UTF_8);
		byte[] actual = authorization.getBytes(StandardCharsets.UTF_8);
		return MessageDigest.isEqual(expected, actual);
	}
}
