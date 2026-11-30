package security;

import play.libs.typedmap.TypedKey;

import java.util.List;

public final class JwtIdentity {
    public static final TypedKey<JwtIdentity> REQUEST_IDENTITY =
            TypedKey.create("jwt-request-identity");

    private final int userId;
    private final String role;
    private final List<Integer> branchIds;
    private final Integer currentBranchId;

    public JwtIdentity(int userId, String role, List<Integer> branchIds, Integer currentBranchId) {
        this.userId = userId;
        this.role = role;
        this.branchIds = List.copyOf(branchIds);
        this.currentBranchId = currentBranchId;
    }

    public int getUserId() {
        return userId;
    }

    public String getRole() {
        return role;
    }

    public List<Integer> getBranchIds() {
        return branchIds;
    }

    public Integer getCurrentBranchId() {
        return currentBranchId;
    }
}
