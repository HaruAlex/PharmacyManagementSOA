package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;
import org.junit.Before;
import org.junit.Test;
import play.libs.Json;
import play.libs.ws.WSResponse;
import play.mvc.Http;
import play.mvc.Result;
import repository.ReportRepository;
import security.JwtToken;
import services.PurchaseDebtClient;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static play.test.Helpers.contentAsString;

public class ReportControllerTest {
    private static final String SECRET = "test-jwt-secret-with-at-least-32-characters";

    private FakeReportRepository repository;
    private FakePurchaseDebtClient debtClient;
    private ReportController controller;

    @Before
    public void setUp() {
        repository = new FakeReportRepository();
        debtClient = new FakePurchaseDebtClient();
        Config config = ConfigFactory.parseString("auth.jwt.secret = \"" + SECRET + "\"");
        controller = new ReportController(repository, debtClient, config);
    }

    @Test
    public void purchaseReportReturnsSummaryDetailsAndPagination() throws Exception {
        repository.summary = Collections.singletonList(summary("supplier", "17", "1250.50", "8.00"));
        repository.details = new ReportRepository.Page<>(
                Collections.singletonList(detail(17, 2, "1250.50")), 1, 1, 20);

        Result result = controller.purchaseReport(request("GET", "/api/v1/reports/purchases",
                reportAdminToken(), null, null));

        assertEquals(200, result.status());
        JsonNode body = json(result);
        assertTrue(body.path("success").asBoolean());
        assertEquals("supplier", body.path("data").path("groupBy").asText());
        assertEquals("VND", body.path("data").path("currency").asText());
        assertEquals(0, new BigDecimal("1250.50").compareTo(
                body.path("data").path("summary").get(0).path("totalAmount").decimalValue()));
        assertEquals(17, body.path("data").path("details").path("items").get(0).path("supplierId").asInt());
        assertEquals(1, body.path("data").path("details").path("pagination").path("totalPages").asInt());
        assertEquals("supplier", repository.groupBy);
        assertNull(repository.supplierId);
        assertNull(repository.branchId);
    }

    @Test
    public void purchaseReportForwardsSupplierBranchDatesAndGroupBy() throws Exception {
        repository.summary = Collections.emptyList();
        repository.details = new ReportRepository.Page<>(Collections.emptyList(), 0, 2, 10);
        String uri = "/api/v1/reports/purchases?supplierId=17&branchId=2&fromDate=2026-01-01"
                + "&toDate=2026-01-31&groupBy=month&page=2&size=10";

        Result result = controller.purchaseReport(request("GET", uri, reportManagerToken(2), "2", null));

        assertEquals(200, result.status());
        assertEquals("month", repository.groupBy);
        assertEquals(Integer.valueOf(17), repository.supplierId);
        assertEquals(Integer.valueOf(2), repository.branchId);
        assertEquals(LocalDate.parse("2026-01-01"), repository.from);
        assertEquals(LocalDate.parse("2026-01-31"), repository.to);
        assertEquals(2, repository.page);
        assertEquals(10, repository.size);
    }

    @Test
    public void purchaseReportReturnsEmptyResultsForNoMatchingRows() throws Exception {
        repository.summary = Collections.emptyList();
        repository.details = new ReportRepository.Page<>(Collections.emptyList(), 0, 1, 20);

        Result result = controller.purchaseReport(request("GET", "/api/v1/reports/purchases?groupBy=day",
                reportAdminToken(), null, null));

        assertEquals(200, result.status());
        assertEquals(0, json(result).path("data").path("summary").size());
        assertEquals(0, json(result).path("data").path("details").path("pagination").path("totalItems").asInt());
        assertEquals(0, json(result).path("data").path("details").path("pagination").path("totalPages").asInt());
    }

    @Test
    public void purchaseReportRejectsInvalidGroupDateRangeAndUnauthorizedBranch() throws Exception {
        Result invalidGroup = controller.purchaseReport(request("GET",
                "/api/v1/reports/purchases?groupBy=invalid", reportAdminToken(), null, null));
        Result invalidRange = controller.purchaseReport(request("GET",
                "/api/v1/reports/purchases?fromDate=2026-02-01&toDate=2026-01-01",
                reportAdminToken(), null, null));
        Result forbiddenBranch = controller.purchaseReport(request("GET",
                "/api/v1/reports/purchases?branchId=3", reportManagerToken(2), "3", null));

        assertEquals(400, invalidGroup.status());
        assertEquals("INVALID_GROUP_BY", json(invalidGroup).path("error").path("code").asText());
        assertEquals(400, invalidRange.status());
        assertEquals("INVALID_DATE_RANGE", json(invalidRange).path("error").path("code").asText());
        assertEquals(403, forbiddenBranch.status());
        assertEquals("BRANCH_FORBIDDEN", json(forbiddenBranch).path("error").path("code").asText());
        assertEquals(0, repository.purchaseSummaryCalls);
    }

