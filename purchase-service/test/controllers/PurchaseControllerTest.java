package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;
import org.junit.Before;
import org.junit.Test;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import repository.PurchaseRepository;
import security.JwtToken;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static play.test.Helpers.contentAsString;

public class PurchaseControllerTest {
    private static final String SECRET = "test-jwt-secret-with-at-least-32-characters";

    private FakePurchaseRepository repository;
    private PurchaseController controller;

    @Before
    public void setUp() {
        repository = new FakePurchaseRepository();
        Config config = ConfigFactory.parseString(
                "auth.jwt.secret = \"" + SECRET + "\"\n" +
                "purchase.price-warning-threshold-percent = 30");
        controller = new PurchaseController(repository, config);
    }

    @Test
    public void listDebtsReturnsSupplierRowsAndExactMoneyAmountsForWholeChain() throws Exception {
        repository.debtPage = new PurchaseRepository.Page<>(
                Arrays.asList(debt(7, null, "120000.10"), debt(8, null, "25000.25")),
                2, 1, 20);

        Result result = controller.listDebts(request("GET", "/api/v1/purchase/debts", adminToken(),
                null, null));

        assertEquals(200, result.status());
        JsonNode response = json(result);
        assertTrue(response.path("success").asBoolean());
        assertEquals(2, response.path("data").path("items").size());
        assertEquals(2, response.path("data").path("pagination").path("totalItems").asInt());
        assertEquals(7, response.path("data").path("items").get(0).path("supplierId").asInt());
        assertEquals(0, new BigDecimal("120000.10").compareTo(
                response.path("data").path("items").get(0).path("outstandingAmount").decimalValue()));
        assertNull(repository.branchId);
        assertNull(repository.supplierId);
    }

    @Test
    public void listDebtsPassesBranchSupplierDateStatusAndPaginationToRepository() throws Exception {
        repository.debtPage = new PurchaseRepository.Page<>(Collections.emptyList(), 0, 3, 5);
        String uri = "/api/v1/purchase/debts?supplierId=9&fromDate=2026-01-01&toDate=2026-01-31"
                + "&status=partially_paid&page=3&size=5";

        Result result = controller.listDebts(request("GET", uri, managerToken(2), "2", null));

        assertEquals(200, result.status());
        assertEquals(Integer.valueOf(2), repository.branchId);
        assertEquals(Integer.valueOf(9), repository.supplierId);
        assertEquals(LocalDate.parse("2026-01-01"), repository.from);
        assertEquals(LocalDate.parse("2026-01-31"), repository.to);
        assertEquals("PARTIALLY_PAID", repository.status);
        assertEquals(3, repository.page);
        assertEquals(5, repository.size);
    }

    @Test
    public void listDebtsRejectsInvalidStatusAndReversedDateRangeBeforeQuerying() throws Exception {
        Result invalidStatus = controller.listDebts(request("GET",
                "/api/v1/purchase/debts?status=OVERDUE", adminToken(), null, null));
        Result invalidRange = controller.listDebts(request("GET",
                "/api/v1/purchase/debts?fromDate=2026-02-01&toDate=2026-01-01", adminToken(), null, null));

        assertEquals(400, invalidStatus.status());
        assertEquals("INVALID_STATUS", json(invalidStatus).path("error").path("code").asText());
        assertEquals(400, invalidRange.status());
        assertEquals("INVALID_DATE_RANGE", json(invalidRange).path("error").path("code").asText());
        assertEquals(0, repository.listDebtsCalls);
    }

    @Test
    public void listDebtsReturnsServiceUnavailableWhenRepositoryFails() throws Exception {
        repository.failure = new SQLException("database unavailable");

        Result result = controller.listDebts(request("GET", "/api/v1/purchase/debts", adminToken(),
                null, null));

        assertEquals(503, result.status());
        assertEquals("PURCHASE_SERVICE_UNAVAILABLE", json(result).path("error").path("code").asText());
    }

