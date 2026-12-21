package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import play.Logger;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import repositories.ReportRepository;
import security.BranchContext;
import services.ReportExportService;
import services.ReportService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Singleton
public class ReportController extends Controller {
    private final ReportRepository repository;
    private final ReportService reportService;
    private final ReportExportService exportService;

    @Inject
    public ReportController(
            ReportRepository repository,
            ReportService reportService,
            ReportExportService exportService) {
        this.repository = repository;
        this.reportService = reportService;
        this.exportService = exportService;
    }

    // BE-98: tra ve thuoc ban chay/bán chậm theo ngay va chi nhanh.
    public Result drugSales(String from, String to, Long branchId, String sort, Integer limit) {
        try {
            validateDateRange(from, to);
            int pageLimit = normalizeLimit(limit);
            if (!"fast".equalsIgnoreCase(sort) && !"slow".equalsIgnoreCase(sort)) {
                return badRequest(error("INVALID_SORT", "sort must be fast or slow"));
            }

            List<ReportRepository.DrugSalesRow> rows =
                    new ArrayList<>(repository.drugSales(from, to, branchId, pageLimit, sort));
            if ("slow".equalsIgnoreCase(sort)) {
                rows.sort((left, right) -> left.quantitySold.compareTo(right.quantitySold));
            }

            ArrayNode data = Json.newArray();
            for (ReportRepository.DrugSalesRow row : rows) {
                ObjectNode item = Json.newObject();
                item.put("drugId", row.drugId);
                item.put("drugCode", row.drugCode);
                item.put("drugName", row.drugName);
                item.put("quantitySold", row.quantitySold);
                item.put("revenue", row.revenue);
                data.add(item);
            }

            ObjectNode response = Json.newObject();
            response.put("from", from);
            response.put("to", to);
            if (branchId != null) {
                response.put("branchId", branchId);
            }
            response.put("sort", sort.toLowerCase(Locale.ROOT));
            response.set("items", data);
            return ok(response);
        } catch (DateTimeParseException | IllegalArgumentException e) {
            return badRequest(error("INVALID_REQUEST", e.getMessage()));
        } catch (Exception e) {
            Logger.error("Failed to load drug sales report", e);
            return internalServerError(error("REPORT_ERROR", "Không thể tải báo cáo thuốc bán chạy/bán chậm"));
        }
    }

    // BE-105: lap so theo doi don thuoc va so luong thuoc ke don/kiem soat da ban.
    public Result prescriptionJournal(String from, String to, Long branchId, Integer limit) {
        try {
            validateDateRange(from, to);
            int pageLimit = normalizeLimit(limit);
            List<ReportRepository.PrescriptionJournalRow> rows =
                    repository.prescriptionJournal(from, to, branchId, pageLimit);

            ArrayNode data = Json.newArray();
            for (ReportRepository.PrescriptionJournalRow row : rows) {
                ObjectNode item = Json.newObject();
                item.put("prescriptionId", row.prescriptionId);
                item.put("prescriptionCode", row.prescriptionCode);
                if (row.customerId == null) {
                    item.putNull("customerId");
                } else {
                    item.put("customerId", row.customerId);
                }
                item.put("prescriberName", row.prescriberName);
                item.put("facilityName", row.facilityName);
                item.put("prescriptionDate", row.prescriptionDate);
                item.put("createdBy", row.createdBy);
                item.put("createdAt", row.createdAt);
                item.put("invoiceCount", row.invoiceCount);
                item.put("totalAmount", row.totalAmount);
                item.put("controlledQuantity", row.controlledQuantity);
                item.put("prescriptionQuantity", row.prescriptionQuantity);
                data.add(item);
            }

            ObjectNode response = Json.newObject();
            response.put("from", from);
            response.put("to", to);
            if (branchId != null) {
                response.put("branchId", branchId);
            }
            response.set("items", data);
            return ok(response);
        } catch (DateTimeParseException | IllegalArgumentException e) {
            return badRequest(error("INVALID_REQUEST", e.getMessage()));
        } catch (Exception e) {
            Logger.error("Failed to load prescription journal", e);
            return internalServerError(error("REPORT_ERROR", "Không thể tải sổ theo dõi đơn thuốc"));
        }
    }