    @Test
    public void purchaseReportMapsRepositoryFailureToServiceUnavailable() throws Exception {
        repository.failure = new SQLException("database unavailable");

        Result result = controller.purchaseReport(request("GET", "/api/v1/reports/purchases",
                reportAdminToken(), null, null));

        assertEquals(503, result.status());
        assertEquals("REPORT_SERVICE_UNAVAILABLE", json(result).path("error").path("code").asText());
    }

    @Test
    public void supplierDebtReportReturnsPurchasePayloadWithoutRecalculatingIt() throws Exception {
        JsonNode purchasePayload = Json.parse("{\"success\":true,\"data\":{\"items\":["
                + "{\"supplierId\":17,\"purchasedAmount\":1000.00,\"paidAmount\":250.00,"
                + "\"outstandingAmount\":750.00}]}}");
        debtClient.response = response(200, purchasePayload.toString());

        Http.Request reportRequest = request("GET",
                "/api/v1/reports/supplier-debts?supplierId=17&branchId=2&fromDate=2026-01-01",
                reportAdminToken(), "2", null);
        Result result = controller.supplierDebtReport(reportRequest).toCompletableFuture().get();

        JsonNode body = json(result);
        assertEquals(200, result.status());
        assertEquals("purchase-service", body.path("source").asText());
        assertEquals(purchasePayload.path("data"), body.path("data"));
        assertEquals(1, debtClient.calls);
        assertEquals(reportRequest.uri(), debtClient.receivedRequest.uri());
        assertEquals("2", debtClient.receivedRequest.header("X-Branch-Id").orElse(null));
    }

    @Test
    public void supplierDebtReportPassesThroughPurchaseServiceErrors() throws Exception {
        debtClient.response = response(404, "{\"success\":false,\"error\":{\"code\":\"DEBT_NOT_FOUND\"}}");

        Result result = controller.supplierDebtReport(request("GET", "/api/v1/reports/supplier-debts",
                reportAdminToken(), null, null)).toCompletableFuture().get();

        assertEquals(404, result.status());
        assertEquals("DEBT_NOT_FOUND", json(result).path("error").path("code").asText());
    }

    @Test
    public void supplierDebtReportRejectsMalformedPurchaseResponses() throws Exception {
        debtClient.response = response(200, "not-json");

        Result malformedJson = controller.supplierDebtReport(request("GET", "/api/v1/reports/supplier-debts",
                reportAdminToken(), null, null)).toCompletableFuture().get();
        debtClient.response = response(200, "{\"success\":false,\"data\":[]}");
        Result invalidShape = controller.supplierDebtReport(request("GET", "/api/v1/reports/supplier-debts",
                reportAdminToken(), null, null)).toCompletableFuture().get();

        assertEquals(502, malformedJson.status());
        assertEquals("INVALID_PURCHASE_RESPONSE", json(malformedJson).path("error").path("code").asText());
        assertEquals(502, invalidShape.status());
        assertEquals("INVALID_PURCHASE_RESPONSE", json(invalidShape).path("error").path("code").asText());
    }

    @Test
    public void supplierDebtReportReturnsUnavailableWhenPurchaseClientFails() throws Exception {
        debtClient.failure = new IllegalStateException("purchase-service missing from Consul");

        Result result = controller.supplierDebtReport(request("GET", "/api/v1/reports/supplier-debts",
                reportAdminToken(), null, null)).toCompletableFuture().get();

        assertEquals(503, result.status());
        assertEquals("PURCHASE_REPORT_UNAVAILABLE", json(result).path("error").path("code").asText());
    }

    @Test
    public void supplierDebtReportDoesNotCallPurchaseForUnauthorizedBranch() throws Exception {
        Result result = controller.supplierDebtReport(request("GET",
                "/api/v1/reports/supplier-debts?branchId=3",
                reportManagerToken(2), "3", null)).toCompletableFuture().get();

        assertEquals(403, result.status());
        assertEquals(0, debtClient.calls);
    }

