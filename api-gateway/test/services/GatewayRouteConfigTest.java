package services;

import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GatewayRouteConfigTest {
    @Test
    void routeForPathUsesLongestConfiguredPrefix() {
        GatewayRouteConfig routes = new GatewayRouteConfig(config());

        GatewayRouteConfig.Route route = routes.findRoute("/api/inventory/ledger/17").orElseThrow();

        assertThat(route.getServiceName()).isEqualTo("inventory-service");
        assertThat(route.getUpstreamPrefix()).isEqualTo("/api/v1/inventory/ledger");
    }

    @Test
    void publicAndRoleRulesMatchBothPathAndMethod() {
        GatewayRouteConfig routes = new GatewayRouteConfig(config());

        assertThat(routes.isPublic("/api/auth/login", "POST")).isTrue();
        assertThat(routes.isPublic("/api/auth/login", "GET")).isFalse();
        assertThat(routes.isPublic("/api/auth/login/extra", "POST")).isFalse();
        assertThat(routes.allowedRoles("/api/sales/invoices", "POST"))
                .contains(Set.of("AD", "SP"));
        assertThat(routes.allowedRoles("/api/sales/invoices", "OPTIONS")).isEmpty();
    }

    @Test
    void stubServiceProfileAddsRouteAndRoleWithoutGatewayCodeChanges() {
        Config stubConfig = ConfigFactory.load("application.stub.conf");
        GatewayRouteConfig routes = new GatewayRouteConfig(stubConfig);

        assertThat(routes.findRoute("/api/stub/probe"))
                .hasValueSatisfying(route -> assertThat(route.getServiceName()).isEqualTo("gateway-stub"));
        assertThat(routes.allowedRoles("/api/stub/probe", "GET"))
                .contains(Set.of("AD", "WH", "SP"));
    }

    @Test
    void catalogApiPrefixRoutesToCatalogAndKeepsLegacyAlias() {
        Config applicationConfig = ConfigFactory.load("application.conf");
        GatewayRouteConfig routes = new GatewayRouteConfig(applicationConfig);

        assertThat(routes.findRoute("/api/catalog/api/v1/catalog/drugs"))
                .hasValueSatisfying(route -> {
                    assertThat(route.getServiceName()).isEqualTo("catalog-service");
                    assertThat(route.getUpstreamPrefix()).isEmpty();
                });
        assertThat(routes.allowedRoles("/api/catalog/api/v1/catalog/drugs", "GET"))
                .contains(Set.of("AD", "WH", "SP"));
        assertThat(routes.allowedRoles("/api/catalog/api/v1/catalog/config", "GET"))
                .contains(Set.of("AD"));
        assertThat(routes.allowedRoles("/api/catalog/api/v1/catalog/prices", "PUT"))
                .contains(Set.of("AD"));
        assertThat(routes.findRoute("/api/sales/drugs"))
                .hasValueSatisfying(route -> assertThat(route.getServiceName()).isEqualTo("sales-service"));
        assertThat(routes.allowedRoles("/api/sales/drugs", "GET"))
                .contains(Set.of("AD", "SP"));
        assertThat(routes.findRoute("/catalog/api/v1/catalog/drugs"))
                .hasValueSatisfying(route -> assertThat(route.getServiceName()).isEqualTo("catalog-service"));

        assertThat(routes.findRoute("/api/inventory/stocktakes"))
                .hasValueSatisfying(route -> assertThat(route.getUpstreamPrefix())
                        .isEqualTo("/api/v1/inventory/stocktakes"));
        assertThat(routes.findRoute("/api/inventory/adjustments"))
                .hasValueSatisfying(route -> assertThat(route.getUpstreamPrefix())
                        .isEqualTo("/api/v1/inventory/adjustments"));
        assertThat(routes.findRoute("/api/inventory/alerts/low-stock"))
                .hasValueSatisfying(route -> assertThat(route.getUpstreamPrefix())
                        .isEqualTo("/api/v1/inventory/alerts/low-stock"));
        assertThat(routes.findRoute("/api/inventory/sales/deduct"))
                .hasValueSatisfying(route -> assertThat(route.getUpstreamPrefix())
                        .isEqualTo("/api/v1/inventory/sales/deduct"));
        assertThat(routes.findRoute("/api/inventory/sales/restore/9"))
                .hasValueSatisfying(route -> assertThat(route.getUpstreamPrefix())
                        .isEqualTo("/api/v1/inventory/sales/restore"));
        assertThat(routes.allowedRoles("/api/inventory/sales/deduct", "POST"))
                .contains(Set.of("AD", "SP"));
        assertThat(routes.findRoute("/api/reports/print"))
                .hasValueSatisfying(route -> assertThat(route.getUpstreamPrefix())
                        .isEqualTo("/api/v1/reports"));
        assertThat(routes.allowedRoles("/api/reports/print", "POST"))
                .contains(Set.of("AD", "WH", "SP"));
    }

    // BE-98 va BE-105: report routes phai dinh tuyen den report-service va cho phep cac role doc.
    @Test
    void reportRoutesMapToReportServiceAndRequireAuthorizedReadRole() {
        Config applicationConfig = ConfigFactory.load("application.conf");
        GatewayRouteConfig routes = new GatewayRouteConfig(applicationConfig);

        assertThat(routes.findRoute("/api/reports/drug-sales"))
                .hasValueSatisfying(route -> {
                    assertThat(route.getServiceName()).isEqualTo("report-service");
                    assertThat(route.getUpstreamPrefix()).isEqualTo("/api/v1/reports");
                });
        assertThat(routes.findRoute("/api/reports/prescription-journal"))
                .hasValueSatisfying(route -> assertThat(route.getServiceName()).isEqualTo("report-service"));
        assertThat(routes.allowedRoles("/api/reports/drug-sales", "GET"))
                .contains(Set.of("AD", "WH", "SP"));
    }

    @Test
    void reportPrefixRoutesToReportServiceAndAllowsConfiguredRoles() {
        Config applicationConfig = ConfigFactory.load("application.conf");
        GatewayRouteConfig routes = new GatewayRouteConfig(applicationConfig);

        assertThat(routes.findRoute("/api/reports/revenue"))
                .hasValueSatisfying(route -> {
                    assertThat(route.getServiceName()).isEqualTo("report-service");
                    assertThat(route.getUpstreamPrefix()).isEqualTo("/api/v1/reports");
                });
        assertThat(routes.allowedRoles("/api/reports/revenue", "GET"))
                .contains(Set.of("AD", "SP"));
    }

    @Test
    void reportProfitRouteIsRestrictedToAdministrators() {
        Config applicationConfig = ConfigFactory.load("application.conf");
        GatewayRouteConfig routes = new GatewayRouteConfig(applicationConfig);

        assertThat(routes.allowedRoles("/api/reports/profit", "GET"))
                .contains(Set.of("AD"));
    }

    @Test
    void crossBranchStockRouteMapsToInventoryV1Endpoint() {
        Config applicationConfig = ConfigFactory.load("application.conf");
        GatewayRouteConfig routes = new GatewayRouteConfig(applicationConfig);

        assertThat(routes.findRoute("/api/inventory/branches/4/stock"))
                .hasValueSatisfying(route -> {
                    assertThat(route.getServiceName()).isEqualTo("inventory-service");
                    assertThat(route.getUpstreamPrefix()).isEqualTo("/api/v1/inventory/branches");
                });
        assertThat(routes.allowedRoles("/api/inventory/branches/4/stock", "GET"))
                .contains(Set.of("AD", "WH", "SP"));
    }

    @Test
    void expiryAlertRouteMapsToInventoryV1Endpoint() {
        Config applicationConfig = ConfigFactory.load("application.conf");
        GatewayRouteConfig routes = new GatewayRouteConfig(applicationConfig);

        assertThat(routes.findRoute("/api/inventory/alerts/expiry/scan"))
                .hasValueSatisfying(route -> {
                    assertThat(route.getServiceName()).isEqualTo("inventory-service");
                    assertThat(route.getUpstreamPrefix()).isEqualTo("/api/v1/inventory/alerts/expiry");
                });
        assertThat(routes.allowedRoles("/api/inventory/alerts/expiry/scan", "POST"))
                .contains(Set.of("AD", "WH"));
        assertThat(routes.allowedRoles("/api/inventory/alerts/expiry", "GET"))
                .contains(Set.of("AD", "WH"));
    }

    @Test
    void disposalRouteMapsToInventoryV1Endpoint() {
        Config applicationConfig = ConfigFactory.load("application.conf");
        GatewayRouteConfig routes = new GatewayRouteConfig(applicationConfig);

        assertThat(routes.findRoute("/api/inventory/disposals/12"))
                .hasValueSatisfying(route -> {
                    assertThat(route.getServiceName()).isEqualTo("inventory-service");
                    assertThat(route.getUpstreamPrefix()).isEqualTo("/api/v1/inventory/disposals");
                });
        assertThat(routes.allowedRoles("/api/inventory/disposals", "POST"))
                .contains(Set.of("AD", "WH"));
        assertThat(routes.allowedRoles("/api/inventory/disposals", "GET"))
                .contains(Set.of("AD", "WH"));
    }

    @Test
    void drugLotManagementRouteMapsToInventoryAndRestrictsBlockChanges() {
        Config applicationConfig = ConfigFactory.load("application.conf");
        GatewayRouteConfig routes = new GatewayRouteConfig(applicationConfig);

        assertThat(routes.findRoute("/api/inventory/drug-lots/12/status"))
                .hasValueSatisfying(route -> {
                    assertThat(route.getServiceName()).isEqualTo("inventory-service");
                    assertThat(route.getUpstreamPrefix()).isEqualTo("/api/drug-lots");
                });
        assertThat(routes.allowedRoles("/api/inventory/drug-lots", "GET"))
                .contains(Set.of("AD", "WH"));
        assertThat(routes.allowedRoles("/api/inventory/drug-lots/12/status", "PATCH"))
                .contains(Set.of("AD", "WH"));
    }

    @Test
    void transferRequestApprovalAndReportRoutesHaveExpectedPolicies() {
        Config applicationConfig = ConfigFactory.load("application.conf");
        GatewayRouteConfig routes = new GatewayRouteConfig(applicationConfig);

        assertThat(routes.findRoute("/api/inventory/transfer-requests/12/approve"))
                .hasValueSatisfying(route -> {
                    assertThat(route.getServiceName()).isEqualTo("inventory-service");
                    assertThat(route.getUpstreamPrefix())
                            .isEqualTo("/api/v1/inventory/transfer-requests");
                });
        assertThat(routes.allowedRoles("/api/inventory/transfer-requests/12/approve", "POST"))
                .contains(Set.of("AD", "WH"));
        assertThat(routes.findRoute("/api/reports/branch-comparison"))
                .hasValueSatisfying(route -> assertThat(route.getServiceName()).isEqualTo("report-service"));
        assertThat(routes.allowedRoles("/api/reports/branch-comparison", "GET"))
                .contains(Set.of("AD"));
        assertThat(routes.allowedRoles("/api/reports/dashboard", "GET"))
                .contains(Set.of("AD", "WH", "SP"));
    }

    @Test
    void aiRoutesConfigureCustomTimeoutNoRetryAndRolePolicies() {
        Config applicationConfig = ConfigFactory.load("application.conf");
        GatewayRouteConfig routes = new GatewayRouteConfig(applicationConfig);

        GatewayRouteConfig.Route route = routes.findRoute("/api/ai/conversations/5/messages").orElseThrow();
        assertThat(route.getServiceName()).isEqualTo("ai-service");
        assertThat(route.getUpstreamPrefix()).isEqualTo("/api/v1/ai");
        assertThat(route.getTimeoutMillis()).contains(30000);
        assertThat(route.isRetryAllowed("POST")).isFalse();
        assertThat(route.isRetryAllowed("PUT")).isFalse();
        assertThat(route.isRetryAllowed("GET")).isTrue();
        assertThat(route.isPassthroughErrors()).isTrue();

        assertThat(routes.allowedRoles("/api/ai/knowledge/documents", "POST"))
                .contains(Set.of("AD"));
        assertThat(routes.allowedRoles("/api/ai/knowledge/documents/1", "DELETE"))
                .contains(Set.of("AD"));
        assertThat(routes.allowedRoles("/api/ai/conversations", "GET"))
                .contains(Set.of("AD", "WH", "SP"));
        assertThat(routes.allowedRoles("/api/ai/quick-prompts", "GET"))
                .contains(Set.of("AD", "WH", "SP"));
    }

    private Config config() {
        return ConfigFactory.parseString(
                "gateway.routes = ["
                        + "{ public-prefix=\"/api/inventory\", service-name=\"inventory-service\", upstream-prefix=\"/api/inventory\" },"
                        + "{ public-prefix=\"/api/inventory/ledger\", service-name=\"inventory-service\", upstream-prefix=\"/api/v1/inventory/ledger\" }"
                        + "]\n"
                        + "gateway.public-routes = [{path-prefix=\"/api/auth/login\", methods=[\"POST\"], exact=true}]\n"
                        + "gateway.role-rules = ["
                        + "{path-prefix=\"/api/inventory\", methods=[\"GET\"], roles=[\"AD\", \"WH\", \"SP\"]},"
                        + "{path-prefix=\"/api/sales\", methods=[\"POST\"], roles=[\"AD\", \"SP\"]}]");
    }
}