    @Test
    public void getDebtReturnsNotFoundWhenSupplierHasNoApprovedActivity() throws Exception {
        repository.debts = Collections.emptyList();

        Result result = controller.getDebt(request("GET", "/api/v1/purchase/debts/12",
                managerToken(1), "1", null), 12);

        assertEquals(404, result.status());
        assertEquals("DEBT_NOT_FOUND", json(result).path("error").path("code").asText());
        assertEquals(12, repository.getDebtSupplierId);
        assertEquals(Integer.valueOf(1), repository.branchId);
    }

    @Test
    public void debtTransactionsForwardsSupplierBranchAndPage() throws Exception {
        Result result = controller.debtTransactions(request("GET",
                "/api/v1/purchase/debts/12/transactions?fromDate=2026-04-01&page=2&size=10",
                managerToken(2), "2", null), 12);

        assertEquals(200, result.status());
        assertEquals(1, repository.listDebtTransactionsCalls);
        assertEquals(12, repository.getDebtSupplierId);
        assertEquals(Integer.valueOf(2), repository.branchId);
        assertEquals(LocalDate.parse("2026-04-01"), repository.from);
        assertEquals(2, repository.page);
        assertEquals(10, repository.size);
    }

    @Test
    public void createPaymentUsesAuthenticatedUserAndReturnsCreatedPayment() throws Exception {
        repository.payment = payment("false");
        ObjectNode body = Json.newObject()
                .put("supplierId", 12)
                .put("branchId", 1)
                .put("amount", new BigDecimal("125.40"))
                .put("paymentMethod", "BANK_TRANSFER")
                .put("note", "monthly settlement");

        Result result = controller.createPayment(requestWithIdempotencyKey("/api/v1/purchase/payments",
                adminToken(), "1", body, "payment-key-001"));

        assertEquals(201, result.status());
        assertEquals(12, repository.paymentSupplierId);
        assertEquals(Integer.valueOf(1), repository.paymentBranchId);
        assertEquals(1, repository.paidBy);
        assertEquals(0, new BigDecimal("125.40").compareTo(repository.paymentAmount));
        assertEquals("BANK_TRANSFER", repository.paymentMethod);
        assertEquals("payment-key-001", repository.idempotencyKey);
        assertNotNull(repository.requestHash);
        assertFalse(repository.requestHash.isEmpty());
        assertEquals(0, new BigDecimal("125.40").compareTo(
                json(result).path("data").path("payment").path("amount").decimalValue()));
    }

    @Test
    public void createPaymentReturnsOkForAnIdempotentReplay() throws Exception {
        repository.payment = payment("true");
        ObjectNode body = Json.newObject()
                .put("supplierId", 12)
                .put("amount", new BigDecimal("10.00"))
                .put("paymentMethod", "CASH");

        Result result = controller.createPayment(requestWithIdempotencyKey("/api/v1/purchase/payments",
                adminToken(), null, body, "retry-001"));

        assertEquals(200, result.status());
        assertTrue(json(result).path("data").path("payment").path("replayed").asBoolean());
    }

    @Test
    public void createPaymentRejectsZeroNegativeAndMissingIdempotencyKey() throws Exception {
        ObjectNode zeroAmount = Json.newObject().put("supplierId", 12)
                .put("amount", BigDecimal.ZERO).put("paymentMethod", "CASH");
        ObjectNode negativeAmount = Json.newObject().put("supplierId", 12)
                .put("amount", new BigDecimal("-1.00")).put("paymentMethod", "CASH");
        ObjectNode validAmount = Json.newObject().put("supplierId", 12)
                .put("amount", new BigDecimal("1.00")).put("paymentMethod", "CASH");

        Result zero = controller.createPayment(requestWithIdempotencyKey("/api/v1/purchase/payments",
                adminToken(), null, zeroAmount, "zero"));
        Result negative = controller.createPayment(requestWithIdempotencyKey("/api/v1/purchase/payments",
                adminToken(), null, negativeAmount, "negative"));
        Result missingKey = controller.createPayment(request("POST", "/api/v1/purchase/payments",
                adminToken(), null, validAmount));

        assertEquals(400, zero.status());
        assertEquals("INVALID_AMOUNT", json(zero).path("error").path("code").asText());
        assertEquals(400, negative.status());
        assertEquals("INVALID_AMOUNT", json(negative).path("error").path("code").asText());
        assertEquals(400, missingKey.status());
        assertEquals("IDEMPOTENCY_KEY_REQUIRED", json(missingKey).path("error").path("code").asText());
        assertEquals(0, repository.createPaymentCalls);
    }

