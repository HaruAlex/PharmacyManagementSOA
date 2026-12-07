package controllers.returns;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import javax.inject.Inject;
import models.returns.SalesReturnRequest;
import models.returns.SalesReturnResponse;
import models.returns.StockLedgerEntry;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.returns.SalesReturnService;

/**
 * Controller REST cho BE-75: API hoan ton cho Sales va xem but toan Stock Ledger.
 */
public class SalesReturnController extends Controller {

    private static final Set<String> ALLOWED_ROLES = Set.of(
            "WH", "AD", "PH", "SA", "MANAGER", "ADMIN", "WAREHOUSE", "PHARMACIST", "SALES"
    );

    private final SalesReturnService salesReturnService;
    private final ObjectMapper objectMapper;

    @Inject
    public SalesReturnController(SalesReturnService salesReturnService, ObjectMapper objectMapper) {
        this.salesReturnService = salesReturnService;
        this.objectMapper = objectMapper;
    }

    public CompletionStage<Result> returnFromSales(Http.Request request) {
        return CompletableFuture.supplyAsync(() -> {
            // Kiem tra quyen truy cap qua header X-User-Role neu duoc truyen
            Optional<String> roleHeader = request.header("X-User-Role");
            if (roleHeader.isPresent()) {
                String normalizedRole = roleHeader.get().trim().toUpperCase(Locale.ROOT);
                if (!ALLOWED_ROLES.contains(normalizedRole)) {
                    return forbidden(buildError("FORBIDDEN", "Khong co quyen thuc hien hoan ton cho Sales"));
                }
            }

            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return badRequest(buildError("INVALID_BODY", "Body JSON khong hop le hoac bi thieu"));
            }

            try {
                SalesReturnRequest returnRequest = Json.fromJson(body, SalesReturnRequest.class);

                // Ho tro fallback branchId tu header X-Branch-Id neu body chua truyen
                if (returnRequest.getBranchId() == null) {
                    Optional<String> branchHeader = request.header("X-Branch-Id");
                    if (branchHeader.isPresent() && !branchHeader.get().isBlank()) {
                        returnRequest.setBranchId(Integer.parseInt(branchHeader.get().trim()));
                    }
                }

                // Ho tro idempotency key qua header Idempotency-Key neu body chua truyen
                if (returnRequest.getIdempotencyKey() == null || returnRequest.getIdempotencyKey().isBlank()) {
                    request.header("Idempotency-Key").ifPresent(returnRequest::setIdempotencyKey);
                }

                SalesReturnResponse response = salesReturnService.processSalesReturn(returnRequest);
                return ok(Json.toJson(response));
            } catch (NumberFormatException ex) {
                return badRequest(buildError("INVALID_BRANCH_ID", "branchId hoac header X-Branch-Id phai la so nguyen"));
            } catch (IllegalArgumentException ex) {
                return badRequest(buildError("VALIDATION_ERROR", ex.getMessage()));
            } catch (Exception ex) {
                return internalServerError(buildError("RETURN_ERROR", "Loi khi xu ly hoan ton cho Sales: " + ex.getMessage()));
            }
        });
    }

    public CompletionStage<Result> getLedgerByReference(String referenceId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                List<StockLedgerEntry> entries = salesReturnService.getLedgerByReferenceId(referenceId);
                return ok(Json.toJson(entries));
            } catch (IllegalArgumentException ex) {
                return badRequest(buildError("INVALID_REFERENCE_ID", ex.getMessage()));
            } catch (Exception ex) {
                return internalServerError(buildError("LEDGER_ERROR", "Loi khi truy van Stock Ledger: " + ex.getMessage()));
            }
        });
    }

    private JsonNode buildError(String code, String message) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("error", code);
        node.put("message", message);
        return node;
    }
}