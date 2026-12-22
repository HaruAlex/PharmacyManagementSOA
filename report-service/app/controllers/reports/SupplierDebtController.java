package controllers.reports;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import models.reports.debt.SupplierDebtItem;
import models.reports.debt.SupplierDebtQuery;
import models.reports.debt.SupplierDebtResponse;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.SupplierDebtService;
import services.ReportExportService;

import javax.inject.Inject;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * BE-101: Controller REST cho báo cáo công nợ nhà cung cấp (Supplier Debt Report).
 * BE-107: Added export functionality (Excel and PDF).
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class SupplierDebtController extends Controller {

    private static final Set<String> ALLOWED_ROLES = Set.of(
            "PU", "WH", "AD", "FI", "MANAGER", "ADMIN", "PURCHASER", "FINANCE"
    );

    private final SupplierDebtService reportService;
    private final ReportExportService exportService;
    private final ObjectMapper objectMapper;

    @Inject
    public SupplierDebtController(
            SupplierDebtService reportService,
            ReportExportService exportService,
            ObjectMapper objectMapper) {
        this.reportService = reportService;
        this.exportService = exportService;
        this.objectMapper = objectMapper;
    }

    /**
     * GET /reports/supplier-debt
     * 
     * Query parameters:
     * - supplierId: Filter by specific supplier (optional)
     * - keyword: Search in supplier name, code, contact person (optional)
     * - minDebt: Minimum debt amount filter (optional)
     * - onlyWithDebt: Show only suppliers with outstanding debt (optional, default false)
     * 
     * Returns:
     * - Supplier debt report with summary and list of suppliers
     */
    public CompletionStage<Result> getSupplierDebtReport(
            Http.Request request,
            Long supplierId,
            String keyword,
            String minDebt,
            Boolean onlyWithDebt
    ) {
        return CompletableFuture.supplyAsync(() -> {
            // Authorization check
            Optional<String> roleHeader = request.header("X-User-Role");
            if (roleHeader.isPresent()) {
                String normalizedRole = roleHeader.get().trim().toUpperCase(Locale.ROOT);
                if (!ALLOWED_ROLES.contains(normalizedRole)) {
                    return forbidden(buildError("FORBIDDEN", "Không có quyền truy cập báo cáo công nợ nhà cung cấp"));
                }
            }

            try {
                // Parse minDebt from String to BigDecimal
                BigDecimal parsedMinDebt = null;
                if (minDebt != null && !minDebt.isBlank()) {
                    try {
                        parsedMinDebt = new BigDecimal(minDebt);
                    } catch (NumberFormatException e) {
                        return badRequest(buildError("INVALID_MIN_DEBT", "minDebt phải là số hợp lệ"));
                    }
                }
                
                // Build query
                SupplierDebtQuery query = new SupplierDebtQuery(
                        supplierId,
                        keyword,
                        parsedMinDebt,
                        Boolean.TRUE.equals(onlyWithDebt)
                );

                // Generate report
                SupplierDebtResponse response = reportService.generateReport(query);
                return ok(Json.toJson(response));
            } catch (IllegalArgumentException ex) {
                return badRequest(buildError("INVALID_QUERY", ex.getMessage()));
            } catch (Exception ex) {
                return internalServerError(buildError("REPORT_ERROR", "Lỗi khi tạo báo cáo công nợ NCC: " + ex.getMessage()));
            }
        });
    }

    /**
     * BE-107: Export supplier debt report to Excel or PDF
     * 
     * GET /reports/supplier-debt/export
     * 
     * Query parameters: same as getSupplierDebtReport, plus:
     * - format: "xlsx" or "pdf"
     */
    public CompletionStage<Result> exportSupplierDebtReport(
            Http.Request request,
            Long supplierId,
            String keyword,
            String minDebt,
            Boolean onlyWithDebt,
            String format
    ) {
        return CompletableFuture.supplyAsync(() -> {
            // Authorization check
            Optional<String> roleHeader = request.header("X-User-Role");
            if (roleHeader.isPresent()) {
                String normalizedRole = roleHeader.get().trim().toUpperCase(Locale.ROOT);
                if (!ALLOWED_ROLES.contains(normalizedRole)) {
                    return forbidden(buildError("FORBIDDEN", "Không có quyền truy cập báo cáo công nợ nhà cung cấp"));
                }
            }

            // Validate format
            String normalizedFormat = format == null ? "xlsx" : format.trim().toLowerCase(Locale.ROOT);
            if (!"xlsx".equals(normalizedFormat) && !"pdf".equals(normalizedFormat)) {
                return badRequest(buildError("INVALID_FORMAT", "format phải là xlsx hoặc pdf"));
            }

            try {
                // Parse minDebt from String to BigDecimal
                BigDecimal parsedMinDebt = null;
                if (minDebt != null && !minDebt.isBlank()) {
                    try {
                        parsedMinDebt = new BigDecimal(minDebt);
                    } catch (NumberFormatException e) {
                        return badRequest(buildError("INVALID_MIN_DEBT", "minDebt phải là số hợp lệ"));
                    }
                }
                
                // Build query
                SupplierDebtQuery query = new SupplierDebtQuery(
                        supplierId,
                        keyword,
                        parsedMinDebt,
                        Boolean.TRUE.equals(onlyWithDebt)
                );

                // Generate report
                SupplierDebtResponse response = reportService.generateReport(query);

                // Convert to Map format for export
                List<Map<String, Object>> rows = convertToExportFormat(response);

                // Generate filename
                String filename = "bao-cao-cong-no-nha-cung-cap-" + 
                    response.getAsOfDate().toString().substring(0, 10);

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
                return internalServerError(buildError("REPORT_ERROR", "Lỗi khi xuất báo cáo công nợ NCC: " + ex.getMessage()));
            }
        });
    }

    /**
     * Convert SupplierDebtResponse to List of Maps for export
     */
    private List<Map<String, Object>> convertToExportFormat(SupplierDebtResponse response) {
        List<Map<String, Object>> rows = new ArrayList<>();
        
        for (SupplierDebtItem item : response.getItems()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("Mã NCC", item.getSupplierCode());
            row.put("Tên NCC", item.getSupplierName());
            row.put("Người liên hệ", item.getContactPerson());
            row.put("Điện thoại", item.getPhone());
            row.put("Tổng mua", item.getTotalPurchased());
            row.put("Đã thanh toán", item.getTotalPaid());
            row.put("Công nợ", item.getCurrentDebt());
            row.put("Đơn chờ", item.getPendingOrdersCount());
            rows.add(row);
        }
        
        return rows;
    }

    private JsonNode buildError(String code, String message) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("error", code);
        node.put("message", message);
        return node;
    }
}
