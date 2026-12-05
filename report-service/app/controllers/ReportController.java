package controllers;

import com.fasterxml.jackson.databind.node.ObjectNode;
import play.Logger;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import services.ReportExportService;
import services.ReportService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Singleton
public class ReportController extends Controller {
    private final ReportService reportService;
    private final ReportExportService exportService;

    @Inject
    public ReportController(ReportService reportService, ReportExportService exportService) {
        this.reportService = reportService;
        this.exportService = exportService;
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
        Integer selectedBranch = context.readScope();
        if (selectedBranch != null) {
            if (requestedBranch != null && requestedBranch.longValue() != selectedBranch.longValue()) {
                throw new BranchContext.BranchContextException(
                        Http.Status.FORBIDDEN, "BRANCH_FORBIDDEN",
                        "The requested branch does not match the selected branch");
            }
            return selectedBranch.longValue();
        }
        if (requestedBranch != null && (requestedBranch < 1 || requestedBranch > Integer.MAX_VALUE)) {
            throw new IllegalArgumentException("branchId must be a positive 32-bit integer");
        }
        return requestedBranch;
    }

    private ObjectNode error(String message) {
        ObjectNode response = Json.newObject();
        response.put("success", false);
        response.put("message", message);
        return response;
    }
}