    @Test
    public void paymentListAndDetailsAreScopedToTheAuthorizedBranch() throws Exception {
        repository.paymentPage = new PurchaseRepository.Page<>(
                Collections.singletonList(payment("false")), 1, 1, 20);

        Result list = controller.listPayments(request("GET",
                "/api/v1/purchase/payments?supplierId=12&fromDate=2026-03-01",
                managerToken(2), "2", null));
        Result detail = controller.getPayment(request("GET", "/api/v1/purchase/payments/44",
                managerToken(2), "2", null), 44);

        assertEquals(403, list.status());
        assertEquals(403, detail.status());
        assertEquals(0, repository.listPaymentsCalls);
        assertEquals(0, repository.getPaymentCalls);
    }

    @Test
    public void adminCanListAndRetrievePaymentsWithRequestedBranchFilter() throws Exception {
        repository.paymentPage = new PurchaseRepository.Page<>(
                Collections.singletonList(payment("false")), 1, 1, 20);

        Result list = controller.listPayments(request("GET",
                "/api/v1/purchase/payments?supplierId=12&branchId=2",
                adminToken(), null, null));
        Result detail = controller.getPayment(request("GET", "/api/v1/purchase/payments/44?branchId=2",
                adminToken(), null, null), 44);

        assertEquals(200, list.status());
        assertEquals(200, detail.status());
        assertEquals(Integer.valueOf(2), repository.branchId);
        assertEquals(Integer.valueOf(12), repository.supplierId);
        assertEquals(44L, repository.paymentId);
    }

    @Test
    public void priceCheckUsesHistoricalReferenceAndExactThresholdComparison() throws Exception {
        repository.referenceCost = new BigDecimal("100.00");
        ObjectNode body = Json.newObject();
        body.putArray("items")
                .add(priceItem("LOT-ZERO", BigDecimal.ZERO))
                .add(priceItem("LOT-A", new BigDecimal("100.00")))
                .add(priceItem("LOT-B", new BigDecimal("130.01")));

        Result result = controller.checkPrices(request("POST", "/api/v1/purchase/receipts/price-check",
                managerToken(1), "1", body));

        assertEquals(200, result.status());
        JsonNode warnings = json(result).path("data").path("warnings");
        assertFalse(warnings.get(0).path("warning").asBoolean());
        assertEquals(0, new BigDecimal("-100.00").compareTo(
                warnings.get(0).path("changePercent").decimalValue()));
        assertFalse(warnings.get(1).path("warning").asBoolean());
        assertEquals("NORMAL", warnings.get(1).path("severity").asText());
        assertTrue(warnings.get(2).path("warning").asBoolean());
        assertEquals("WARNING", warnings.get(2).path("severity").asText());
        assertEquals(0, new BigDecimal("30.01").compareTo(warnings.get(2).path("changePercent").decimalValue()));
        assertEquals(3, repository.referenceCostCalls);
    }

    @Test
    public void priceCheckReportsNoHistoryAndUsesSupplierWhenAvailable() throws Exception {
        repository.referenceCost = null;
        ObjectNode body = Json.newObject().put("supplierId", 18);
        body.putArray("items").add(priceItem("LOT-NEW", new BigDecimal("20.00")));

        Result result = controller.checkPrices(request("POST", "/api/v1/purchase/receipts/price-check",
                managerToken(1), "1", body));

        assertEquals(200, result.status());
        JsonNode warning = json(result).path("data").path("warnings").get(0);
        assertTrue(warning.path("warning").asBoolean());
        assertEquals("NO_HISTORY", warning.path("severity").asText());
        assertFalse(warning.has("changePercent"));
        assertEquals(Integer.valueOf(18), repository.supplierId);
    }

