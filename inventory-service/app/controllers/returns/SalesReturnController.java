package controllers.returns;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;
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
import repositories.returns.SalesReturnConflictException;
import services.returns.SalesReturnService;

/**
 * Controller REST cho BE-75: API hoan ton cho Sales va xem but toan Stock Ledger.
 */
public class SalesReturnController extends Controller {

    private final SalesReturnService salesReturnService;
    private final ObjectMapper objectMapper;
    private final String serviceToken;

    @Inject
    public SalesReturnController(
            SalesReturnService salesReturnService, ObjectMapper objectMapper, Config config) {
        this.salesReturnService = salesReturnService;
        this.objectMapper = objectMapper;
        this.serviceToken = config.hasPath("sales.service-token")
                ? config.getString("sales.service-token") : "";
    }

    public CompletionStage<Result> returnFromSales(Http.Request request) {
        return CompletableFuture.supplyAsync(() -> {
            if (!authorized(request)) {
                return unauthorized(buildError("UNAUTHORIZED", "Valid Sales service credentials are required"));
            }

            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return badRequest(buildError("INVALID_BODY", "Body JSON khong hop le hoac bi thieu"));
            }

            try {
                SalesReturnRequest returnRequest = Json.fromJson(body, SalesReturnRequest.class);

                Optional<String> branchHeader = request.header("X-Branch-Id");
                if (branchHeader.isEmpty() || branchHeader.get().isBlank()) {
                    return badRequest(buildError("INVALID_BRANCH_ID", "X-Branch-Id is required"));
                }
                int headerBranchId = Integer.parseInt(branchHeader.get().trim());
                if (returnRequest.getBranchId() == null) {
                    returnRequest.setBranchId(headerBranchId);
                } else if (returnRequest.getBranchId() != headerBranchId) {
                    return forbidden(buildError("BRANCH_MISMATCH", "Body branchId must match X-Branch-Id"));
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
            } catch (SalesReturnConflictException ex) {
                return status(CONFLICT, buildError("RETURN_CONFLICT", ex.getMessage()));
            } catch (Exception ex) {
                play.Logger.error("Sales return inventory transaction failed", ex);
                return internalServerError(buildError("RETURN_ERROR", "Could not process Sales return"));
            }
        });
    }

    public CompletionStage<Result> getLedgerByReference(Http.Request request, String referenceId) {
        return CompletableFuture.supplyAsync(() -> {
            if (!authorized(request)) {
                return unauthorized(buildError("UNAUTHORIZED", "Valid Sales service credentials are required"));
            }
            try {
                List<StockLedgerEntry> entries = salesReturnService.getLedgerByReferenceId(referenceId);
                return ok(Json.toJson(entries));
            } catch (IllegalArgumentException ex) {
                return badRequest(buildError("INVALID_REFERENCE_ID", ex.getMessage()));
            } catch (Exception ex) {
                play.Logger.error("Sales return ledger query failed", ex);
                return internalServerError(buildError("LEDGER_ERROR", "Could not read Sales return ledger"));
            }
        });
    }

    private boolean authorized(Http.Request request) {
        if (serviceToken.isBlank()) return false;
        byte[] expected = ("Bearer " + serviceToken).getBytes(StandardCharsets.UTF_8);
        byte[] actual = request.header("Authorization").orElse("").getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }

    private JsonNode buildError(String code, String message) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("error", code);
        node.put("message", message);
        return node;
    }
}