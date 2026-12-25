package utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import play.Logger;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.mvc.Results;
import security.BranchContext;

import java.util.UUID;

/**
 * Helper chuẩn hóa phản hồi JSON và mã lỗi cho ai-service.
 */
public final class ApiResponses {
    private ApiResponses() {
    }

    public static String requestId(Http.RequestHeader request) {
        if (request == null) {
            return UUID.randomUUID().toString();
        }
        return request.attrs().getOptional(BranchContext.REQUEST_ID)
                .filter(id -> !id.isBlank())
                .or(() -> request.header("X-Request-Id").filter(id -> !id.isBlank()))
                .orElseGet(() -> UUID.randomUUID().toString());
    }

    public static Result okJson(JsonNode node) {
        return Results.ok(node).as("application/json");
    }

    public static Result createdJson(JsonNode node) {
        return Results.created(node).as("application/json");
    }

    public static Result noContent() {
        return Results.noContent();
    }

    public static Result error(Http.RequestHeader request, int status, String code, String message) {
        String reqId = requestId(request);
        ObjectNode body = Json.newObject();
        body.put("success", false);
        body.put("code", code);
        body.put("message", message);
        body.put("requestId", reqId);
        return Results.status(status, body)
                .as("application/json")
                .withHeader("X-Request-Id", reqId);
    }

    public static Result fromException(Http.RequestHeader request, Throwable throwable) {
        if (throwable instanceof AiApiException apiEx) {
            return error(request, apiEx.status(), apiEx.code(), apiEx.getMessage());
        }
        if (throwable instanceof BranchContext.BranchContextException branchEx) {
            return error(request, branchEx.status(), branchEx.code(), branchEx.getMessage());
        }
        Logger.error("[" + requestId(request) + "] Unhandled error in ai-service", throwable);
        return error(request, 500, "INTERNAL_ERROR", "Đã xảy ra lỗi hệ thống trong ai-service");
    }
}
