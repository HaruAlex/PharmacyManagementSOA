package security;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import play.libs.Json;
import play.mvc.Http;
import play.test.Helpers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SalesBranchSupportTest {
    @Test
    void selectedBranchMustBeAssignedAndBodyCannotOverrideIt() {
        Http.Request request = request("SP", List.of(2), "2");
        BranchContext context = SalesBranchSupport.context(request);

        assertEquals(2, context.requireBranchForWrite());
        BranchContext.BranchContextException exception = assertThrows(
                BranchContext.BranchContextException.class,
                () -> SalesBranchSupport.verifyBodyBranch(Json.newObject().put("branchId", 3), 2));
        assertEquals(Http.Status.FORBIDDEN, exception.status());
        assertEquals("BRANCH_FORBIDDEN", exception.code());
    }

    @Test
    void adminCanReadChainWideAndSelectAPathBranch() {
        BranchContext context = SalesBranchSupport.context(request("AD", List.of(1), null));

        assertNull(context.readScope());
        assertEquals(7, context.requirePathBranch(7));
    }

    @Test
    void salespersonMustSelectAnAssignedBranch() {
        BranchContext context = SalesBranchSupport.context(request("SP", List.of(2), null));

        BranchContext.BranchContextException exception = assertThrows(
                BranchContext.BranchContextException.class,
                context::readScope);
        assertEquals("BRANCH_REQUIRED", exception.code());
    }

    private Http.Request request(String role, List<Integer> branches, String selectedBranch) {
        Http.RequestBuilder builder = Helpers.fakeRequest("GET", "/api/v1/sales/invoices");
        if (selectedBranch != null) {
            builder.header("X-Branch-Id", selectedBranch);
        }
        return builder.build().addAttr(
                JwtIdentity.REQUEST_IDENTITY,
                new JwtIdentity(17, role, branches, null));
    }
}
