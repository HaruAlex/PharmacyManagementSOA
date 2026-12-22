package controllers.reports;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import models.reports.purchase.PurchaseReportItem;
import models.reports.purchase.PurchaseReportQuery;
import models.reports.purchase.PurchaseReportResponse;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.PurchaseReportService;
import services.ReportExportService;

import javax.inject.Inject;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * BE-100: Controller REST cho báo cáo nhập hàng (Purchase Report).
 * BE-107: Added export functionality (Excel and PDF).
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class PurchaseReportController extends Controller {

    private static final Set<String> ALLOWED_ROLES = Set.of(
            "PU", "WH", "AD", "MANAGER", "ADMIN", "PURCHASER"
    );

    private final PurchaseReportService reportService;
    private final ReportExportService exportService;
    private final ObjectMapper objectMapper;

    @Inject
    public PurchaseReportController(
            PurchaseReportService reportService,
            ReportExportService exportService,
            ObjectMapper objectMapper) {
        this.reportService = reportService;
        this.exportService = exportService;
        this.objectMapper = objectMapper;
    }

    /**
     * GET /reports/purchase
     * 
     * Query parameters:
     * - branchId: Filter by branch (optional)
     * - supplierId: Filter by supplier (optional)
     * - status: Filter by order status (optional)
     * - fromDate: Start date (yyyy-MM-dd or ISO-8601)
     * - toDate: End date (yyyy-MM-dd or ISO-8601)
     * 
     * Returns:
     * - Purchase report with summary and list of orders
     */
    public CompletionStage<Result> getPurchaseReport(
            Http.Request request,
            Integer branchId,
            Long supplierId,
            String status,
            String fromDate,
            String toDate
    ) {
        return CompletableFuture.supplyAsync(() -> {
            // Authorization check
            Optional<String> roleHeader = request.header("X-User-Role");
            if (roleHeader.isPresent()) {
                String normalizedRole = roleHeader.get().trim().toUpperCase(Locale.ROOT);
                if (!ALLOWED_ROLES.contains(normalizedRole)) {
                    return forbidden(buildError("FORBIDDEN", "Không có quyền truy cập báo cáo nhập hàng"));
                }
            }

            // Parse dates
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
                // Build query
                PurchaseReportQuery query = new PurchaseReportQuery(
                        branchId,
                        supplierId,
                        status,
                        parsedFrom,
                        parsedTo
                );

                // Generate report
                PurchaseReportResponse response = reportService.generateReport(query);
                return ok(Json.toJson(response));
            } catch (IllegalArgumentException ex) {
                return badRequest(buildError("INVALID_QUERY", ex.getMessage()));
            } catch (Exception ex) {
                return internalServerError(buildError("REPORT_ERROR", "Lỗi khi tạo báo cáo nhập hàng: " + ex.getMessage()));
            }
        });
    }

    /**
     * BE-107: Export purchase report to Excel or PDF
     * 
     * GET /reports/purchase/export
     * 
     * Query parameters: same as getPurchaseReport, plus:
     * - format: "xlsx" or "pdf"
     */
    public CompletionStage<Result> exportPurchaseReport(
            Http.Request request,
            Integer branchId,
            Long supplierId,
            String status,
            String fromDate,
            String toDate,
            String format
    ) {
        return CompletableFuture.supplyAsync(() -> {
            // Authorization check
            Optional<String> roleHeader = request.header("X-User-Role");
            if (roleHeader.isPresent()) {
                String normalizedRole = roleHeader.get().trim().toUpperCase(Locale.ROOT);
                if (!ALLOWED_ROLES.contains(normalizedRole)) {
                    return forbidden(buildError("FORBIDDEN", "Không có quyền truy cập báo cáo nhập hàng"));
                }
            }

            // Validate format
            String normalizedFormat = format == null ? "xlsx" : format.trim().toLowerCase(Locale.ROOT);
            if (!"xlsx".equals(normalizedFormat) && !"pdf".equals(normalizedFormat)) {
                return badRequest(buildError("INVALID_FORMAT", "format phải là xlsx hoặc pdf"));
            }

            // Parse dates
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
                // Build query
                PurchaseReportQuery query = new PurchaseReportQuery(
                        branchId,
                        supplierId,
                        status,
                        parsedFrom,
                        parsedTo
                );

                // Generate report
                PurchaseReportResponse response = reportService.generateReport(query);

                // Convert to Map format for export
                List<Map<String, Object>> rows = convertToExportFormat(response);

                // Generate filename
                String filename = "bao-cao-nhap-hang-" + 
                    (fromDate != null ? fromDate : "all") + "-" + 
                    (toDate != null ? toDate : "all");

                // Export
                if ("xlsx".equals(normalizedFormat)) {
                    byte[] content = exportService.toExcel(filename, rows);
                    return ok(content)
                            .as("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                            .withHeader("Content-Disposition", "attachment; filename=\"" + filename + ".xlsx\"");
                } else {
                    byte[] content = exportService.toPdf(filename, rows);
                    return ok(content)
                            .as("application/pdf")
                            .withHeader("Content-Disposition", "attachment; filename=\"" + filename + ".pdf\"");
                }
            } catch (IllegalArgumentException ex) {
                return badRequest(buildError("INVALID_QUERY", ex.getMessage()));
            } catch (Exception ex) {
                return internalServerError(buildError("REPORT_ERROR", "Lỗi khi xuất báo cáo nhập hàng: " + ex.getMessage()));
            }
        });
    }

    /**
     * Convert PurchaseReportResponse to List of Maps for export
     */
    private List<Map<String, Object>> convertToExportFormat(PurchaseReportResponse response) {
        List<Map<String, Object>> rows = new ArrayList<>();
        
        for (PurchaseReportItem item : response.getItems()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("Mã đơn", item.getPurchaseOrderCode());
            row.put("Ngày đặt", item.getOrderDate().toString());
            row.put("Nhà cung cấp", item.getSupplierName());
            row.put("Chi nhánh", item.getBranchName());
            row.put("Trạng thái", item.getStatus());
            row.put("Tổng tiền", item.getTotalAmount());
            row.put("Đã thanh toán", item.getPaidAmount());
            row.put("Công nợ", item.getDebtAmount());
            row.put("Số mặt hàng", item.getItemCount());
            rows.add(row);
        }
        
        return rows;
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
