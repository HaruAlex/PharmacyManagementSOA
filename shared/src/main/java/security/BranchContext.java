package security;

import com.fasterxml.jackson.databind.node.ObjectNode;
import play.libs.Json;
import play.libs.typedmap.TypedKey;
import play.mvc.Http;
import play.mvc.Result;
import play.mvc.Results;

import java.util.Objects;

public final class BranchContext {
    public static final TypedKey<BranchContext> REQUEST_CONTEXT =
            TypedKey.create("branch-request-context");
    public static final TypedKey<String> REQUEST_ID =
            TypedKey.create("service-request-id");

    private final JwtIdentity identity;
    private final Integer branchId;

    private BranchContext(JwtIdentity identity, Integer branchId) {
        this.identity = identity;
        this.branchId = branchId;
    }

    public static BranchContext resolve(JwtIdentity identity, Http.RequestHeader request) {
        String header = request.header("X-Branch-Id").orElse(null);
        Integer branchId = "AD".equals(identity.getRole())
                ? null
                : identity.getCurrentBranchId();
        if (header != null) {
            try {
                branchId = Integer.parseInt(header.trim());
            } catch (NumberFormatException exception) {
                throw new BranchContextException(
                        Http.Status.BAD_REQUEST,
                        "INVALID_BRANCH_ID",
                        "X-Branch-Id must be a positive integer");
            }
            if (branchId < 1) {
                throw new BranchContextException(
                        Http.Status.BAD_REQUEST,
                        "INVALID_BRANCH_ID",
                        "X-Branch-Id must be a positive integer");
            }
        }
        if (branchId != null && !identity.getBranchIds().contains(branchId)) {
            throw new BranchContextException(
                    Http.Status.FORBIDDEN,
                    "BRANCH_FORBIDDEN",
                    "The selected branch is not assigned to this user");
        }
        return new BranchContext(identity, branchId);
    }

    public static BranchContext from(Http.RequestHeader request) {
        return request.attrs().getOptional(REQUEST_CONTEXT)
                .orElseGet(() -> {
                    JwtIdentity identity = request.attrs()
                            .getOptional(JwtIdentity.REQUEST_IDENTITY)
                            .orElseThrow(() -> new IllegalStateException(
                                    "Authenticated request identity is missing"));
                    return resolve(identity, request);
                });
    }

    public Integer readScope() {
        if (branchId == null && !"AD".equals(identity.getRole())) {
            throw new BranchContextException(
                    Http.Status.FORBIDDEN,
                    "BRANCH_REQUIRED",
                    "Select an assigned branch to access branch-scoped data");
        }
        return branchId;
    }

    public int requireBranchForWrite() {
        if (branchId == null) {
            int status = "AD".equals(identity.getRole())
                    ? Http.Status.BAD_REQUEST
                    : Http.Status.FORBIDDEN;
            throw new BranchContextException(
                    status,
                    "BRANCH_REQUIRED",
                    "A selected branch is required for this write");
        }
        return branchId;
    }

    public int requirePathBranch(long requestedBranchId) {
        if (requestedBranchId < 1 || requestedBranchId > Integer.MAX_VALUE) {
            throw new BranchContextException(
                    Http.Status.BAD_REQUEST,
                    "INVALID_BRANCH_ID",
                    "Branch ID must be a positive integer");
        }
        if (branchId == null) {
            if ("AD".equals(identity.getRole())) {
                return (int) requestedBranchId;
            }
            throw new BranchContextException(
                    Http.Status.FORBIDDEN,
                    "BRANCH_REQUIRED",
                    "Select an assigned branch to access branch-scoped data");
        }
        if (branchId != requestedBranchId) {
            throw new BranchContextException(
                    Http.Status.FORBIDDEN,
                    "BRANCH_FORBIDDEN",
                    "The requested branch does not match the selected branch");
        }
        return branchId;
    }

    public int requireBodyBranch(Integer requestedBranchId) {
        int selectedBranchId = requireBranchForWrite();
        if (requestedBranchId != null && !Objects.equals(requestedBranchId, selectedBranchId)) {
            throw new BranchContextException(
                    Http.Status.FORBIDDEN,
                    "BRANCH_FORBIDDEN",
                    "The body branchId does not match the selected branch");
        }
        return selectedBranchId;
    }

    public int requireRole(String... allowedRoles) {
        for (String allowedRole : allowedRoles) {
            if (allowedRole.equals(identity.getRole())) {
                return identity.getUserId();
            }
        }
        throw new BranchContextException(
                Http.Status.FORBIDDEN,
                "FORBIDDEN",
                "The user's role cannot access this operation");
    }

    public Integer branchId() {
        return branchId;
    }

    public int userId() {
        return identity.getUserId();
    }

    public String role() {
        return identity.getRole();
    }

    public static Result error(Http.RequestHeader request, BranchContextException exception) {
        String requestId = request.attrs().getOptional(REQUEST_ID)
                .orElseGet(() -> request.header("X-Request-Id").orElse(""));
        ObjectNode body = Json.newObject();
        body.put("success", false);
        body.put("code", exception.code());
        body.put("message", exception.getMessage());
        body.put("requestId", requestId);
        return Results.status(exception.status(), body)
                .as("application/json")
                .withHeader("X-Request-Id", requestId);
    }

    public static final class BranchContextException extends RuntimeException {
        private final int status;
        private final String code;

        public BranchContextException(int status, String code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }

        public int status() {
            return status;
        }

        public String code() {
            return code;
        }
    }
}
