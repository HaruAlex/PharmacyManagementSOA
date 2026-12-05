package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import play.Logger;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import repository.PurchaseRepository;
import security.AuthorizationException;
import security.RequestSecurity;
import services.PriceAnomalyEvaluator;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.MessageDigest;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Singleton
public class PurchaseController extends Controller {
    private final PurchaseRepository repository;
    private final Config config;
    private final PriceAnomalyEvaluator priceAnomalyEvaluator = new PriceAnomalyEvaluator();

    @Inject
    public PurchaseController(PurchaseRepository repository, Config config) {
        this.repository = repository;
        this.config = config;
    }

    public Result listDebts(Http.Request request) {
        try {
            RequestSecurity.Principal principal = authorize(request, "PURCHASE_MANAGE");
            Integer branchId = resolveBranch(request, principal, queryInt(request, "branchId", false), true);
            Integer supplierId = positiveOrNull(queryInt(request, "supplierId", false));
            DateRange range = dateRange(request);
            PurchaseRepository.Page<Map<String, Object>> page = repository.listDebts(
                    supplierId, branchId, range.from, range.to, debtStatus(request), page(request), size(request));
            return ok(success(pageData(page)));
        } catch (Exception e) {
            return failure(e);
        }
    }

    public Result getDebt(Http.Request request, int supplierId) {
        try {
            if (supplierId <= 0) throw new PurchaseRepository.ApiException(400, "INVALID_SUPPLIER", "supplierId must be positive");
            RequestSecurity.Principal principal = authorize(request, "PURCHASE_MANAGE");
            Integer requestedBranch = queryInt(request, "branchId", false);
            Integer branchId = resolveBranch(request, principal, requestedBranch, true);
            DateRange range = dateRange(request);
            List<Map<String, Object>> debts = repository.getDebt(supplierId, branchId, range.from, range.to, debtStatus(request));
            if (debts.isEmpty()) throw new PurchaseRepository.ApiException(404, "DEBT_NOT_FOUND", "No approved purchase activity found");
            ObjectNode data = Json.newObject();
            ArrayNode items = data.putArray("items");
            debts.forEach(item -> items.add(Json.toJson(item)));
            return ok(success(data));
        } catch (Exception e) {
            return failure(e);
        }
    }

    public Result debtTransactions(Http.Request request, int supplierId) {
        try {
            if (supplierId <= 0) throw new PurchaseRepository.ApiException(400, "INVALID_SUPPLIER", "supplierId must be positive");
            RequestSecurity.Principal principal = authorize(request, "PURCHASE_MANAGE");
            Integer branchId = resolveBranch(request, principal, queryInt(request, "branchId", false), true);
            DateRange range = dateRange(request);
            PurchaseRepository.Page<Map<String, Object>> transactions = repository.listDebtTransactions(
                    supplierId, branchId, range.from, range.to, page(request), size(request));
            return ok(success(pageData(transactions)));
        } catch (Exception e) {
            return failure(e);
        }
    }

    public Result createPayment(Http.Request request) {
        try {
            RequestSecurity.Principal principal = authorize(request, null);
            if (!principal.isAdmin()) {
                throw new AuthorizationException(403, "ADMIN_REQUIRED", "Only administrators can record supplier payments");
            }
            JsonNode body = request.body().asJson();
            if (body == null) throw new PurchaseRepository.ApiException(400, "VALIDATION_ERROR", "JSON body is required");
            int supplierId = positiveInt(body, "supplierId");
            Integer branchId = optionalPositiveInt(body, "branchId");
            if (branchId == null && request.header("X-Branch-Id").isPresent()) {
                branchId = RequestSecurity.requireBranch(request, principal, false);
            } else if (branchId != null && request.header("X-Branch-Id").isPresent()
                    && branchId != RequestSecurity.requireBranch(request, principal, false)) {
                throw new AuthorizationException(403, "BRANCH_MISMATCH", "branchId must match X-Branch-Id");
            }
            if (branchId != null && !principal.branchIds.contains(branchId)) {
                throw new AuthorizationException(403, "BRANCH_FORBIDDEN", "User is not assigned to this branch");
            }
            BigDecimal amount = decimal(body, "amount", 2);
            if (amount.signum() <= 0) throw new PurchaseRepository.ApiException(400, "INVALID_AMOUNT", "amount must be greater than zero");
            String method = text(body, "paymentMethod");
            if (!"CASH".equals(method) && !"BANK_TRANSFER".equals(method)) {
                throw new PurchaseRepository.ApiException(400, "INVALID_PAYMENT_METHOD", "paymentMethod must be CASH or BANK_TRANSFER");
            }
            String note = optionalText(body, "note");
            if (note != null && note.length() > 300) {
                throw new PurchaseRepository.ApiException(400, "INVALID_NOTE", "note cannot exceed 300 characters");
            }
            String idempotencyKey = request.header("Idempotency-Key").orElse("");
            if (idempotencyKey.trim().isEmpty() || idempotencyKey.length() > 100) {
                throw new PurchaseRepository.ApiException(400, "IDEMPOTENCY_KEY_REQUIRED",
                        "Idempotency-Key header must contain 1 to 100 characters");
            }
            String requestHash = hash(supplierId + "|" + branchId + "|" + amount.toPlainString() + "|" + method + "|" + note);
            Map<String, Object> payment = repository.createPayment(supplierId, branchId, principal.userId,
                    amount, method, note, idempotencyKey, requestHash);
            ObjectNode data = Json.newObject();
            data.set("payment", Json.toJson(payment));
            ObjectNode response = success(data);
            return status(Boolean.TRUE.equals(payment.get("replayed")) ? 200 : 201, response);
        } catch (Exception e) {
            return failure(e);
        }
    }

