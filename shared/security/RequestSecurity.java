package security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import play.mvc.Http;

import java.util.HashSet;
import java.util.Set;

public final class RequestSecurity {
    private RequestSecurity() {
    }

    public static Principal authenticate(Http.RequestHeader request, String secret) {
        String authorization = request.header("Authorization").orElse("");
        if (!authorization.startsWith("Bearer ")) {
            throw new AuthorizationException(401, "UNAUTHENTICATED", "Bearer token is required");
        }
        try {
            ObjectNode claims = JwtToken.verify(authorization.substring(7), secret);
            return new Principal(claims);
        } catch (IllegalArgumentException e) {
            throw new AuthorizationException(401, "INVALID_TOKEN", "Bearer token is invalid or expired");
        }
    }

    public static int requireBranch(Http.RequestHeader request, Principal principal, boolean allowAllBranches) {
        String header = request.header("X-Branch-Id").orElse(null);
        if (header == null || header.isBlank()) {
            if (allowAllBranches && principal.isAdmin()) return 0;
            throw new AuthorizationException(400, "BRANCH_REQUIRED", "X-Branch-Id is required");
        }
        int branchId;
        try {
            branchId = Integer.parseInt(header);
        } catch (NumberFormatException e) {
            throw new AuthorizationException(400, "INVALID_BRANCH", "X-Branch-Id must be an integer");
        }
        if (branchId <= 0) throw new AuthorizationException(400, "INVALID_BRANCH", "X-Branch-Id must be positive");
        if (!principal.branchIds.contains(branchId)) {
            throw new AuthorizationException(403, "BRANCH_FORBIDDEN", "User is not assigned to this branch");
        }
        return branchId;
    }

    public static void requirePermission(Principal principal, String permission) {
        if (!principal.isAdmin() && !principal.permissions.contains(permission)) {
            throw new AuthorizationException(403, "FORBIDDEN", "Insufficient permission");
        }
    }

    public static final class Principal {
        public final ObjectNode claims;
        public final int userId;
        public final String role;
        public final Set<Integer> branchIds = new HashSet<>();
        public final Set<String> permissions = new HashSet<>();

        private Principal(ObjectNode claims) {
            this.claims = claims.deepCopy();
            this.userId = claims.path("userId").asInt();
            this.role = claims.path("role").asText();
            readIntegers(claims.path("branchIds"), branchIds);
            readStrings(claims.path("permissions"), permissions);
        }

        public boolean isAdmin() {
            return "AD".equals(role);
        }

        private void readIntegers(JsonNode array, Set<Integer> target) {
            if (array.isArray()) {
                for (JsonNode value : array) {
                    if (value.canConvertToInt() && value.asInt() > 0) target.add(value.asInt());
                }
            }
        }

        private void readStrings(JsonNode array, Set<String> target) {
            if (array.isArray()) {
                for (JsonNode value : array) {
                    if (value.isTextual()) target.add(value.asText());
                }
            }
        }
    }
}
