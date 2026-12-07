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
import models.reports.transfer.StockTransferReportQuery;
import models.reports.transfer.StockTransferReportResponse;
import models.reports.transfer.TransferReportStatus;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.reports.StockTransferReportService;

/**
 * Controller REST cho BE-103: Bao cao chuyen kho (Phieu, Hang dang chuyen, Chenh lech).
 */
public class StockTransferReportController extends Controller {

    private static final Set<String> ALLOWED_ROLES = Set.of(
            "WH", "AD", "PH", "MANAGER", "ADMIN", "WAREHOUSE", "PHARMACIST"
    );

    private final StockTransferReportService transferReportService;
    private final ObjectMapper objectMapper;

    @Inject
    public StockTransferReportController(StockTransferReportService transferReportService, ObjectMapper objectMapper) {
        this.transferReportService = transferReportService;
        this.objectMapper = objectMapper;
    }

    public CompletionStage<Result> getTransferReport(
            Http.Request request,
            Integer branchId,
            Long drugId,
            String keyword,
            String fromDate,
            String toDate,
            String status,
            Boolean onlyDiscrepancy
    ) {
        return CompletableFuture.supplyAsync(() -> {
            // Kiem tra quyen truy cap qua header X-User-Role neu duoc truyen
            Optional<String> roleHeader = request.header("X-User-Role");
            if (roleHeader.isPresent()) {
                String normalizedRole = roleHeader.get().trim().toUpperCase(Locale.ROOT);
                if (!ALLOWED_ROLES.contains(normalizedRole)) {
                    return forbidden(buildError("FORBIDDEN", "Khong co quyen truy cap bao cao chuyen kho"));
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

            Instant parsedFrom;
            Instant parsedTo;
            try {
                parsedFrom = parseStartDate(fromDate);
                parsedTo = parseEndDate(toDate);
            } catch (DateTimeParseException ex) {
                return badRequest(buildError("INVALID_DATE", "fromDate / toDate phai theo dinh dang yyyy-MM-dd hoac ISO-8601"));
            }

            TransferReportStatus parsedStatus = null;
            if (status != null && !status.isBlank()) {
                try {
                    parsedStatus = TransferReportStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ex) {
                    return badRequest(buildError("INVALID_STATUS", "status khong hop le (IN_TRANSIT, DISCREPANCY, COMPLETED)"));
                }
            }

            try {
                StockTransferReportQuery query = new StockTransferReportQuery(
                        effectiveBranchId,
                        drugId,
                        keyword,
                        parsedFrom,
                        parsedTo,
                        parsedStatus,
                        Boolean.TRUE.equals(onlyDiscrepancy)
                );
                StockTransferReportResponse response = transferReportService.generateTransferReport(query);
                return ok(Json.toJson(response));
            } catch (IllegalArgumentException ex) {
                return badRequest(buildError("INVALID_QUERY", ex.getMessage()));
            } catch (Exception ex) {
                return internalServerError(buildError("REPORT_ERROR", "Loi khi tao bao cao chuyen kho: " + ex.getMessage()));
            }
        });
    }

    private Instant parseStartDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() == 10) {
            return LocalDate.parse(trimmed).atStartOfDay().toInstant(ZoneOffset.UTC);
        }
        return Instant.parse(trimmed);
    }

    private Instant parseEndDate(String raw) {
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