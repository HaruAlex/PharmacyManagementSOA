package security;

import com.fasterxml.jackson.databind.JsonNode;
import play.mvc.Http;
import play.mvc.Result;

public final class SalesBranchSupport {
    private SalesBranchSupport() {
    }

    public static BranchContext context(Http.RequestHeader request) {
        return BranchContext.from(request);
    }

    public static Long readScope(Http.RequestHeader request) {
        Integer branchId = context(request).readScope();
        return branchId == null ? null : branchId.longValue();
    }

    public static long requireWriteBranch(Http.RequestHeader request) {
        return context(request).requireBranchForWrite();
    }

    public static long requirePathBranch(Http.RequestHeader request, long requestedBranchId) {
        return context(request).requirePathBranch(requestedBranchId);
    }

    public static void verifyBodyBranch(JsonNode body, long selectedBranchId) {
        verifyBodyNumber(body, "branchId", selectedBranchId, "BRANCH_FORBIDDEN");
    }

    public static void verifyBodyActor(JsonNode body, String field, long actorId) {
        verifyBodyNumber(body, field, actorId, "USER_FORBIDDEN");
    }

    private static void verifyBodyNumber(JsonNode body, String field, long expected, String code) {
        if (body == null || !body.has(field) || body.get(field).isNull()) {
            return;
        }
        JsonNode value = body.get(field);
        if (!value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() < 1) {
            throw new BranchContext.BranchContextException(
                    Http.Status.BAD_REQUEST,
                    "INVALID_" + field.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase(),
                    field + " must be a positive integer");
        }
        if (value.longValue() != expected) {
            throw new BranchContext.BranchContextException(
                    Http.Status.FORBIDDEN,
                    code,
                    "The body " + field + " does not match the authenticated context");
        }
    }

    public static long actorId(Http.RequestHeader request) {
        return context(request).userId();
    }

    public static String requestId(Http.RequestHeader request) {
        return request.attrs().getOptional(BranchContext.REQUEST_ID)
                .orElseGet(() -> request.header("X-Request-Id").orElse(""));
    }

    public static Result error(Http.RequestHeader request, BranchContext.BranchContextException exception) {
        return BranchContext.error(request, exception);
    }
}
