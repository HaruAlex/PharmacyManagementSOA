package security;

import org.junit.jupiter.api.Test;
import play.mvc.Http;
import play.test.Helpers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BranchContextTest {
    @Test
    void adminWithoutBranchHeaderReadsWholeChainEvenWhenTokenHasCurrentBranch() {
        JwtIdentity admin = new JwtIdentity(1, "AD", List.of(1, 2), 1);
        Http.RequestHeader request = Helpers.fakeRequest().build();

        assertThat(BranchContext.resolve(admin, request).readScope()).isNull();
    }

    @Test
    void adminWithBranchHeaderReadsOnlySelectedBranch() {
        JwtIdentity admin = new JwtIdentity(1, "AD", List.of(1, 2), 1);
        Http.RequestHeader request = Helpers.fakeRequest()
                .header("X-Branch-Id", "2")
                .build();

        assertThat(BranchContext.resolve(admin, request).readScope()).isEqualTo(2);
    }

    @Test
    void warehouseWithoutCurrentBranchOrHeaderIsRejectedAsBranchRequired() {
        JwtIdentity warehouse = new JwtIdentity(2, "WH", List.of(1), null);
        Http.RequestHeader request = Helpers.fakeRequest().build();

        assertThatThrownBy(() -> BranchContext.resolve(warehouse, request).readScope())
                .isInstanceOfSatisfying(BranchContext.BranchContextException.class, error ->
                        assertThat(error.code()).isEqualTo("BRANCH_REQUIRED"));
    }
}