    private static Map<String, Object> summary(String groupBy, String key, String amount, String quantity) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("groupBy", groupBy);
        row.put("key", key);
        row.put("receiptCount", 2);
        row.put("totalAmount", new BigDecimal(amount));
        row.put("totalQuantityBase", new BigDecimal(quantity));
        return row;
    }

    private static Map<String, Object> detail(int supplierId, int branchId, String amount) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("purchaseReceiptId", 30L);
        row.put("receiptCode", "PN-00030");
        row.put("supplierId", supplierId);
        row.put("branchId", branchId);
        row.put("receiptDate", "2026-01-15T00:00:00Z");
        row.put("receiptTotalAmount", new BigDecimal(amount));
        row.put("purchaseReceiptDetailId", 301L);
        row.put("drugId", 90);
        row.put("lotNumber", "LOT-90");
        row.put("expiryDate", "2027-01-15");
        row.put("manufactureDate", "2025-12-01");
        row.put("quantityBase", new BigDecimal("8.00"));
        row.put("unitCostBase", new BigDecimal("156.3125"));
        row.put("lineAmount", new BigDecimal(amount));
        return row;
    }

    private static WSResponse response(int status, String body) {
        return (WSResponse) Proxy.newProxyInstance(
                WSResponse.class.getClassLoader(),
                new Class<?>[]{WSResponse.class},
                (proxy, method, args) -> {
                    if ("getStatus".equals(method.getName())) return status;
                    if ("getBody".equals(method.getName())) return body;
                    if ("toString".equals(method.getName())) return "WSResponse(" + status + ")";
                    if (method.getReturnType() == boolean.class) return false;
                    if (method.getReturnType() == int.class) return 0;
                    if (method.getReturnType() == long.class) return 0L;
                    return null;
                });
    }

    private static Http.Request request(String method, String uri, String token,
                                        String branch, JsonNode body) {
        Http.RequestBuilder builder = new Http.RequestBuilder().method(method).uri(uri)
                .header("Authorization", "Bearer " + token);
        if (branch != null) builder.header("X-Branch-Id", branch);
        if (body != null) builder.bodyJson(body);
        return builder.build();
    }

    private static String reportAdminToken() {
        return token("AD", new int[]{1, 2}, new String[0]);
    }

    private static String reportManagerToken(int branchId) {
        return token("BM", new int[]{branchId}, new String[]{"REPORT_VIEW"});
    }

    private static String token(String role, int[] branches, String[] permissions) {
        ObjectNode claims = Json.newObject().put("userId", 5).put("role", role);
        com.fasterxml.jackson.databind.node.ArrayNode branchClaims = claims.putArray("branchIds");
        for (int branch : branches) branchClaims.add(branch);
        com.fasterxml.jackson.databind.node.ArrayNode permissionClaims = claims.putArray("permissions");
        for (String permission : permissions) permissionClaims.add(permission);
        return JwtToken.issue(claims, SECRET, 3600);
    }

    private static JsonNode json(Result result) throws Exception {
        return Json.parse(contentAsString(result));
    }

    private static final class FakeReportRepository extends ReportRepository {
        private List<Map<String, Object>> summary = Collections.emptyList();
        private ReportRepository.Page<Map<String, Object>> details =
                new ReportRepository.Page<>(Collections.emptyList(), 0, 1, 20);
        private SQLException failure;
        private int purchaseSummaryCalls;
        private String groupBy;
        private Integer supplierId;
        private Integer branchId;
        private LocalDate from;
        private LocalDate to;
        private int page;
        private int size;

        private FakeReportRepository() {
            super(null);
        }

        @Override
        public List<Map<String, Object>> purchaseSummary(String groupBy, Integer supplierId,
                                                         Integer branchId, LocalDate from, LocalDate to)
                throws SQLException {
            purchaseSummaryCalls++;
            this.groupBy = groupBy;
            this.supplierId = supplierId;
            this.branchId = branchId;
            this.from = from;
            this.to = to;
            throwIfFailed();
            return summary;
        }

        @Override
        public Page<Map<String, Object>> purchaseDetails(Integer supplierId, Integer branchId,
                                                        LocalDate from, LocalDate to, int page, int size)
                throws SQLException {
            this.supplierId = supplierId;
            this.branchId = branchId;
            this.from = from;
            this.to = to;
            this.page = page;
            this.size = size;
            throwIfFailed();
            return details;
        }

        private void throwIfFailed() throws SQLException {
            if (failure != null) throw failure;
        }
    }

    private static final class FakePurchaseDebtClient extends PurchaseDebtClient {
        private WSResponse response;
        private Throwable failure;
        private int calls;
        private Http.Request receivedRequest;

        private FakePurchaseDebtClient() {
            super(null, null);
        }

        @Override
        public CompletionStage<WSResponse> getDebts(Http.Request request) {
            calls++;
            receivedRequest = request;
            if (failure != null) {
                CompletableFuture<WSResponse> failed = new CompletableFuture<>();
                failed.completeExceptionally(failure);
                return failed;
            }
            return CompletableFuture.completedFuture(response);
        }
    }
}
