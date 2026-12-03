package controllers;

import com.fasterxml.jackson.databind.node.ObjectNode;
import play.libs.Files.TemporaryFile;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import security.BranchContext.BranchContextException;
import services.DrugExcelService;

import javax.inject.Inject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Locale;

/** Các API tải lên và tải xuống tệp Excel danh mục thuốc. */
public class DrugExcelController extends CatalogControllerSupport {
    private static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final DrugExcelService excel;

    @Inject
    public DrugExcelController(DrugExcelService excel) {
        this.excel = excel;
    }

    /** Nhập tệp Excel và trả lỗi kiểm tra kèm số dòng trong bảng tính. */
    public Result importWorkbook(Http.Request request) {
        try {
            BranchContext.from(request).requireRole("AD");
            Http.MultipartFormData<TemporaryFile> multipart = request.body().asMultipartFormData();
            if (multipart == null) {
                throw new IllegalArgumentException("Upload an Excel workbook in multipart field 'file'");
            }
            Http.MultipartFormData.FilePart<TemporaryFile> upload = multipart.getFile("file");
            if (upload == null || upload.getRef() == null) {
                throw new IllegalArgumentException("Upload an Excel workbook in multipart field 'file'");
            }
            String filename = upload.getFilename() == null
                    ? ""
                    : upload.getFilename().toLowerCase(Locale.ROOT);
            if (!filename.endsWith(".xlsx") && !filename.endsWith(".xls")) {
                throw new IllegalArgumentException("Only .xlsx and .xls files are supported");
            }

            DrugExcelService.ImportResult result;
            try (InputStream input = Files.newInputStream(upload.getRef().path())) {
                result = excel.importWorkbook(input);
            }
            ObjectNode response = Json.newObject();
            response.put("importedCount", result.getImportedCount());
            response.set("errors", Json.toJson(result.getErrors()));
            if (!result.isSuccessful()) {
                return badRequest(response);
            }
            return ok(response);
        } catch (IllegalArgumentException e) {
            return invalidRequest(e);
        } catch (BranchContextException e) {
            return BranchContext.error(request, e);
        } catch (IOException e) {
            return internalError("read drug workbook", e);
        } catch (Exception e) {
            return internalError("import drugs from workbook", e);
        }
    }

    /** Tải danh mục thuốc theo bộ lọc dưới dạng tệp Excel đính kèm. */
    public Result download(Http.Request request) {
        try {
            BranchContext.from(request).requireRole("AD");
            String type = request.getQueryString("type");
            if (type != null && !type.trim().isEmpty()) {
                type = type.trim().toUpperCase(Locale.ROOT);
                if (!"OTC".equals(type) && !"RX".equals(type) && !"CONTROLLED".equals(type)) {
                    throw new IllegalArgumentException("type must be OTC, RX, or CONTROLLED");
                }
            }
            Long groupId = ApiSupport.optionalPositiveQueryLong(
                    request.getQueryString("groupId"), "groupId");
            byte[] workbook = excel.exportWorkbook(excel.findDrugsForExport(
                    request.getQueryString("q"), groupId, type));
            return ok(workbook)
                    .as(XLSX_CONTENT_TYPE)
                    .withHeader("Content-Disposition", "attachment; filename=\"catalog-drugs.xlsx\"");
        } catch (IllegalArgumentException e) {
            return invalidRequest(e);
        } catch (BranchContextException e) {
            return BranchContext.error(request, e);
        } catch (Exception e) {
            return internalError("export drugs to workbook", e);
        }
    }
}