    public Result revenue(Http.Request request, String from, String to, String groupBy,
                          Long branchId, String paymentMethod) {
        try {
            Long scope = branchScope(request, branchId, "AD", "SP");
            return ok(Json.toJson(reportService.revenue(from, to, scope, groupBy, paymentMethod)));
        } catch (BranchContext.BranchContextException exception) {
            return BranchContext.error(request, exception);
        } catch (IllegalArgumentException exception) {
            return badRequest(error(exception.getMessage()));
        } catch (IllegalStateException exception) {
            Logger.error("Report revenue query failed", exception);
            return internalServerError(error("Không thể tạo báo cáo doanh thu"));
        }
    }

    public Result profit(Http.Request request, String from, String to, Long branchId, String groupBy) {
        try {
            Long scope = branchScope(request, branchId, "AD");
            return ok(Json.toJson(reportService.profit(from, to, scope, groupBy)));
        } catch (BranchContext.BranchContextException exception) {
            return BranchContext.error(request, exception);
        } catch (IllegalArgumentException exception) {
            return badRequest(error(exception.getMessage()));
        } catch (IllegalStateException exception) {
            Logger.error("Report profit query failed", exception);
            return internalServerError(error("Không thể tạo báo cáo lợi nhuận"));
        }
    }

    public Result branchComparison(Http.Request request, String from, String to, Long branchId) {
        try {
            Long scope = branchScope(request, branchId, "AD");
            ObjectNode response = Json.newObject();
            response.put("from", from);
            response.put("to", to);
            response.set("branches", Json.toJson(reportService.branchKpis(from, to, scope)));
            return ok(response);
        } catch (BranchContext.BranchContextException exception) {
            return BranchContext.error(request, exception);
        } catch (IllegalArgumentException exception) {
            return badRequest(error(exception.getMessage()));
        } catch (IllegalStateException exception) {
            Logger.error("Branch comparison query failed", exception);
            return internalServerError(error("Không thể tạo báo cáo so sánh chi nhánh"));
        }
    }

    public Result dashboard(Http.Request request, String from, String to, Long branchId) {
        try {
            Long scope = branchScope(request, branchId, "AD", "WH", "SP");
            ObjectNode response = Json.newObject();
            response.put("from", from);
            response.put("to", to);
            response.set("branches", Json.toJson(reportService.branchKpis(from, to, scope)));
            return ok(response);
        } catch (BranchContext.BranchContextException exception) {
            return BranchContext.error(request, exception);
        } catch (IllegalArgumentException exception) {
            return badRequest(error(exception.getMessage()));
        } catch (IllegalStateException exception) {
            Logger.error("Dashboard query failed", exception);
            return internalServerError(error("Không thể tải dashboard"));
        }
    }

    public Result export(Http.Request request, String report, String from, String to,
                         String format, Long branchId, String groupBy, String paymentMethod) {
        try {
            String normalizedReport = report == null ? "" : report.trim().toLowerCase(Locale.ROOT);
            String normalizedFormat = format == null ? "" : format.trim().toLowerCase(Locale.ROOT);
            if (!"xlsx".equals(normalizedFormat) && !"pdf".equals(normalizedFormat)) {
                return badRequest(error("format must be xlsx or pdf"));
            }

            if ("revenue".equals(normalizedReport)) {
                Long scope = branchScope(request, branchId, "AD", "SP");
                return exportRows(normalizedReport, from, to, format,
                        reportService.revenue(from, to, scope, groupBy, paymentMethod));
            }
            if ("profit".equals(normalizedReport)) {
                Long scope = branchScope(request, branchId, "AD");
                return exportRows(normalizedReport, from, to, format,
                        reportService.profit(from, to, scope, groupBy));
            }
            return badRequest(error("report must be revenue or profit"));
        } catch (BranchContext.BranchContextException exception) {
            return BranchContext.error(request, exception);
        } catch (IllegalArgumentException exception) {
            return badRequest(error(exception.getMessage()));
        } catch (IllegalStateException exception) {
            Logger.error("Report export failed", exception);
            return internalServerError(error("Không thể xuất báo cáo"));
        }
    }

