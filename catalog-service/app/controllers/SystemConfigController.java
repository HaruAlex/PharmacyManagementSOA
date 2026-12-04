package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import repositories.BranchRepository;
import repositories.SystemConfigRepository;
import security.BranchContext;
import security.BranchContext.BranchContextException;

import javax.inject.Inject;
import java.math.BigDecimal;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Quản lý cấu hình toàn chuỗi và các giá trị ghi đè theo chi nhánh. */
public class SystemConfigController extends CatalogControllerSupport {
    private static final String[] ALLOWED_KEYS = {
            "expiryWarningDays", "taxRate", "printTemplate", "documentPrefixes"
    };

    private final SystemConfigRepository configs;
    private final BranchRepository branches;

    @Inject
    public SystemConfigController(SystemConfigRepository configs, BranchRepository branches) {
        this.configs = configs;
        this.branches = branches;
    }

    /** Trả cấu hình toàn chuỗi, cấu hình chi nhánh và giá trị hiệu lực sau khi gộp. */
    public Result get(Http.Request request) {
        try {
            BranchContext context = BranchContext.from(request);
            context.requireRole("AD");
            Long branchId = readBranchScope(context, request);
            if (branchId != null && !isActiveBranch(branchId)) {
                return notFound(ApiSupport.error("NOT_FOUND", "Branch not found"));
            }

            Map<String, String> globalValues = configs.find(null);
            Map<String, String> branchValues = branchId == null ? Map.of() : configs.find(branchId);
            ObjectNode global = decode(globalValues);
            ObjectNode branch = decode(branchValues);
            ObjectNode effective = global.deepCopy();
            // Giá trị chi nhánh ghi đè khi đọc nhưng không làm thay đổi cấu hình toàn chuỗi đã lưu.
            branch.fields().forEachRemaining(entry -> effective.set(entry.getKey(), entry.getValue()));

            return ok(configResponse(branchId, global, branch, effective));
        } catch (IllegalArgumentException e) {
            return invalidRequest(e);
        } catch (BranchContextException e) {
            return BranchContext.error(request, e);
        } catch (Exception e) {
            return internalError("get system configuration", e);
        }
    }

    /** Chỉ lưu các khóa cấu hình được hỗ trợ tại phạm vi đã chọn. */
    public Result put(Http.Request request) {
        try {
            BranchContext context = BranchContext.from(request);
            context.requireRole("AD");
            JsonNode body = ApiSupport.jsonBody(request.body().asJson());
            Long branchId = writeBranchScope(context, body);
            if (branchId != null && !isActiveBranch(branchId)) {
                return notFound(ApiSupport.error("NOT_FOUND", "Branch not found"));
            }
            JsonNode settings = body.get("settings");
            if (settings == null || !settings.isObject() || settings.size() == 0) {
                throw new IllegalArgumentException("settings must be a non-empty JSON object");
            }

            Map<String, String> values = new LinkedHashMap<>();
            Iterator<Map.Entry<String, JsonNode>> fields = settings.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                validateSetting(entry.getKey(), entry.getValue());
                values.put(entry.getKey(), Json.stringify(entry.getValue()));
            }
            configs.save(branchId, values);
            Map<String, String> globalValues = configs.find(null);
            Map<String, String> branchValues = branchId == null ? Map.of() : configs.find(branchId);
            ObjectNode global = decode(globalValues);
            ObjectNode branch = decode(branchValues);
            ObjectNode effective = global.deepCopy();
            branch.fields().forEachRemaining(entry -> effective.set(entry.getKey(), entry.getValue()));
            return ok(configResponse(branchId, global, branch, effective));
        } catch (IllegalArgumentException e) {
            return invalidRequest(e);
        } catch (BranchContextException e) {
            return BranchContext.error(request, e);
        } catch (Exception e) {
            return internalError("update system configuration", e);
        }
    }

    /** Kiểm tra kiểu và miền giá trị của từng cấu hình trước khi lưu vào cơ sở dữ liệu. */
    private void validateSetting(String key, JsonNode value) {
        boolean allowed = false;
        for (String candidate : ALLOWED_KEYS) {
            if (candidate.equals(key)) {
                allowed = true;
                break;
            }
        }
        if (!allowed) {
            throw new IllegalArgumentException("Unsupported configuration key: " + key);
        }
        switch (key) {
            case "expiryWarningDays":
                if (!value.isIntegralNumber() || !value.canConvertToInt()
                        || value.intValue() < 1 || value.intValue() > 3650) {
                    throw new IllegalArgumentException("expiryWarningDays must be an integer from 1 to 3650");
                }
                break;
            case "taxRate":
                if (!value.isNumber() || value.decimalValue().compareTo(BigDecimal.ZERO) < 0
                        || value.decimalValue().compareTo(new BigDecimal("100")) > 0
                        || value.decimalValue().scale() > 2) {
                    throw new IllegalArgumentException("taxRate must be a number from 0 to 100 with at most 2 decimals");
                }
                break;
            case "printTemplate":
                if (!value.isTextual() || value.asText().trim().isEmpty()) {
                    throw new IllegalArgumentException("printTemplate must be non-empty text");
                }
                break;
            case "documentPrefixes":
                if (!value.isObject() || value.size() == 0) {
                    throw new IllegalArgumentException("documentPrefixes must be a non-empty object");
                }
                value.fields().forEachRemaining(entry -> {
                    if (entry.getKey().trim().isEmpty() || !entry.getValue().isTextual()
                            || entry.getValue().asText().trim().isEmpty()) {
                        throw new IllegalArgumentException(
                                "documentPrefixes values must be non-empty text keyed by document type");
                    }
                });
                break;
            default:
                throw new IllegalArgumentException("Unsupported configuration key: " + key);
        }
    }

    private ObjectNode decode(Map<String, String> values) {
        ObjectNode result = Json.newObject();
        values.forEach((key, value) -> result.set(key, Json.parse(value)));
        return result;
    }

    private ObjectNode configResponse(
            Long branchId, ObjectNode global, ObjectNode branch, ObjectNode effective) {
        ObjectNode response = Json.newObject();
        if (branchId == null) response.putNull("branchId"); else response.put("branchId", branchId);
        response.set("global", global);
        response.set("branch", branch);
        response.set("effective", effective);
        return response;
    }

    private Long readBranchScope(BranchContext context, Http.Request request) {
        Long requested = ApiSupport.optionalPositiveQueryLong(
                request.getQueryString("branchId"), "branchId");
        if (requested != null) return (long) context.requirePathBranch(requested);
        Integer selected = context.branchId();
        return selected == null ? null : selected.longValue();
    }

    private Long writeBranchScope(BranchContext context, JsonNode body) {
        if (!body.has("branchId")) {
            Integer selected = context.branchId();
            return selected == null ? null : selected.longValue();
        }
        JsonNode branch = body.get("branchId");
        if (branch == null || branch.isNull()) return null;
        if (!branch.isIntegralNumber() || !branch.canConvertToLong() || branch.longValue() < 1) {
            throw new IllegalArgumentException("branchId must be a positive integer or null");
        }
        return (long) context.requirePathBranch(branch.longValue());
    }

    private boolean isActiveBranch(long branchId) {
        return branches.findById(branchId)
                .map(branch -> "ACTIVE".equals(branch.getStatus()))
                .orElse(false);
    }
}