    public Result listPayments(Http.Request request) {
        try {
            RequestSecurity.Principal principal = authorize(request, null);
            if (!principal.isAdmin()) {
                throw new AuthorizationException(403, "ADMIN_REQUIRED", "Only administrators can view supplier payments");
            }
            Integer branchId = resolveBranch(request, principal, queryInt(request, "branchId", false), true);
            DateRange range = dateRange(request);
            PurchaseRepository.Page<Map<String, Object>> page = repository.listPayments(
                    positiveOrNull(queryInt(request, "supplierId", false)), branchId,
                    range.from, range.to, page(request), size(request));
            return ok(success(pageData(page)));
        } catch (Exception e) {
            return failure(e);
        }
    }

    public Result getPayment(Http.Request request, long paymentId) {
        try {
            RequestSecurity.Principal principal = authorize(request, null);
            if (!principal.isAdmin()) {
                throw new AuthorizationException(403, "ADMIN_REQUIRED", "Only administrators can view supplier payments");
            }
            Integer branchId = resolveBranch(request, principal, queryInt(request, "branchId", false), true);
            Map<String, Object> payment = repository.getPayment(paymentId, branchId);
            return ok(success(Json.toJson(payment)));
        } catch (Exception e) {
            return failure(e);
        }
    }

    public Result checkPrices(Http.Request request) {
        try {
            RequestSecurity.Principal principal = authorize(request, "PURCHASE_MANAGE");
            int branchId = RequestSecurity.requireBranch(request, principal, false);
            JsonNode body = request.body().asJson();
            if (body == null || !body.path("items").isArray() || body.path("items").isEmpty()) {
                throw new PurchaseRepository.ApiException(400, "VALIDATION_ERROR", "items must be a non-empty array");
            }
            Integer supplierId = optionalPositiveInt(body, "supplierId");
            Set<String> lots = new HashSet<>();
            ArrayNode warnings = Json.newArray();
            int threshold = config.hasPath("purchase.price-warning-threshold-percent")
                    ? config.getInt("purchase.price-warning-threshold-percent") : 30;
            if (threshold <= 0 || threshold > 1000) {
                throw new IllegalStateException("purchase.price-warning-threshold-percent must be between 1 and 1000");
            }
            for (JsonNode item : body.path("items")) {
                int drugId = positiveInt(item, "drugId");
                BigDecimal unitCost = decimal(item, "unitCostBase", 2);
                BigDecimal quantity = decimal(item, "quantityBase", 2);
                if (unitCost.signum() < 0 || quantity.signum() <= 0) {
                    throw new PurchaseRepository.ApiException(400, "INVALID_LINE",
                            "unitCostBase must be non-negative and quantityBase must be positive");
                }
                String lotNumber = text(item, "lotNumber").trim();
                if (lotNumber.isEmpty() || lotNumber.length() > 60) {
                    throw new PurchaseRepository.ApiException(400, "INVALID_LOT", "lotNumber must contain 1 to 60 characters");
                }
                String key = drugId + ":" + lotNumber.toUpperCase(java.util.Locale.ROOT);
                if (!lots.add(key)) {
                    throw new PurchaseRepository.ApiException(422, "DUPLICATE_LOT",
                            "A lot number cannot occur more than once for the same drug in one receipt");
                }
                LocalDate expiry = parseDate(item, "expiryDate", true);
                LocalDate manufacture = parseDate(item, "manufactureDate", false);
                if (expiry == null || !expiry.isAfter(LocalDate.now())
                            || (manufacture != null && (manufacture.isAfter(LocalDate.now()) || !expiry.isAfter(manufacture)))) {
                    throw new PurchaseRepository.ApiException(422, "INVALID_LOT_DATES",
                            "expiryDate must be in the future and after manufactureDate");
                }

                BigDecimal reference = repository.referenceUnitCost(drugId, supplierId);
                ObjectNode warning = Json.newObject();
                warning.put("drugId", drugId);
                warning.put("lotNumber", lotNumber);
                warning.put("currentUnitCost", unitCost);
                PriceAnomalyEvaluator.Result evaluation = priceAnomalyEvaluator.evaluate(unitCost, reference, threshold);
                if (reference != null) warning.put("referenceUnitCost", reference);
                if (evaluation.changePercent != null) warning.put("changePercent", evaluation.changePercent);
                warning.put("warning", evaluation.warning);
                warning.put("severity", evaluation.severity);
                warning.put("message", evaluation.message);
                warnings.add(warning);
            }
            ObjectNode data = Json.newObject();
            data.put("branchId", branchId);
            data.put("thresholdPercent", threshold);
            data.set("warnings", warnings);
            return ok(success(data));
        } catch (Exception e) {
            return failure(e);
        }
    }

