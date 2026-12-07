package controllers.reports;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import javax.inject.Inject;
import models.reports.inventory.InventoryReportQuery;
import models.reports.inventory.InventoryReportResponse;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.reports.InventoryReportService;

/**
 * Controller REST cho báo cáo tồn kho theo kỳ (BE-99).
 */
public class InventoryReportController extends Controller {

    private static final Set<String> ALLOWED_ROLES = Set.of(
            "WH", "AD", "PH", "MANAGER", "ADMIN", "WAREHOUSE", "PHARMACIST"
    );

    private final InventoryReportService reportService;
    private final ObjectMapper objectMapper;

    @Inject
    public InventoryReportController(InventoryReportService reportService, ObjectMapper objectMapper) {
        this.reportService = reportService;
        this.objectMapper = objectMapper;
    }

    public CompletionStage<Result> getInventoryReport(
            Http.Request request,
            Integer branchId,
            Long drugId,
            String keyword,
            String fromDate,
            String toDate,
            Boolean groupByLot
    ) {
        return CompletableFuture.supplyAsync(() -> {
            Optional<String> roleHeader = request.header("X-User-Role");
            if (roleHeader.isPresent()) {
                String normalizedRole = roleHeader.get().trim().toUpperCase(Locale.ROOT);
                if (!ALLOWED_ROLES.contains(normalizedRole)) {
                    return forbidden(buildError("FORBIDDEN", "Không có quyền truy cập báo cáo tồn kho"));
                }
            }

            Integer effectiveBranchId = branchId;
            if (effectiveBranchId == null) {
                Optional<String> branchHeader = request.header("X-Branch-Id");
                if (branchHeader.isPresent() && !branchHeader.get().isBlank()) {
                    try {
                        effectiveBranchId = Integer.parseInt(branchHeader.get().trim());
                    } catch (NumberFormatException ex) {
                        return badRequest(buildError("INVALID_BRANCH_ID", "Header X-Branch-Id phải là số nguyên"));
                    }
                }
            }

            Instant parsedFrom;
            Instant parsedTo;
            try {
                parsedFrom = parseStartOfPeriod(fromDate);
                parsedTo = parseEndOfPeriod(toDate);
            } catch (DateTimeParseException ex) {
                return badRequest(buildError(
                        "INVALID_DATE_FORMAT",
                        "Định dạng ngày không hợp lệ. Dùng yyyy-MM-dd hoặc ISO-8601 Instant"
                ));
            }

            try {
                InventoryReportQuery query = new InventoryReportQuery(
                        effectiveBranchId,
                        drugId,
                        keyword,
                        parsedFrom,
                        parsedTo,
                        Boolean.TRUE.equals(groupByLot)
                );
                InventoryReportResponse response = reportService.generatePeriodReport(query);
                return ok(Json.toJson(response));
            } catch (IllegalArgumentException ex) {
                return badRequest(buildError("INVALID_QUERY", ex.getMessage()));
            } catch (Exception ex) {
                return internalServerError(buildError("REPORT_ERROR", "Lỗi khi tạo báo cáo tồn kho: " + ex.getMessage()));
            }
        });
    }

    private Instant parseStartOfPeriod(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() == 10) {
            return LocalDate.parse(trimmed).atStartOfDay().toInstant(ZoneOffset.UTC);
        }
        return Instant.parse(trimmed);
    }

    private Instant parseEndOfPeriod(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() == 10) {
            return LocalDate.parse(trimmed).atTime(23, 59, 59, 999_000_000).toInstant(ZoneOffset.UTC);
        }
        return Instant.parse(trimmed);
    }

    private JsonNode buildError(String code, String message) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("error", code);
        node.put("message", message);
        return node;
    }
}