    @Test
    public void priceCheckRejectsNegativeCostAndDuplicateLotsBeforeLookingUpHistory() throws Exception {
        ObjectNode negative = Json.newObject();
        negative.putArray("items").add(priceItem("LOT-A", new BigDecimal("-1.00")));
        ObjectNode duplicate = Json.newObject();
        duplicate.putArray("items")
                .add(priceItem("LOT-A", BigDecimal.ONE))
                .add(priceItem(" lot-a ", BigDecimal.ONE));

        Result invalidCost = controller.checkPrices(request("POST", "/api/v1/purchase/receipts/price-check",
                managerToken(1), "1", negative));
        Result repeatedLot = controller.checkPrices(request("POST", "/api/v1/purchase/receipts/price-check",
                managerToken(1), "1", duplicate));

        assertEquals(400, invalidCost.status());
        assertEquals("INVALID_LINE", json(invalidCost).path("error").path("code").asText());
        assertEquals(422, repeatedLot.status());
        assertEquals("DUPLICATE_LOT", json(repeatedLot).path("error").path("code").asText());
        assertEquals(1, repository.referenceCostCalls);
    }

    private static ObjectNode priceItem(String lot, BigDecimal cost) {
        return Json.newObject()
                .put("drugId", 101)
                .put("unitCostBase", cost)
                .put("quantityBase", new BigDecimal("2.00"))
                .put("lotNumber", lot)
                .put("expiryDate", LocalDate.now().plusDays(30).toString());
    }

