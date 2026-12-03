package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import models.Drug;
import models.DrugPrice;
import models.Unit;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import repositories.BranchRepository;
import repositories.DrugPriceRepository;
import repositories.DrugRepository;
import repositories.UnitRepository;
import security.BranchContext;
import security.BranchContext.BranchContextException;

import javax.inject.Inject;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

/** Cung cấp giá toàn chuỗi theo ngày hiệu lực và giá ghi đè theo chi nhánh. */
public class DrugPriceController extends CatalogControllerSupport {
    private final DrugPriceRepository prices;
    private final DrugRepository drugs;
    private final UnitRepository units;
    private final BranchRepository branches;

    @Inject
    public DrugPriceController(
            DrugPriceRepository prices,
            DrugRepository drugs,
            UnitRepository units,
            BranchRepository branches) {
        this.prices = prices;
        this.drugs = drugs;
        this.units = units;
        this.branches = branches;
    }

    /** Trả giá có hiệu lực của từng đơn vị, ưu tiên giá chi nhánh nếu đã cấu hình. */
    public Result list(Http.Request request) {
        try {
            BranchContext context = BranchContext.from(request);
            Long drugId = ApiSupport.optionalPositiveQueryLong(request.getQueryString("drugId"), "drugId");
            if (drugId == null) {
                throw new IllegalArgumentException("drugId is required");
            }
            Long branchId = readBranchScope(context, request);
            LocalDate effectiveOn = parseQueryDate(request.getQueryString("effectiveOn"), "effectiveOn");
            Optional<Drug> drug = drugs.findById(drugId);
            if (!drug.isPresent() || !"ACTIVE".equals(drug.get().getStatus())) {
                return notFound(ApiSupport.error("NOT_FOUND", "Drug not found"));
            }
            if (branchId != null && !isActiveBranch(branchId)) {
                return notFound(ApiSupport.error("NOT_FOUND", "Branch not found"));
            }

            List<DrugPrice> items = prices.findPrices(drugId, branchId, effectiveOn);
            com.fasterxml.jackson.databind.node.ObjectNode response = Json.newObject();
            response.put("drugId", drugId);
            if (branchId == null) response.putNull("branchId"); else response.put("branchId", branchId);
            response.put("effectiveOn", effectiveOn.toString());
            response.set("items", Json.toJson(items));
            response.put("total", items.size());
            return ok(response);
        } catch (IllegalArgumentException e) {
            return invalidRequest(e);
        } catch (BranchContextException e) {
            return BranchContext.error(request, e);
        } catch (Exception e) {
            return internalError("list drug prices", e);
        }
    }

    /** Lưu giá mặc định toàn chuỗi hoặc giá chi nhánh kể từ ngày effectiveFrom. */
    public Result set(Http.Request request) {
        try {
            BranchContext context = BranchContext.from(request);
            context.requireRole("AD");
            JsonNode body = ApiSupport.jsonBody(request.body().asJson());
            long drugId = ApiSupport.requiredPositiveLong(body, "drugId");
            long unitId = ApiSupport.requiredPositiveLong(body, "unitId");
            Long branchId = writeBranchScope(context, body);
            BigDecimal salePrice = ApiSupport.requiredNonNegativeDecimal(body, "salePrice", 2);
            LocalDate effectiveFrom = ApiSupport.optionalDate(body, "effectiveFrom");
            if (effectiveFrom == null) effectiveFrom = LocalDate.now();

            Drug drug = drugs.findById(drugId).orElse(null);
            if (drug == null || !"ACTIVE".equals(drug.getStatus())) {
                return notFound(ApiSupport.error("NOT_FOUND", "Drug not found"));
            }
            if (branchId != null && !isActiveBranch(branchId)) {
                return notFound(ApiSupport.error("NOT_FOUND", "Branch not found"));
            }
            Unit unit = units.findById(unitId).orElse(null);
            if (unit == null || !"ACTIVE".equals(unit.getStatus())
                    || !prices.hasSaleUnit(drugId, unitId)) {
                return badRequest(ApiSupport.error(
                        "INVALID_UNIT", "unitId must be the drug's active base or sale unit"));
            }

            prices.savePrice(branchId, drugId, unitId, salePrice, effectiveFrom);
            List<DrugPrice> items = prices.findPrices(drugId, branchId, LocalDate.now());
            com.fasterxml.jackson.databind.node.ObjectNode response = Json.newObject();
            response.put("drugId", drugId);
            if (branchId == null) response.putNull("branchId"); else response.put("branchId", branchId);
            response.put("effectiveFrom", effectiveFrom.toString());
            response.set("items", Json.toJson(items));
            return ok(response);
        } catch (IllegalArgumentException e) {
            return invalidRequest(e);
        } catch (BranchContextException e) {
            return BranchContext.error(request, e);
        } catch (Exception e) {
            return internalError("set drug price", e);
        }
    }

    /** Ưu tiên branchId truyền rõ ràng; nếu thiếu thì dùng chi nhánh đã chọn trong request. */
    private Long readBranchScope(BranchContext context, Http.Request request) {
        Long requested = ApiSupport.optionalPositiveQueryLong(
                request.getQueryString("branchId"), "branchId");
        if (requested != null) {
            return (long) context.requirePathBranch(requested);
        }
        Integer selected = context.readScope();
        return selected == null ? null : selected.longValue();
    }

    /** branchId null chọn giá mặc định toàn chuỗi; ID dương chọn giá của chi nhánh đó. */
    private Long writeBranchScope(BranchContext context, JsonNode body) {
        if (!body.has("branchId")) {
            Integer selected = context.branchId();
            return selected == null ? null : selected.longValue();
        }
        JsonNode branch = body.get("branchId");
        if (branch == null || branch.isNull()) {
            return null;
        }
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

    private LocalDate parseQueryDate(String value, String field) {
        if (value == null || value.trim().isEmpty()) return LocalDate.now();
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(field + " must use YYYY-MM-DD format");
        }
    }
}
