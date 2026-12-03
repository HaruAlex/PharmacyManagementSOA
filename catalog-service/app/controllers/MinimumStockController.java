package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import models.Drug;
import models.MinimumStockSetting;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import repositories.BranchRepository;
import repositories.DrugPriceRepository;
import repositories.DrugRepository;
import repositories.MinimumStockRepository;
import security.BranchContext;
import security.BranchContext.BranchContextException;

import javax.inject.Inject;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Đọc và cập nhật ngưỡng tồn tối thiểu của từng thuốc tại chi nhánh. */
public class MinimumStockController extends CatalogControllerSupport {
    private final MinimumStockRepository settings;
    private final DrugRepository drugs;
    private final DrugPriceRepository prices;
    private final BranchRepository branches;

    @Inject
    public MinimumStockController(
            MinimumStockRepository settings,
            DrugRepository drugs,
            DrugPriceRepository prices,
            BranchRepository branches) {
        this.settings = settings;
        this.drugs = drugs;
        this.prices = prices;
        this.branches = branches;
    }

    /** Liệt kê ngưỡng tồn của thuốc và chi nhánh đang hoạt động, có thể giới hạn theo chi nhánh. */
    public Result list(Http.Request request) {
        try {
            BranchContext context = BranchContext.from(request);
            Long branchId = readBranchScope(context, request);
            if (branchId != null && !isActiveBranch(branchId)) {
                return notFound(ApiSupport.error("NOT_FOUND", "Branch not found"));
            }
            List<MinimumStockSetting> items = settings.find(branchId);
            com.fasterxml.jackson.databind.node.ObjectNode response = Json.newObject();
            if (branchId == null) response.putNull("branchId"); else response.put("branchId", branchId);
            response.set("items", Json.toJson(items));
            response.put("total", items.size());
            return ok(response);
        } catch (IllegalArgumentException e) {
            return invalidRequest(e);
        } catch (BranchContextException e) {
            return BranchContext.error(request, e);
        } catch (Exception e) {
            return internalError("list minimum stock settings", e);
        }
    }

    /** Cập nhật ngưỡng tồn cho một thuốc tại một chi nhánh, theo đơn vị cơ sở. */
    public Result set(Http.Request request) {
        try {
            BranchContext context = BranchContext.from(request);
            context.requireRole("AD");
            JsonNode body = ApiSupport.jsonBody(request.body().asJson());
            Long branchId = writeBranchScope(context, body);
            if (branchId == null) {
                throw new IllegalArgumentException("branchId is required for minimum stock settings");
            }
            long drugId = ApiSupport.requiredPositiveLong(body, "drugId");
            BigDecimal minimumStock = ApiSupport.requiredNonNegativeDecimal(body, "minimumStock", 2);
            if (!isActiveBranch(branchId)) {
                return notFound(ApiSupport.error("NOT_FOUND", "Branch not found"));
            }
            Drug drug = drugs.findById(drugId).orElse(null);
            if (drug == null || !"ACTIVE".equals(drug.getStatus())) {
                return notFound(ApiSupport.error("NOT_FOUND", "Drug not found"));
            }

            // Giữ giá bán cũ khi thao tác này cần tạo dòng BranchDrugSettings mới.
            BigDecimal defaultPrice = prices.findCurrentBasePrice(drugId, null, LocalDate.now());
            settings.save(branchId, drugId, minimumStock, defaultPrice);
            Optional<MinimumStockSetting> saved = settings.find(branchId).stream()
                    .filter(item -> item.getDrugId().equals(drugId))
                    .findFirst();
            return saved.map(value -> ok(Json.toJson(value)))
                    .orElseGet(() -> internalServerError(
                            ApiSupport.error("INTERNAL_ERROR", "Minimum stock setting was not persisted")));
        } catch (IllegalArgumentException e) {
            return invalidRequest(e);
        } catch (BranchContextException e) {
            return BranchContext.error(request, e);
        } catch (Exception e) {
            return internalError("set minimum stock", e);
        }
    }

    private Long readBranchScope(BranchContext context, Http.Request request) {
        Long requested = ApiSupport.optionalPositiveQueryLong(
                request.getQueryString("branchId"), "branchId");
        if (requested != null) return (long) context.requirePathBranch(requested);
        Integer selected = context.readScope();
        return selected == null ? null : selected.longValue();
    }

    private Long writeBranchScope(BranchContext context, JsonNode body) {
        if (!body.has("branchId")) {
            Integer selected = context.branchId();
            return selected == null ? null : selected.longValue();
        }
        JsonNode branch = body.get("branchId");
        if (branch == null || branch.isNull()
                || !branch.isIntegralNumber() || !branch.canConvertToLong() || branch.longValue() < 1) {
            throw new IllegalArgumentException("branchId must be a positive integer");
        }
        return (long) context.requirePathBranch(branch.longValue());
    }

    private boolean isActiveBranch(long branchId) {
        return branches.findById(branchId)
                .map(branch -> "ACTIVE".equals(branch.getStatus()))
                .orElse(false);
    }
}