    private static Map<String, Object> debt(int supplierId, Integer branchId, String outstanding) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("supplierId", supplierId);
        row.put("branchId", branchId);
        row.put("purchasedAmount", new BigDecimal(outstanding));
        row.put("returnedAmount", BigDecimal.ZERO);
        row.put("paidAmount", BigDecimal.ZERO);
        row.put("outstandingAmount", new BigDecimal(outstanding));
        row.put("status", "UNPAID");
        return row;
    }

    private static Map<String, Object> payment(String replayed) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("paymentId", 44L);
        value.put("supplierId", 12);
        value.put("branchId", 1);
        value.put("amount", new BigDecimal("125.40"));
        value.put("paymentMethod", "CASH");
        value.put("replayed", Boolean.parseBoolean(replayed));
        return value;
    }

    private static Http.Request request(String method, String uri, String token,
                                        String branch, JsonNode body) {
        return requestBuilder(method, uri, token, branch, body).build();
    }

    private static Http.Request requestWithIdempotencyKey(String uri, String token, String branch,
                                                          JsonNode body, String key) {
        return requestBuilder("POST", uri, token, branch, body)
                .header("Idempotency-Key", key)
                .build();
    }

    private static Http.RequestBuilder requestBuilder(String method, String uri, String token,
                                                      String branch, JsonNode body) {
        Http.RequestBuilder builder = new Http.RequestBuilder().method(method).uri(uri)
                .header("Authorization", "Bearer " + token);
        if (branch != null) builder.header("X-Branch-Id", branch);
        if (body != null) builder.bodyJson(body);
        return builder;
    }

    private static String adminToken() {
        return token("AD", new int[]{1, 2}, new String[0]);
    }

    private static String managerToken(int branchId) {
        return token("BM", new int[]{branchId}, new String[]{"PURCHASE_MANAGE"});
    }

    private static String token(String role, int[] branches, String[] permissions) {
        ObjectNode claims = Json.newObject().put("userId", 1).put("role", role);
        com.fasterxml.jackson.databind.node.ArrayNode branchClaims = claims.putArray("branchIds");
        for (int branch : branches) branchClaims.add(branch);
        com.fasterxml.jackson.databind.node.ArrayNode permissionClaims = claims.putArray("permissions");
        for (String permission : permissions) permissionClaims.add(permission);
        return JwtToken.issue(claims, SECRET, 3600);
    }

    private static JsonNode json(Result result) throws Exception {
        return Json.parse(contentAsString(result));
    }

    private static final class FakePurchaseRepository extends PurchaseRepository {
        private PurchaseRepository.Page<Map<String, Object>> debtPage =
                new PurchaseRepository.Page<>(Collections.emptyList(), 0, 1, 20);
        private PurchaseRepository.Page<Map<String, Object>> paymentPage =
                new PurchaseRepository.Page<>(Collections.emptyList(), 0, 1, 20);
        private List<Map<String, Object>> debts = new ArrayList<>();
        private Map<String, Object> payment = payment("false");
        private SQLException failure;
        private BigDecimal referenceCost = new BigDecimal("100.00");
        private int listDebtsCalls;
        private int createPaymentCalls;
        private int listDebtTransactionsCalls;
        private int listPaymentsCalls;
        private int getPaymentCalls;
        private int referenceCostCalls;
        private Integer supplierId;
        private Integer branchId;
        private LocalDate from;
        private LocalDate to;
        private String status;
        private int page;
        private int size;
        private int getDebtSupplierId;
        private int paymentSupplierId;
        private Integer paymentBranchId;
        private int paidBy;
        private BigDecimal paymentAmount;
        private String paymentMethod;
        private String idempotencyKey;
        private String requestHash;
        private long paymentId;

        private FakePurchaseRepository() {
            super(null);
        }

        @Override
        public Page<Map<String, Object>> listDebts(Integer supplierId, Integer branchId, LocalDate from,
                                                   LocalDate to, String status, int page, int size) throws SQLException {
            listDebtsCalls++;
            capture(supplierId, branchId, from, to, status, page, size);
            throwIfFailed();
            return debtPage;
        }

        @Override
        public List<Map<String, Object>> getDebt(int supplierId, Integer branchId, LocalDate from,
                                                 LocalDate to, String status) throws SQLException {
            getDebtSupplierId = supplierId;
            capture(null, branchId, from, to, status, 0, 0);
            throwIfFailed();
            return debts;
        }

        @Override
        public Page<Map<String, Object>> listDebtTransactions(int supplierId, Integer branchId,
                                                              LocalDate from, LocalDate to,
                                                              int page, int size) throws SQLException {
            listDebtTransactionsCalls++;
            getDebtSupplierId = supplierId;
            capture(supplierId, branchId, from, to, null, page, size);
            throwIfFailed();
            return new Page<>(Collections.emptyList(), 0, page, size);
        }

        @Override
        public Map<String, Object> createPayment(int supplierId, Integer branchId, int paidBy,
                                                 BigDecimal amount, String method, String note,
                                                 String idempotencyKey, String requestHash) throws Exception {
            createPaymentCalls++;
            paymentSupplierId = supplierId;
            paymentBranchId = branchId;
            this.paidBy = paidBy;
            paymentAmount = amount;
            paymentMethod = method;
            this.idempotencyKey = idempotencyKey;
            this.requestHash = requestHash;
            throwIfFailed();
            return payment;
        }

        @Override
        public Page<Map<String, Object>> listPayments(Integer supplierId, Integer branchId,
                                                      LocalDate from, LocalDate to,
                                                      int page, int size) throws SQLException {
            listPaymentsCalls++;
            capture(supplierId, branchId, from, to, null, page, size);
            throwIfFailed();
            return paymentPage;
        }

        @Override
        public Map<String, Object> getPayment(long paymentId, Integer branchId) throws SQLException {
            getPaymentCalls++;
            this.paymentId = paymentId;
            this.branchId = branchId;
            throwIfFailed();
            return payment;
        }

        @Override
        public BigDecimal referenceUnitCost(int drugId, Integer supplierId) throws SQLException {
            referenceCostCalls++;
            this.supplierId = supplierId;
            throwIfFailed();
            return referenceCost;
        }

        private void capture(Integer supplierId, Integer branchId, LocalDate from, LocalDate to,
                             String status, int page, int size) {
            this.supplierId = supplierId;
            this.branchId = branchId;
            this.from = from;
            this.to = to;
            this.status = status;
            this.page = page;
            this.size = size;
        }

        private void throwIfFailed() throws SQLException {
            if (failure != null) throw failure;
        }
    }
}
