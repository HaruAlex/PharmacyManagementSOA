package modules;

import clients.BranchLookupClient;
import clients.FakeBranchLookupClient;
import clients.HttpBranchLookupClient;
import com.typesafe.config.ConfigFactory;
import integration.consul.ServiceResolver;
import org.junit.jupiter.api.Test;
import play.Environment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthModuleTest {
    @Test
    void explicitConfigEnablesHttpCatalogLookupOutsideProduction() {
        Environment environment = mock(Environment.class);
        when(environment.isProd()).thenReturn(false);
        BranchLookupClient client = new AuthModule().provideBranchLookupClient(
                ConfigFactory.parseString(
                        "catalog.service.http-lookup-enabled=true\n"
                                + "catalog.service.name=\"catalog-service\"\n"
                                + "catalog.service.timeout-ms=5000\n"
                                + "catalog.service.activeBranchesPath=\"/api/v1/catalog/branches\""),
                mock(ServiceResolver.class),
                environment);

        assertThat(client).isInstanceOf(HttpBranchLookupClient.class);
    }

    @Test
    void developmentDefaultsToFakeCatalogLookup() {
        Environment environment = mock(Environment.class);
        when(environment.isProd()).thenReturn(false);
        BranchLookupClient client = new AuthModule().provideBranchLookupClient(
                ConfigFactory.parseString("catalog.service.http-lookup-enabled=false"),
                mock(ServiceResolver.class),
                environment);

        assertThat(client).isInstanceOf(FakeBranchLookupClient.class);
    }
}