    private RequestSecurity.Principal authorize(Http.Request request, String permission) {
        RequestSecurity.Principal principal = RequestSecurity.authenticate(request, jwtSecret());
        if (permission != null) RequestSecurity.requirePermission(principal, permission);
        return principal;
    }

    private Integer resolveBranch(Http.Request request, RequestSecurity.Principal principal,
                                  Integer requestedBranch, boolean allowAdminAll) {
        if (request.header("X-Branch-Id").isPresent()) {
            int headerBranch = RequestSecurity.requireBranch(request, principal, false);
            if (requestedBranch != null && requestedBranch != headerBranch) {
                throw new AuthorizationException(403, "BRANCH_MISMATCH", "branchId must match X-Branch-Id");
            }
            return headerBranch;
        }
        if (!principal.isAdmin()) return RequestSecurity.requireBranch(request, principal, false);
        if (requestedBranch != null) {
            if (!principal.branchIds.contains(requestedBranch)) {
                throw new AuthorizationException(403, "BRANCH_FORBIDDEN", "User is not assigned to this branch");
            }
            return requestedBranch;
        }
        RequestSecurity.requireBranch(request, principal, allowAdminAll);
        return null;
    }

    private String jwtSecret() {
        String secret = config.hasPath("auth.jwt.secret") ? config.getString("auth.jwt.secret") : null;
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("Set JWT_SECRET to a value of at least 32 characters");
        }
        return secret;
    }

    private int page(Http.Request request) {
        Integer value = queryInt(request, "page", false);
        if (value == null) return 1;
        if (value < 1 || value > 1000000) throw new PurchaseRepository.ApiException(400, "INVALID_PAGE", "page must be between 1 and 1000000");
        return value;
    }

    private int size(Http.Request request) {
        Integer value = queryInt(request, "size", false);
        if (value == null) return 20;
        if (value < 1 || value > 100) throw new PurchaseRepository.ApiException(400, "INVALID_SIZE", "size must be between 1 and 100");
        return value;
    }

    private Integer queryInt(Http.Request request, String name, boolean required) {
        String value = request.getQueryString(name);
        if (value == null || value.isBlank()) {
            if (required) throw new PurchaseRepository.ApiException(400, "VALIDATION_ERROR", name + " is required");
            return null;
        }
        try {
            int parsed = Integer.parseInt(value);
            if (parsed <= 0) throw new NumberFormatException();
            return parsed;
        } catch (NumberFormatException e) {
            throw new PurchaseRepository.ApiException(400, "INVALID_" + name.toUpperCase(), name + " must be a positive integer");
        }
    }

    private Integer positiveOrNull(Integer value) {
        if (value == null) return null;
        return value;
    }

    private int positiveInt(JsonNode body, String field) {
        if (!body.path(field).canConvertToInt() || body.path(field).asInt() <= 0) {
            throw new PurchaseRepository.ApiException(400, "VALIDATION_ERROR", field + " must be a positive integer");
        }
        return body.path(field).asInt();
    }

    private Integer optionalPositiveInt(JsonNode body, String field) {
        if (!body.has(field) || body.path(field).isNull()) return null;
        return positiveInt(body, field);
    }

    private BigDecimal decimal(JsonNode body, String field, int scale) {
        if (!body.has(field) || !body.path(field).isNumber()) {
            throw new PurchaseRepository.ApiException(400, "VALIDATION_ERROR", field + " must be a number");
        }
        try {
            BigDecimal value = body.path(field).decimalValue().setScale(scale, RoundingMode.UNNECESSARY);
            if (value.precision() > 18) {
                throw new PurchaseRepository.ApiException(400, "INVALID_AMOUNT", field + " exceeds the supported precision");
            }
            return value;
        } catch (ArithmeticException e) {
            throw new PurchaseRepository.ApiException(400, "INVALID_AMOUNT", field + " supports at most " + scale + " decimal places");
        }
    }

    private String text(JsonNode body, String field) {
        if (!body.path(field).isTextual()) {
            throw new PurchaseRepository.ApiException(400, "VALIDATION_ERROR", field + " must be a string");
        }
        return body.path(field).asText();
    }

    private String optionalText(JsonNode body, String field) {
        if (!body.has(field) || body.path(field).isNull()) return null;
        return text(body, field);
    }

    private LocalDate date(Http.Request request, String name) {
        String value = request.getQueryString(name);
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new PurchaseRepository.ApiException(400, "INVALID_DATE", name + " must use YYYY-MM-DD");
        }
    }

    private DateRange dateRange(Http.Request request) {
        LocalDate from = date(request, "fromDate");
        LocalDate to = date(request, "toDate");
        if (from != null && to != null && from.isAfter(to)) {
            throw new PurchaseRepository.ApiException(400, "INVALID_DATE_RANGE", "fromDate must not be after toDate");
        }
        return new DateRange(from, to);
    }

    private String debtStatus(Http.Request request) {
        String value = request.getQueryString("status");
        if (value == null || value.isBlank()) return null;
        String status = value.toUpperCase(java.util.Locale.ROOT);
        if (!status.equals("UNPAID") && !status.equals("PARTIALLY_PAID")
                && !status.equals("PAID") && !status.equals("CREDIT")) {
            throw new PurchaseRepository.ApiException(400, "INVALID_STATUS",
                    "status must be UNPAID, PARTIALLY_PAID, PAID, or CREDIT");
        }
        return status;
    }

    private LocalDate parseDate(JsonNode body, String field, boolean required) {
        if (!body.hasNonNull(field)) {
            if (required) throw new PurchaseRepository.ApiException(400, "VALIDATION_ERROR", field + " is required");
            return null;
        }
        if (!body.path(field).isTextual()) {
            throw new PurchaseRepository.ApiException(400, "INVALID_DATE", field + " must use YYYY-MM-DD");
        }
        try {
            return LocalDate.parse(body.path(field).asText());
        } catch (DateTimeParseException e) {
            throw new PurchaseRepository.ApiException(400, "INVALID_DATE", field + " must use YYYY-MM-DD");
        }
    }

    private String hash(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder encoded = new StringBuilder();
        for (byte item : digest) encoded.append(String.format("%02x", item));
        return encoded.toString();
    }

    private ObjectNode pageData(PurchaseRepository.Page<Map<String, Object>> page) {
        ObjectNode data = Json.newObject();
        data.set("items", Json.toJson(page.items));
        ObjectNode pagination = data.putObject("pagination");
        pagination.put("page", page.page);
        pagination.put("size", page.size);
        pagination.put("totalItems", page.total);
        pagination.put("totalPages", page.total == 0 ? 0 : (page.total + page.size - 1) / page.size);
        return data;
    }

    private ObjectNode success(JsonNode data) {
        ObjectNode response = Json.newObject();
        response.put("success", true);
        response.set("data", data);
        return response;
    }

    private Result failure(Exception exception) {
        if (exception instanceof AuthorizationException) {
            AuthorizationException e = (AuthorizationException) exception;
            return error(e.getStatus(), e.getCode(), e.getMessage());
        }
        if (exception instanceof PurchaseRepository.ApiException) {
            PurchaseRepository.ApiException e = (PurchaseRepository.ApiException) exception;
            return error(e.status, e.code, e.getMessage());
        }
        if (exception instanceof IllegalStateException) {
            Logger.error("Purchase API configuration error", exception);
            return error(503, "PURCHASE_NOT_CONFIGURED", exception.getMessage());
        }
        Logger.error("Purchase API request failed", exception);
        return error(503, "PURCHASE_SERVICE_UNAVAILABLE", "Purchase service is unavailable");
    }

    private Result error(int status, String code, String message) {
        ObjectNode response = Json.newObject();
        response.put("success", false);
        ObjectNode error = response.putObject("error");
        error.put("code", code);
        error.put("message", message);
        return status(status, response);
    }

    private static final class DateRange {
        private final LocalDate from;
        private final LocalDate to;

        private DateRange(LocalDate from, LocalDate to) {
            this.from = from;
            this.to = to;
        }
    }
}
