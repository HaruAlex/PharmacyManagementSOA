package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import play.Logger;
import play.libs.Json;
import play.libs.ws.WSResponse;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import repository.ReportRepository;
import security.AuthorizationException;
import security.RequestSecurity;
import services.PurchaseDebtClient;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.concurrent.CompletionStage;

@Singleton
public class ReportController extends Controller {
    private final ReportRepository repository;
    private final PurchaseDebtClient purchaseDebtClient;
    private final Config config;

    @Inject
    public ReportController(ReportRepository repository, PurchaseDebtClient purchaseDebtClient, Config config) {
        this.repository = repository;
        this.purchaseDebtClient = purchaseDebtClient;
        this.config = config;
    }

    public Result purchaseReport(Http.Request request) {
        try {
            RequestSecurity.Principal principal = authorize(request);
            Integer branchId = resolveBranch(request, principal, queryInt(request, "branchId"));
            Integer supplierId = positiveOrNull(queryInt(request, "supplierId"));
            LocalDate from = date(request, "fromDate");
            LocalDate to = date(request, "toDate");
            validateRange(from, to);
            String groupBy = request.getQueryString("groupBy");
            if (groupBy == null || groupBy.isBlank()) groupBy = "supplier";
            if (!groupBy.equals("supplier") && !groupBy.equals("branch")
                    && !groupBy.equals("day") && !groupBy.equals("month")) {
                throw new ReportException(400, "INVALID_GROUP_BY", "groupBy must be supplier, branch, day, or month");
            }

            ReportRepository.Page<Map<String, Object>> details = repository.purchaseDetails(
                    supplierId, branchId, from, to, page(request), size(request));
            ObjectNode data = Json.newObject();
            data.set("summary", Json.toJson(repository.purchaseSummary(groupBy, supplierId, branchId, from, to)));
            data.set("details", pageData(details));
            data.put("groupBy", groupBy);
            data.put("currency", "VND");
            return ok(success(data));
        } catch (Exception e) {
            return failure(e);
        }
    }

    public CompletionStage<Result> supplierDebtReport(Http.Request request) {
        try {
            RequestSecurity.Principal principal = authorize(request);
            resolveBranch(request, principal, queryInt(request, "branchId"));
            return purchaseDebtClient.getDebts(request).thenApply(this::debtResult)
                    .exceptionally(this::debtFailure);
        } catch (Exception e) {
            return java.util.concurrent.CompletableFuture.completedFuture(failure(e));
        }
    }

    private Result debtResult(WSResponse response) {
        ObjectNode result = Json.newObject();
        if (response.getStatus() >= 400) {
            try {
                JsonNode body = Json.parse(response.getBody());
                return status(response.getStatus(), body);
            } catch (Exception e) {
                Logger.error("Purchase debt service returned a non-JSON error", e);
                return error(502, "INVALID_PURCHASE_RESPONSE", "Purchase debt service returned an invalid response");
            }
        }
        try {
            JsonNode purchaseData = Json.parse(response.getBody());
            if (!purchaseData.path("success").asBoolean(false) || !purchaseData.hasNonNull("data")) {
                return error(502, "INVALID_PURCHASE_RESPONSE", "Purchase debt service returned an invalid response");
            }
            result.put("success", true);
            result.put("source", "purchase-service");
            result.set("data", purchaseData.path("data"));
            return ok(result);
        } catch (Exception e) {
            Logger.error("Purchase debt service returned an invalid payload", e);
            return error(502, "INVALID_PURCHASE_RESPONSE", "Purchase debt service returned an invalid response");
        }
    }

    private Result debtFailure(Throwable error) {
        Throwable cause = error.getCause() == null ? error : error.getCause();
        Logger.error("Unable to retrieve supplier debt report from purchase-service", cause);
        return error(503, "PURCHASE_REPORT_UNAVAILABLE", "Supplier debt report is temporarily unavailable");
    }

    private RequestSecurity.Principal authorize(Http.Request request) {
        RequestSecurity.Principal principal = RequestSecurity.authenticate(request, jwtSecret());
        RequestSecurity.requirePermission(principal, "REPORT_VIEW");
        return principal;
    }

    private Integer resolveBranch(Http.Request request, RequestSecurity.Principal principal, Integer requested) {
        if (request.header("X-Branch-Id").isPresent()) {
            int branch = RequestSecurity.requireBranch(request, principal, false);
            if (requested != null && requested != branch) {
                throw new AuthorizationException(403, "BRANCH_MISMATCH", "branchId must match X-Branch-Id");
            }
            return branch;
        }
        if (!principal.isAdmin()) return RequestSecurity.requireBranch(request, principal, false);
        if (requested != null) {
            if (!principal.branchIds.contains(requested)) {
                throw new AuthorizationException(403, "BRANCH_FORBIDDEN", "User is not assigned to this branch");
            }
            return requested;
        }
        RequestSecurity.requireBranch(request, principal, true);
        return null;
    }

    private String jwtSecret() {
        String secret = config.hasPath("auth.jwt.secret") ? config.getString("auth.jwt.secret") : null;
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("Set JWT_SECRET to a value of at least 32 characters");
        }
        return secret;
    }

    private Integer queryInt(Http.Request request, String name) {
        String value = request.getQueryString(name);
        if (value == null) return null;
        if (value.isBlank()) throw new ReportException(400, "INVALID_" + name.toUpperCase(), name + " must be a positive integer");
        try {
            int parsed = Integer.parseInt(value);
            if (parsed <= 0) throw new NumberFormatException();
            return parsed;
        } catch (NumberFormatException e) {
            throw new ReportException(400, "INVALID_" + name.toUpperCase(), name + " must be a positive integer");
        }
    }

    private Integer positiveOrNull(Integer value) {
        return value;
    }

    private int page(Http.Request request) {
        Integer value = queryInt(request, "page");
        if (value == null) return 1;
        if (value > 1000000) throw new ReportException(400, "INVALID_PAGE", "page must be between 1 and 1000000");
        return value;
    }

    private int size(Http.Request request) {
        Integer value = queryInt(request, "size");
        if (value == null) return 20;
        if (value > 100) throw new ReportException(400, "INVALID_SIZE", "size must be between 1 and 100");
        return value;
    }

    private LocalDate date(Http.Request request, String name) {
        String value = request.getQueryString(name);
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new ReportException(400, "INVALID_DATE", name + " must use YYYY-MM-DD");
        }
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ReportException(400, "INVALID_DATE_RANGE", "fromDate must not be after toDate");
        }
    }

    private ObjectNode pageData(ReportRepository.Page<Map<String, Object>> page) {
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
        if (exception instanceof ReportException) {
            ReportException e = (ReportException) exception;
            return error(e.status, e.code, e.getMessage());
        }
        if (exception instanceof IllegalStateException) {
            Logger.error("Report API configuration error", exception);
            return error(503, "REPORT_NOT_CONFIGURED", exception.getMessage());
        }
        Logger.error("Report API request failed", exception);
        return error(503, "REPORT_SERVICE_UNAVAILABLE", "Report service is unavailable");
    }

    private Result error(int status, String code, String message) {
        ObjectNode response = Json.newObject();
        response.put("success", false);
        ObjectNode error = response.putObject("error");
        error.put("code", code);
        error.put("message", message);
        return status(status, response);
    }

    private static final class ReportException extends RuntimeException {
        private final int status;
        private final String code;

        private ReportException(int status, String code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }
    }
}
