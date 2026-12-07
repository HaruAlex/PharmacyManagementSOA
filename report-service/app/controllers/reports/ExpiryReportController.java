package controllers.reports;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import javax.inject.Inject;
import models.reports.expiry.ExpiryReportQuery;
import models.reports.expiry.ExpiryReportResponse;
import models.reports.expiry.ExpiryStatus;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.reports.ExpiryReportService;

/**
 * Controller REST cho BE-102: Bao cao thuoc het han, can date va gia tri ton that.
 */
public class ExpiryReportController extends Controller {

    private static final Set<String> ALLOWED_ROLES = Set.of(
            "WH", "AD", "PH", "MANAGER", "ADMIN", "WAREHOUSE", "PHARMACIST"
    );

    private final ExpiryReportService expiryReportService;
    private final ObjectMapper objectMapper;

    @Inject
    public ExpiryReportController(ExpiryReportService expiryReportService, ObjectMapper objectMapper) {
        this.expiryReportService = expiryReportService;
        this.objectMapper = objectMapper;
    }

    public CompletionStage<Result> getExpiryReport(
            Http.Request request,
            Integer branchId,
            Long drugId,
            String keyword,
            String asOfDate,
            Integer nearExpiryDays,
            String status
    ) {
        return CompletableFuture.supplyAsync(() -> {
            // Kiem tra quyen truy cap neu co header X-User-Role
            Optional<String> roleHeader = request.header("X-User-Role");
            if (roleHeader.isPresent()) {
                String normalizedRole = roleHeader.get().trim().toUpperCase(Locale.ROOT);
                if (!ALLOWED_ROLES.contains(normalizedRole)) {
                    return forbidden(buildError("FORBIDDEN", "Khong co quyen truy cap bao cao thuoc het han / can date"));
                }
            }

            // Lay branchId tu query param hoac fallback qua header X-Branch-Id
            Integer effectiveBranchId = branchId;
            if (effectiveBranchId == null) {
                Optional<String> branchHeader = request.header("X-Branch-Id");
                if (branchHeader.isPresent() && !branchHeader.get().isBlank()) {
                    try {
                        effectiveBranchId = Integer.parseInt(branchHeader.get().trim());
                    } catch (NumberFormatException ex) {
                        return badRequest(buildError("INVALID_BRANCH_ID", "Header X-Branch-Id phai la so nguyen"));
                    }
                }
            }

            // Parse ngay moc asOfDate theo chuan yyyy-MM-dd
            LocalDate parsedAsOfDate = null;
            if (asOfDate != null && !asOfDate.isBlank()) {
                try {
                    parsedAsOfDate = LocalDate.parse(asOfDate.trim());
                } catch (DateTimeParseException ex) {
                    return badRequest(buildError("INVALID_DATE", "asOfDate phai theo dinh dang yyyy-MM-dd"));
                }
            }

            // Parse bo loc trang thai EXPIRED / NEAR_EXPIRY neu co
            ExpiryStatus parsedStatus = null;
            if (status != null && !status.isBlank()) {
                try {
                    parsedStatus = ExpiryStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ex) {
                    return badRequest(buildError("INVALID_STATUS", "status chi chap nhan EXPIRED hoac NEAR_EXPIRY"));
                }
            }

            try {
                ExpiryReportQuery query = new ExpiryReportQuery(
                        effectiveBranchId,
                        drugId,
                        keyword,
                        parsedAsOfDate,
                        nearExpiryDays,
                        parsedStatus
                );
                ExpiryReportResponse response = expiryReportService.generateExpiryReport(query);
                return ok(Json.toJson(response));
            } catch (IllegalArgumentException ex) {
                return badRequest(buildError("INVALID_QUERY", ex.getMessage()));
            } catch (Exception ex) {
                return internalServerError(buildError("REPORT_ERROR", "Loi khi tao bao cao thuoc het han / can date: " + ex.getMessage()));
            }
        });
    }

    private JsonNode buildError(String code, String message) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("error", code);
        node.put("message", message);
        return node;
    }
}