    public Result print(Http.Request request) {
        try {
            JsonNode body = request.body().asJson();
            if (body == null || !body.isObject()) {
                return badRequest(error("INVALID_REQUEST", "Body JSON không hợp lệ"));
            }
            String title = body.hasNonNull("title") ? body.get("title").asText() : "Report";
            String format = body.hasNonNull("format") ? body.get("format").asText() : "pdf";
            JsonNode rowsNode = body.get("rows");
            if (rowsNode == null || !rowsNode.isArray()) {
                return badRequest(error("INVALID_ROWS", "rows phải là mảng JSON"));
            }
            List<Map<String, Object>> rows = new ArrayList<>();
            for (JsonNode row : rowsNode) {
                rows.add(Json.mapper().convertValue(row, Map.class));
            }
            if ("xlsx".equalsIgnoreCase(format)) {
                byte[] content = exportService.toExcel(title, rows);
                return ok(content).as("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        .withHeader("Content-Disposition", "attachment; filename=\"" + title + ".xlsx\"");
            }
            if ("pdf".equalsIgnoreCase(format)) {
                byte[] content = exportService.toPdf(title, rows);
                return ok(content).as("application/pdf")
                        .withHeader("Content-Disposition", "attachment; filename=\"" + title + ".pdf\"");
            }
            return badRequest(error("INVALID_FORMAT", "format must be pdf or xlsx"));
        } catch (IllegalArgumentException e) {
            return badRequest(error("INVALID_REQUEST", e.getMessage()));
        } catch (Exception e) {
            Logger.error("Failed to generate print output", e);
            return internalServerError(error("PRINT_ERROR", "Không thể tạo tệp in"));
        }
    }

    private Result exportRows(String report, String from, String to, String format,
                              List<Map<String, Object>> rows) {
        String normalizedFormat = format == null ? "" : format.trim().toLowerCase(Locale.ROOT);
        String filename = "bao-cao-" + report + "-" + from + "-" + to;
        if ("xlsx".equals(normalizedFormat)) {
            byte[] content = exportService.toExcel(filename, rows);
            return ok(content).as("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                    .withHeader("Content-Disposition", "attachment; filename=\"" + filename + ".xlsx\"");
        }
        if ("pdf".equals(normalizedFormat)) {
            byte[] content = exportService.toPdf(filename, rows);
            return ok(content).as("application/pdf")
                    .withHeader("Content-Disposition", "attachment; filename=\"" + filename + ".pdf\"");
        }
        return badRequest(error("format must be xlsx or pdf"));
    }

    private Long branchScope(Http.Request request, Long requestedBranch, String... allowedRoles) {
        BranchContext context = BranchContext.from(request);
        context.requireRole(allowedRoles);
        if (requestedBranch != null) {
            return (long) context.requirePathBranch(requestedBranch);
        }
        Integer branchScope = context.readScope();
        return branchScope == null ? null : branchScope.longValue();
    }

    private void validateDateRange(String from, String to) {
        ReportService.dateRange(from, to);
    }

    private int normalizeLimit(Integer limit) {
        int normalized = limit == null ? 20 : limit;
        if (normalized < 1 || normalized > 200) {
            throw new IllegalArgumentException("limit must be between 1 and 200");
        }
        return normalized;
    }

    private ObjectNode error(String message) {
        return error("INVALID_REQUEST", message);
    }

    private ObjectNode error(String code, String message) {
        ObjectNode response = Json.newObject();
        response.put("error", code);
        response.put("message", message == null ? "" : message);
        return response;
    }
}