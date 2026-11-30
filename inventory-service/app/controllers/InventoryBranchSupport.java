package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import security.BranchContext.BranchContextException;

public final class InventoryBranchSupport {
    private InventoryBranchSupport() {
    }

    public static BranchContext context(Http.RequestHeader request) {
        return BranchContext.from(request);
    }

    public static Long readScope(Http.RequestHeader request) {
        Integer branchId = context(request).readScope();
        return branchId == null ? null : branchId.longValue();
    }

    public static Long readScope(Http.RequestHeader request, Long requestedBranchId) {
        BranchContext branchContext = context(request);
        Integer selectedBranchId = branchContext.readScope();
        if (requestedBranchId == null) {
            return selectedBranchId == null ? null : selectedBranchId.longValue();
        }
        return (long) branchContext.requirePathBranch(requestedBranchId);
    }

    public static long requireWriteBranch(Http.RequestHeader request) {
        return context(request).requireBranchForWrite();
    }

    public static long actorId(Http.RequestHeader request) {
        return context(request).userId();
    }

    public static void verifyBodyBranch(JsonNode body, long selectedBranchId) {
        verifyBodyBranch(body, "branchId", selectedBranchId);
    }

    public static void verifyBodyBranch(JsonNode body, String field, long selectedBranchId) {
        if (body == null || !body.has(field) || body.get(field).isNull()) {
            return;
        }
        JsonNode value = body.get(field);
        if (!value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() < 1) {
            throw new BranchContextException(
                    Http.Status.BAD_REQUEST,
                    "INVALID_BRANCH_ID",
                    "body " + field + " must be a positive integer");
        }
        if (value.longValue() != selectedBranchId) {
            throw new BranchContextException(
                    Http.Status.FORBIDDEN,
                    "BRANCH_FORBIDDEN",
                    "The body " + field + " does not match the selected branch");
        }
    }

    public static void verifyBodyActor(JsonNode body, String field, long actorId) {
        if (body == null || !body.has(field) || body.get(field).isNull()) {
            return;
        }
        JsonNode value = body.get(field);
        if (!value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() < 1) {
            throw new IllegalArgumentException(field + " must be a positive integer");
        }
        if (value.longValue() != actorId) {
            throw new BranchContextException(
                    Http.Status.FORBIDDEN,
                    "USER_FORBIDDEN",
                    "The body user ID does not match the authenticated user");
        }
    }

    public static Result error(Http.RequestHeader request, BranchContextException exception) {
        return BranchContext.error(request, exception);
    }

    public static Result withRequestId(Result result, Http.RequestHeader request) {
        String requestId = request.attrs().getOptional(BranchContext.REQUEST_ID)
                .orElseGet(() -> request.header("X-Request-Id").orElse(""));
        return result.withHeader("X-Request-Id", requestId);
    }
}
