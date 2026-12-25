package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import models.KnowledgeDocument;
import models.KnowledgeFilter;
import models.PagedResult;
import play.libs.Files;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import services.KnowledgeService;
import utils.AiApiException;
import utils.ApiResponses;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Controller quản trị kho tri thức AI (chỉ AD được phép truy cập).
 */
@Singleton
public class KnowledgeController extends Controller {
    private final KnowledgeService knowledgeService;

    @Inject
    public KnowledgeController(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    public Result list(
            Http.Request request,
            String keyword,
            String category,
            String roleCode,
            String branchId,
            Boolean isActive,
            String indexStatus,
            Integer page,
            Integer size) {
        try {
            BranchContext.from(request).requireRole("AD");
            boolean globalOnly = "GLOBAL".equalsIgnoreCase(branchId);
            Integer parsedBranchId = null;
            if (!globalOnly && branchId != null && !branchId.isBlank()) {
                try {
                    parsedBranchId = Integer.parseInt(branchId.trim());
                } catch (NumberFormatException e) {
                    throw new AiApiException(400, "VALIDATION_ERROR", "branchId không hợp lệ");
                }
            }
            KnowledgeFilter filter = new KnowledgeFilter(
                    keyword, category, roleCode, parsedBranchId, globalOnly, isActive, indexStatus,
                    page == null ? 0 : page, size == null ? 20 : size);
            PagedResult<KnowledgeDocument> result = knowledgeService.list(filter);

            ObjectNode json = Json.newObject();
            ArrayNode items = json.putArray("items");
            for (KnowledgeDocument doc : result.getItems()) {
                items.add(toJson(doc));
            }
            json.put("page", result.getPage());
            json.put("size", result.getSize());
            json.put("totalItems", result.getTotalItems());
            json.put("totalPages", result.getTotalPages());
            return ApiResponses.okJson(json);
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result get(Http.Request request, int id) {
        try {
            BranchContext.from(request).requireRole("AD");
            return ApiResponses.okJson(toJson(knowledgeService.get(id)));
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result upload(Http.Request request) {
        try {
            int userId = BranchContext.from(request).requireRole("AD");
            Http.MultipartFormData<Files.TemporaryFile> formData = request.body().asMultipartFormData();
            if (formData == null) {
                throw new AiApiException(400, "VALIDATION_ERROR", "Yêu cầu phải gửi dạng multipart/form-data");
            }
            Http.MultipartFormData.FilePart<Files.TemporaryFile> filePart = formData.getFile("file");
            if (filePart == null || filePart.getRef() == null) {
                throw new AiApiException(400, "VALIDATION_ERROR", "Thiếu tệp tài liệu (field 'file')");
            }

            Map<String, String[]> fields = formData.asFormUrlEncoded();
            String title = firstValue(fields, "title");
            String category = firstValue(fields, "category");
            List<String> roles = allValues(fields, "roles");
            Integer branchId = parseOptionalBranchId(firstValue(fields, "branchId"));
            String activeRaw = firstValue(fields, "isActive");
            boolean active = activeRaw == null || activeRaw.isBlank() || Boolean.parseBoolean(activeRaw);

            KnowledgeDocument created = knowledgeService.createAndIndex(
                    title, category, roles, branchId, active,
                    filePart.getFilename(), filePart.getRef().path(), userId);
            return ApiResponses.createdJson(toJson(created));
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result update(Http.Request request, int id) {
        try {
            int userId = BranchContext.from(request).requireRole("AD");
            String contentType = request.contentType().orElse("");
            if (contentType.toLowerCase().contains("multipart/form-data")) {
                Http.MultipartFormData<Files.TemporaryFile> formData = request.body().asMultipartFormData();
                if (formData == null) {
                    throw new AiApiException(400, "VALIDATION_ERROR", "Dữ liệu multipart không hợp lệ");
                }
                Map<String, String[]> fields = formData.asFormUrlEncoded();
                String title = firstValue(fields, "title");
                String category = firstValue(fields, "category");
                List<String> roles = fields.containsKey("roles") ? allValues(fields, "roles") : null;
                Integer branchId = parseOptionalBranchId(firstValue(fields, "branchId"));
                String activeRaw = firstValue(fields, "isActive");
                Boolean active = activeRaw == null || activeRaw.isBlank() ? null : Boolean.parseBoolean(activeRaw);

                Http.MultipartFormData.FilePart<Files.TemporaryFile> filePart = formData.getFile("file");
                KnowledgeDocument updated = (filePart != null && filePart.getRef() != null)
                        ? knowledgeService.updateWithFile(id, title, category, branchId, active, roles,
                        filePart.getFilename(), filePart.getRef().path(), userId)
                        : knowledgeService.updateMetadata(id, title, category, branchId, active, roles, userId);
                return ApiResponses.okJson(toJson(updated));
            }

            JsonNode body = request.body().asJson();
            if (body == null || !body.isObject()) {
                throw new AiApiException(400, "VALIDATION_ERROR", "Dữ liệu JSON không hợp lệ");
            }
            String title = body.hasNonNull("title") ? body.get("title").asText() : null;
            String category = body.hasNonNull("category") ? body.get("category").asText() : null;
            Integer branchId = body.has("branchId") && !body.get("branchId").isNull()
                    ? parseOptionalBranchId(body.get("branchId").asText())
                    : null;
            Boolean active = body.hasNonNull("isActive") ? body.get("isActive").asBoolean() : null;
            List<String> roles = null;
            if (body.has("roles") && body.get("roles").isArray()) {
                roles = new ArrayList<>();
                for (JsonNode r : body.get("roles")) {
                    roles.add(r.asText());
                }
            }
            return ApiResponses.okJson(toJson(
                    knowledgeService.updateMetadata(id, title, category, branchId, active, roles, userId)));
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result toggleStatus(Http.Request request, int id) {
        try {
            int userId = BranchContext.from(request).requireRole("AD");
            JsonNode body = request.body().asJson();
            if (body == null || !body.has("isActive") || !body.get("isActive").isBoolean()) {
                throw new AiApiException(400, "VALIDATION_ERROR", "Thiếu trường boolean 'isActive'");
            }
            return ApiResponses.okJson(toJson(
                    knowledgeService.toggleStatus(id, body.get("isActive").asBoolean(), userId)));
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result reindex(Http.Request request, int id) {
        try {
            BranchContext.from(request).requireRole("AD");
            return ApiResponses.okJson(toJson(knowledgeService.reindex(id)));
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    public Result delete(Http.Request request, int id) {
        try {
            BranchContext.from(request).requireRole("AD");
            knowledgeService.delete(id);
            return ApiResponses.noContent();
        } catch (RuntimeException e) {
            return ApiResponses.fromException(request, e);
        }
    }

    private ObjectNode toJson(KnowledgeDocument doc) {
        ObjectNode node = Json.newObject();
        node.put("documentId", doc.getDocumentId());
        if (doc.getDocCode() == null) node.putNull("docCode"); else node.put("docCode", doc.getDocCode());
        node.put("title", doc.getTitle());
        node.put("category", doc.getCategory());
        node.put("sourceType", doc.getSourceType());
        node.put("fileType", doc.getFileType());
        node.put("originalFileName", doc.getOriginalFileName());
        node.put("fileSizeBytes", doc.getFileSizeBytes());
        if (doc.getBranchId() == null) node.putNull("branchId"); else node.put("branchId", doc.getBranchId());
        node.put("isActive", doc.isActive());
        node.put("indexStatus", doc.getIndexStatus());
        node.put("chunkCount", doc.getChunkCount());
        if (doc.getLastError() == null) node.putNull("lastError"); else node.put("lastError", doc.getLastError());
        if (doc.getLastIndexedAt() == null) node.putNull("lastIndexedAt");
        else node.put("lastIndexedAt", doc.getLastIndexedAt().toString());
        if (doc.getCreatedAt() == null) node.putNull("createdAt"); else node.put("createdAt", doc.getCreatedAt().toString());
        if (doc.getUpdatedAt() == null) node.putNull("updatedAt"); else node.put("updatedAt", doc.getUpdatedAt().toString());
        ArrayNode roles = node.putArray("roles");
        for (String role : doc.getRoles()) {
            roles.add(role);
        }
        return node;
    }

    private static String firstValue(Map<String, String[]> fields, String key) {
        String[] values = fields.get(key);
        return (values == null || values.length == 0) ? null : values[0];
    }

    private static List<String> allValues(Map<String, String[]> fields, String key) {
        String[] values = fields.get(key);
        if (values == null) {
            return List.of();
        }
        return List.of(values);
    }

    private static Integer parseOptionalBranchId(String raw) {
        if (raw == null || raw.isBlank() || "null".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        try {
            int val = Integer.parseInt(raw.trim());
            if (val < 1) {
                throw new AiApiException(400, "VALIDATION_ERROR", "branchId phải là số nguyên dương");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new AiApiException(400, "VALIDATION_ERROR", "branchId không hợp lệ");
        }
    }
}
