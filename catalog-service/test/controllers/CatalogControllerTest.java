package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import integration.audit.AuditLogClient;
import models.Branch;
import models.Customer;
import models.Drug;
import models.DrugGroup;
import models.Manufacturer;
import models.Unit;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Test;
import play.libs.Files.TemporaryFile;
import play.libs.Files.TemporaryFileCreator;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import repositories.BranchRepository;
import repositories.CatalogTestSupport;
import repositories.CustomerRepository;
import repositories.DrugGroupRepository;
import repositories.DrugRepository;
import repositories.ManufacturerRepository;
import repositories.UnitRepository;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static play.mvc.Http.Status.BAD_REQUEST;
import static play.mvc.Http.Status.CONFLICT;
import static play.mvc.Http.Status.CREATED;
import static play.mvc.Http.Status.OK;
import static play.test.Helpers.GET;
import static play.test.Helpers.POST;
import static play.test.Helpers.PUT;
import static play.test.Helpers.contentAsString;
import static play.test.Helpers.route;

/** Kiểm thử ánh xạ tuyến đường tới mã HTTP, cấu trúc JSON và điểm cuối API. */
public class CatalogControllerTest extends CatalogTestSupport {
    private static final String JWT_SECRET = "test-jwt-secret-at-least-32-bytes-long";

    @Test
    public void internalLoyaltyEarnRequiresServiceCredentialAndIsIdempotent() {
        Customer customer = new Customer();
        customer.setCode("LOYALTY-API-1");
        customer.setName("Loyalty API Customer");
        customer.setPhone("09123456781");
        customer.setLoyaltyPoints(0);
        customer = app.injector().instanceOf(CustomerRepository.class).create(customer);

        Result unauthorized = route(app, new Http.RequestBuilder()
                .method(POST)
                .uri("/internal/loyalty/earn")
                .bodyJson(Json.parse("{\"customerId\":" + customer.getId()
                        + ",\"invoiceId\":90001,\"amountPaid\":1000,\"currency\":\"VND\"}")));
        assertEquals(play.mvc.Http.Status.UNAUTHORIZED, unauthorized.status());

        Http.RequestBuilder validRequest = new Http.RequestBuilder()
                .method(POST)
                .uri("/internal/loyalty/earn")
                .header("Authorization", "Bearer test-sales-catalog-loyalty-token")
                .bodyJson(Json.parse("{\"customerId\":" + customer.getId()
                        + ",\"invoiceId\":90001,\"amountPaid\":1000,\"currency\":\"VND\"}"));
        Result first = route(app, validRequest);
        Result retry = route(app, validRequest);

        assertEquals(OK, first.status());
        assertEquals(OK, retry.status());
        assertEquals(1, responseJson(first).get("pointsEarned").asInt());
        assertTrue(responseJson(retry).get("replayed").asBoolean());
        assertEquals(1, app.injector().instanceOf(CustomerRepository.class)
                .findById(customer.getId()).orElseThrow().getLoyaltyPoints().intValue());
    }

    @Test
    public void internalLoyaltyReversePersistsARefundAdjustment() {
        Customer customer = new Customer();
        customer.setCode("LOYALTY-API-REVERSAL");
        customer.setName("Loyalty Reversal Customer");
        customer.setPhone("09123456783");
        customer.setLoyaltyPoints(0);
        customer = app.injector().instanceOf(CustomerRepository.class).create(customer);
        app.injector().instanceOf(repositories.LoyaltyPointsRepository.class)
                .earn(customer.getId(), 90001, java.math.BigDecimal.valueOf(25999));

        Result result = route(app, new Http.RequestBuilder()
                .method(POST)
                .uri("/internal/loyalty/reverse")
                .header("Authorization", "Bearer test-sales-catalog-loyalty-token")
                .bodyJson(Json.parse("{\"customerId\":" + customer.getId()
                        + ",\"invoiceId\":90001,\"eventId\":\"R:90001:1\",\"eventType\":\"RETURN\","
                        + "\"refundAmount\":1000,\"currency\":\"VND\"}")));

        assertEquals(OK, result.status());
        assertEquals(-1, responseJson(result).get("pointsDelta").asInt());
        assertEquals(24, app.injector().instanceOf(CustomerRepository.class)
                .findById(customer.getId()).orElseThrow().getLoyaltyPoints().intValue());
    }

    @Test
    public void customerUpdateCannotWriteLedgerManagedLoyaltyPoints() {
        Customer customer = new Customer();
        customer.setCode("LOYALTY-API-2");
        customer.setName("Protected Balance");
        customer.setPhone("09123456782");
        customer.setLoyaltyPoints(0);
        customer = app.injector().instanceOf(CustomerRepository.class).create(customer);

        Result result = route(app, authenticatedRequest()
                .method(PUT)
                .uri("/api/v1/catalog/customers/" + customer.getId())
                .bodyJson(Json.parse("{\"name\":\"Protected Balance\",\"loyaltyPoints\":900}")));

        assertEquals(CONFLICT, result.status());
        assertEquals(0, app.injector().instanceOf(CustomerRepository.class)
                .findById(customer.getId()).orElseThrow().getLoyaltyPoints().intValue());
    }

    @Test
    public void branchCreateAndStatusRoutesWork() {
        Result created = route(app, authenticatedRequest()
                .method(POST)
                .uri("/api/v1/catalog/branches")
                .bodyJson(Json.parse("{\"code\":\"CN901\",\"name\":\"Test\",\"type\":\"STORE\"}")));
        assertEquals(CREATED, created.status());
        long id = responseJson(created).get("id").asLong();

        Result changed = route(app, authenticatedRequest()
                .method("PATCH")
                .uri("/api/v1/catalog/branches/" + id + "/status")
                .bodyJson(Json.parse("{\"status\":\"INACTIVE\"}")));
        assertEquals(OK, changed.status());
        assertEquals("INACTIVE", responseJson(changed).get("status").asText());
    }

    @Test
    public void branchReadsUseSelectedScopeAndTransferTargetsExposeOnlyMinimalFields() {
        long branchA = createBranch("CN911", "Branch A");
        long branchB = createBranch("CN912", "Branch B");

        Result adminAll = route(app, authenticatedRequest("AD", List.of(1, 2), null)
                .method(GET)
                .uri("/api/v1/catalog/branches"));
        assertEquals(OK, adminAll.status());
        assertEquals(2, responseJson(adminAll).get("total").asInt());

        Result adminSelected = route(app, authenticatedRequest("AD", List.of(1, 2), null)
                .header("X-Branch-Id", Long.toString(branchA))
                .method(GET)
                .uri("/api/v1/catalog/branches"));
        assertEquals(OK, adminSelected.status());
        assertEquals(1, responseJson(adminSelected).get("total").asInt());
        assertEquals(branchA, responseJson(adminSelected).get("items").get(0).get("id").asLong());

        Result whSelected = route(app, authenticatedRequest("WH", List.of((int) branchA), null)
                .header("X-Branch-Id", Long.toString(branchA))
                .method(GET)
                .uri("/api/v1/catalog/branches"));
        assertEquals(OK, whSelected.status());
        assertEquals(1, responseJson(whSelected).get("total").asInt());

        Result whBranchB = route(app, authenticatedRequest("WH", List.of((int) branchA), null)
                .header("X-Branch-Id", Long.toString(branchA))
                .method(GET)
                .uri("/api/v1/catalog/branches/" + branchB));
        assertEquals(play.mvc.Http.Status.FORBIDDEN, whBranchB.status());
        assertEquals("BRANCH_FORBIDDEN", responseJson(whBranchB).get("code").asText());

        Result targets = route(app, authenticatedRequest("WH", List.of((int) branchA), null)
                .header("X-Branch-Id", Long.toString(branchA))
                .method(GET)
                .uri("/api/v1/catalog/branches/transfer-targets"));
        assertEquals(OK, targets.status());
        JsonNode target = responseJson(targets).get("items").get(0);
        assertEquals(branchB, target.get("id").asLong());
        assertEquals("Branch B", target.get("name").asText());
        assertEquals("ACTIVE", target.get("status").asText());
        assertTrue(target.size() == 3);

        app.injector().instanceOf(BranchRepository.class).setActive(branchB, false);
        Result afterDeactivation = route(app, authenticatedRequest("WH", List.of((int) branchA), null)
                .header("X-Branch-Id", Long.toString(branchA))
                .method(GET)
                .uri("/api/v1/catalog/branches/transfer-targets"));
        assertEquals(0, responseJson(afterDeactivation).get("total").asInt());
    }

    @Test
    public void serviceRejectsBranchHeaderNotPresentInJwt() {
        Result result = route(app, authenticatedRequest("WH", List.of(1), null)
                .header("X-Branch-Id", "2")
                .method(GET)
                .uri("/api/v1/catalog/branches"));
        assertEquals(play.mvc.Http.Status.FORBIDDEN, result.status());
        assertEquals("BRANCH_FORBIDDEN", responseJson(result).get("code").asText());
    }

    @Test
    public void warehouseRequiresSelectedBranchForBranchDirectoryReads() {
        Result result = route(app, authenticatedRequest("WH", List.of(1), null)
                .method(GET)
                .uri("/api/v1/catalog/branches"));
        assertEquals(play.mvc.Http.Status.FORBIDDEN, result.status());
        assertEquals("BRANCH_REQUIRED", responseJson(result).get("code").asText());
    }

    @Test
    public void drugSearchRoutesSupportIngredientAndBarcodeLookup() {
        DrugGroup group = new DrugGroup();
        group.setCode("GRP-901");
        group.setName("Pain relief");
        long groupId = app.injector().instanceOf(DrugGroupRepository.class).create(group).getId();
        Manufacturer manufacturer = new Manufacturer();
        manufacturer.setName("Example Pharma");
        long manufacturerId = app.injector().instanceOf(ManufacturerRepository.class).create(manufacturer).getId();
        Unit unit = new Unit();
        unit.setCode("TAB");
        unit.setName("Tablet");
        long unitId = app.injector().instanceOf(UnitRepository.class).create(unit).getId();

        Drug drug = new Drug();
        drug.setCode("D-901");
        drug.setName("Pain tablet");
        drug.setActiveIngredient("Acetaminophen");
        drug.setBarcode("89300901");
        drug.setGroupId(groupId);
        drug.setManufacturerId(manufacturerId);
        drug.setPrimaryUnitId(unitId);
        app.injector().instanceOf(DrugRepository.class).create(drug);

        Result search = route(app, authenticatedRequest()
                .method(GET)
                .uri("/api/v1/catalog/drugs?q=Acetaminophen"));
        assertEquals(OK, search.status());
        assertEquals(1, responseJson(search).get("total").asInt());

        Result barcode = route(app, authenticatedRequest()
                .method(GET)
                .uri("/api/v1/catalog/drugs/by-barcode/89300901"));
        assertEquals(OK, barcode.status());
        assertEquals("D-901", responseJson(barcode).get("code").asText());
    }

    @Test
    public void drugImageUrlCrudAcceptsHttpsAndSafeRelativePaths() {
        long[] references = createDrugReferences("IMAGE-CRUD");
        ObjectNode body = drugBody("D-IMAGE-CRUD", references);
        body.put("imageUrl", "https://cdn.example.test/drugs/tablet.png");

        Result created = route(app, authenticatedRequest()
                .method(POST)
                .uri("/api/v1/catalog/drugs")
                .bodyJson(body));
        assertEquals(CREATED, created.status());
        long drugId = responseJson(created).get("id").asLong();
        assertEquals("https://cdn.example.test/drugs/tablet.png",
                responseJson(created).get("imageUrl").asText());

        Result unchanged = route(app, authenticatedRequest()
                .method(PUT)
                .uri("/api/v1/catalog/drugs/" + drugId)
                .bodyJson(Json.newObject().put("description", "Updated description")));
        assertEquals(OK, unchanged.status());
        assertEquals("https://cdn.example.test/drugs/tablet.png",
                responseJson(unchanged).get("imageUrl").asText());

        Result updated = route(app, authenticatedRequest()
                .method(PUT)
                .uri("/api/v1/catalog/drugs/" + drugId)
                .bodyJson(Json.newObject().put("imageUrl", "/assets/drugs/tablet-local.png")));
        assertEquals(OK, updated.status());
        assertEquals("/assets/drugs/tablet-local.png", responseJson(updated).get("imageUrl").asText());

        Result cleared = route(app, authenticatedRequest()
                .method(PUT)
                .uri("/api/v1/catalog/drugs/" + drugId)
                .bodyJson(Json.newObject().putNull("imageUrl")));
        assertEquals(OK, cleared.status());
        assertTrue(app.injector().instanceOf(DrugRepository.class)
                .findById(drugId).orElseThrow().getImageUrl() == null);
    }

    @Test
    public void drugCreateRejectsUnsafeImageUrls() {
        long[] references = createDrugReferences("IMAGE-INVALID");
        String[] invalidImageUrls = {
                "http://cdn.example.test/drugs/tablet.png",
                "//cdn.example.test/drugs/tablet.png",
                "/../private/tablet.png",
                "/assets/%2e%2e/private.png",
                "javascript:alert(1)",
                "https:///missing-host.png",
                "/" + "a".repeat(2048)
        };

        for (int i = 0; i < invalidImageUrls.length; i++) {
            ObjectNode body = drugBody("D-IMAGE-INVALID-" + i, references);
            body.put("imageUrl", invalidImageUrls[i]);
            Result result = route(app, authenticatedRequest()
                    .method(POST)
                    .uri("/api/v1/catalog/drugs")
                    .bodyJson(body));
            assertEquals("Expected image URL to be rejected: " + invalidImageUrls[i],
                    BAD_REQUEST, result.status());
        }
    }

    @Test
    public void drugCreateRejectsMissingRequiredForeignKeys() {
        Result result = route(app, authenticatedRequest()
                .method(POST)
                .uri("/api/v1/catalog/drugs")
                .bodyJson(Json.parse("{\"code\":\"D-902\",\"name\":\"Incomplete\"}")));
        assertEquals(BAD_REQUEST, result.status());
        JsonNode response = responseJson(result);
        assertTrue(response.get("message").asText().contains("groupId"));
    }

    @Test
    public void drugUnitConversionsCanBeReplacedAndReturnedInDrugDetails() {
        DrugGroup group = new DrugGroup();
        group.setCode("GRP-902");
        group.setName("Test group");
        long groupId = app.injector().instanceOf(DrugGroupRepository.class).create(group).getId();
        Manufacturer manufacturer = new Manufacturer();
        manufacturer.setName("Test manufacturer");
        long manufacturerId = app.injector().instanceOf(ManufacturerRepository.class).create(manufacturer).getId();
        Unit base = new Unit();
        base.setCode("TAB");
        base.setName("Tablet");
        long baseId = app.injector().instanceOf(UnitRepository.class).create(base).getId();
        Unit box = new Unit();
        box.setCode("BOX");
        box.setName("Box");
        long boxId = app.injector().instanceOf(UnitRepository.class).create(box).getId();

        Drug drug = new Drug();
        drug.setCode("D-903");
        drug.setName("Test medicine");
        drug.setGroupId(groupId);
        drug.setManufacturerId(manufacturerId);
        drug.setPrimaryUnitId(baseId);
        long drugId = app.injector().instanceOf(DrugRepository.class).create(drug).getId();

        Result configured = route(app, authenticatedRequest()
                .method(PUT)
                .uri("/api/v1/catalog/drugs/" + drugId + "/units")
                .bodyJson(Json.parse("{\"units\":[{\"unitId\":" + boxId +
                        ",\"conversionToBase\":10,\"salePrice\":25.50,\"isSaleUnit\":true,\"isDefault\":true}]}")));
        assertEquals(OK, configured.status());
        assertEquals(1, responseJson(configured).get("units").size());
        verify(app.injector().instanceOf(AuditLogClient.class)).record(
                any(Http.RequestHeader.class),
                eq("DRUG_SALE_PRICE_UPDATED"),
                eq("Drug"),
                eq(drugId),
                anyString());

        Result detail = route(app, authenticatedRequest()
                .method(GET)
                .uri("/api/v1/catalog/drugs/" + drugId));
        assertEquals(OK, detail.status());
        assertEquals(25.50, responseJson(detail).get("units").get(0).get("salePrice").asDouble(), 0.001);

        Result invalid = route(app, authenticatedRequest()
                .method(PUT)
                .uri("/api/v1/catalog/drugs/" + drugId + "/units")
                .bodyJson(Json.parse("{\"units\":[{\"unitId\":" + boxId + ",\"conversionToBase\":0}]}")));
        assertEquals(BAD_REQUEST, invalid.status());
        assertEquals(1, responseJson(route(app, authenticatedRequest()
                .method(GET)
                .uri("/api/v1/catalog/drugs/" + drugId))).get("units").size());
    }

    @Test
    public void warehouseCannotUpdateDrugSalePriceDirectly() {
        Result result = route(app, authenticatedRequest("WH", List.of(1), null)
                .method(PUT)
                .uri("/api/v1/catalog/drugs/999/units")
                .bodyJson(Json.parse("{\"units\":[]}")));

        assertEquals(play.mvc.Http.Status.FORBIDDEN, result.status());
        assertEquals("FORBIDDEN", responseJson(result).get("code").asText());
    }

    @Test
    public void customerCreateGeneratesCodeAndRejectsDuplicatePhone() {
        Result first = route(app, authenticatedRequest()
                .method(POST)
                .uri("/api/v1/catalog/customers")
                .bodyJson(Json.parse("{\"name\":\"Nguyen An\",\"phone\":\"0900000199\",\"allergies\":\"Penicillin\"}")));
        assertEquals(CREATED, first.status());
        assertTrue(responseJson(first).get("code").asText().startsWith("KH"));
        assertEquals("Penicillin", responseJson(first).get("allergies").asText());

        Result duplicate = route(app, authenticatedRequest()
                .method(POST)
                .uri("/api/v1/catalog/customers")
                .bodyJson(Json.parse("{\"name\":\"Another customer\",\"phone\":\"0900000199\"}")));
        assertEquals(CONFLICT, duplicate.status());
    }

    @Test
    public void customerSearchRejectsInvalidPageRatherThanReturningServerError() {
        Result result = route(app, authenticatedRequest()
                .method(GET)
                .uri("/api/v1/catalog/customers?page=zero"));
        assertEquals(BAD_REQUEST, result.status());
    }

    @Test
    public void priceHistoryUsesBranchOverrideOnlyAfterItsEffectiveDate() {
        long branchId = createBranch("PRC1", "Pricing branch");
        long[] drug = createDrugForPricing("PRC1");
        LocalDate today = LocalDate.now();
        LocalDate globalFrom = today.minusDays(10);
        LocalDate branchFrom = today.plusDays(2);

        Result defaultPrice = route(app, authenticatedRequest()
                .method("PUT")
                .uri("/api/v1/catalog/prices")
                .bodyJson(Json.parse("{\"drugId\":" + drug[0] + ",\"unitId\":" + drug[1]
                        + ",\"salePrice\":12.50,\"effectiveFrom\":\"" + globalFrom + "\"}")));
        assertEquals(OK, defaultPrice.status());

        Result branchPrice = route(app, authenticatedRequest()
                .method("PUT")
                .uri("/api/v1/catalog/prices")
                .bodyJson(Json.parse("{\"branchId\":" + branchId + ",\"drugId\":" + drug[0]
                        + ",\"unitId\":" + drug[1] + ",\"salePrice\":15.75,"
                        + "\"effectiveFrom\":\"" + branchFrom + "\"}")));
        assertEquals(OK, branchPrice.status());

        Result beforeOverride = route(app, authenticatedRequest()
                .method(GET)
                .uri("/api/v1/catalog/prices?drugId=" + drug[0] + "&branchId=" + branchId
                        + "&effectiveOn=" + today));
        JsonNode beforeItem = basePrice(responseJson(beforeOverride));
        assertEquals(OK, beforeOverride.status());
        assertEquals(12.50, beforeItem.get("effectivePrice").asDouble(), 0.001);
        assertEquals("CHAIN", beforeItem.get("priceSource").asText());

        Result afterOverride = route(app, authenticatedRequest()
                .method(GET)
                .uri("/api/v1/catalog/prices?drugId=" + drug[0] + "&branchId=" + branchId
                        + "&effectiveOn=" + branchFrom));
        JsonNode afterItem = basePrice(responseJson(afterOverride));
        assertEquals(OK, afterOverride.status());
        assertEquals(15.75, afterItem.get("effectivePrice").asDouble(), 0.001);
        assertEquals(12.50, afterItem.get("defaultPrice").asDouble(), 0.001);
        assertEquals("BRANCH", afterItem.get("priceSource").asText());
    }

    @Test
    public void minimumStockCanBeSetPerBranchAndRejectsNegativeValues() {
        long branchId = createBranch("MIN1", "Minimum stock branch");
        long[] drug = createDrugForPricing("MIN1");

        Result saved = route(app, authenticatedRequest()
                .method("PUT")
                .uri("/api/v1/catalog/min-stock")
                .bodyJson(Json.parse("{\"branchId\":" + branchId + ",\"drugId\":" + drug[0]
                        + ",\"minimumStock\":25.00}")));
        assertEquals(OK, saved.status());
        assertEquals(25.00, responseJson(saved).get("minimumStock").asDouble(), 0.001);

        Result listed = route(app, authenticatedRequest()
                .method(GET)
                .uri("/api/v1/catalog/min-stock?branchId=" + branchId));
        assertEquals(OK, listed.status());
        assertEquals(1, responseJson(listed).get("items").size());
        assertEquals(drug[0], responseJson(listed).get("items").get(0).get("drugId").asLong());

        Result invalid = route(app, authenticatedRequest()
                .method("PUT")
                .uri("/api/v1/catalog/min-stock")
                .bodyJson(Json.parse("{\"branchId\":" + branchId + ",\"drugId\":" + drug[0]
                        + ",\"minimumStock\":-1}")));
        assertEquals(BAD_REQUEST, invalid.status());
    }

    @Test
    public void systemConfigMergesBranchOverridesOverChainDefaults() {
        long branchId = createBranch("CFG1", "Config branch");

        Result global = route(app, authenticatedRequest()
                .method("PUT")
                .uri("/api/v1/catalog/config")
                .bodyJson(Json.parse("{\"settings\":{\"expiryWarningDays\":30,\"taxRate\":5.00,"
                        + "\"printTemplate\":\"receipt-v1\","
                        + "\"documentPrefixes\":{\"invoice\":\"HD\"}}}")));
        assertEquals(OK, global.status());

        Result branch = route(app, authenticatedRequest()
                .method("PUT")
                .uri("/api/v1/catalog/config")
                .bodyJson(Json.parse("{\"branchId\":" + branchId
                        + ",\"settings\":{\"expiryWarningDays\":14}}")));
        assertEquals(OK, branch.status());
        assertEquals(14, responseJson(branch).get("effective").get("expiryWarningDays").asInt());

        Result fetched = route(app, authenticatedRequest()
                .method(GET)
                .uri("/api/v1/catalog/config?branchId=" + branchId));
        JsonNode body = responseJson(fetched);
        assertEquals(OK, fetched.status());
        assertEquals(30, body.get("global").get("expiryWarningDays").asInt());
        assertEquals(14, body.get("branch").get("expiryWarningDays").asInt());
        assertEquals(5.00, body.get("effective").get("taxRate").asDouble(), 0.001);
        assertEquals("HD", body.get("effective").get("documentPrefixes").get("invoice").asText());
    }

    @Test
    public void drugWorkbookRoutesRequireAdminAndExportXlsx() {
        Result denied = route(app, authenticatedRequest("WH", List.of(1), null)
                .method(GET)
                .uri("/api/v1/catalog/drugs/export"));
        assertEquals(play.mvc.Http.Status.FORBIDDEN, denied.status());

        Result exported = route(app, authenticatedRequest()
                .method(GET)
                .uri("/api/v1/catalog/drugs/export"));
        assertEquals(OK, exported.status());
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                exported.contentType().orElse(null));

        Result missingFile = route(app, authenticatedRequest()
                .method(POST)
                .uri("/api/v1/catalog/drugs/import")
                .bodyJson(Json.newObject()));
        assertEquals(BAD_REQUEST, missingFile.status());
    }

    @Test
    public void drugWorkbookImportReadsPlayTemporaryFileUpload() throws Exception {
        DrugGroup group = new DrugGroup();
        group.setCode("G-UPLOAD");
        group.setName("Upload group");
        long groupId = app.injector().instanceOf(DrugGroupRepository.class).create(group).getId();
        Manufacturer manufacturer = new Manufacturer();
        manufacturer.setName("Upload manufacturer");
        long manufacturerId = app.injector().instanceOf(ManufacturerRepository.class)
                .create(manufacturer).getId();
        Unit unit = new Unit();
        unit.setCode("UPL");
        unit.setName("Upload unit");
        long unitId = app.injector().instanceOf(UnitRepository.class).create(unit).getId();

        byte[] workbookBytes;
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Row header = workbook.createSheet("Drugs").createRow(0);
            header.createCell(0).setCellValue("code");
            header.createCell(1).setCellValue("name");
            header.createCell(2).setCellValue("groupId");
            header.createCell(3).setCellValue("manufacturerId");
            header.createCell(4).setCellValue("primaryUnitId");
            Row drug = workbook.getSheetAt(0).createRow(1);
            drug.createCell(0).setCellValue("D-UPLOAD");
            drug.createCell(1).setCellValue("Uploaded medicine");
            drug.createCell(2).setCellValue(groupId);
            drug.createCell(3).setCellValue(manufacturerId);
            drug.createCell(4).setCellValue(unitId);
            workbook.write(output);
            workbookBytes = output.toByteArray();
        }

        TemporaryFileCreator temporaryFileCreator = play.libs.Files.singletonTemporaryFileCreator();
        TemporaryFile temporaryFile = temporaryFileCreator.create("catalog-upload-", ".xlsx");
        try {
            java.nio.file.Files.write(temporaryFile.path(), workbookBytes);
            Http.MultipartFormData.FilePart<TemporaryFile> upload = new Http.MultipartFormData.FilePart<>(
                    "file",
                    "catalog-import.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    temporaryFile);
            Result result = route(app, authenticatedRequest()
                    .method(POST)
                    .uri("/api/v1/catalog/drugs/import")
                    .bodyMultipart(Collections.emptyMap(), List.of(upload)));

            assertEquals(OK, result.status());
            assertEquals(1, responseJson(result).get("importedCount").asInt());
            assertTrue(app.injector().instanceOf(DrugRepository.class).findByCode("D-UPLOAD").isPresent());
        } finally {
            temporaryFileCreator.delete(temporaryFile);
        }
    }

    private JsonNode responseJson(Result result) {
        return Json.parse(contentAsString(result));
    }

    private Http.RequestBuilder authenticatedRequest() {
        return authenticatedRequest("AD", List.of(1, 2), null);
    }

    private Http.RequestBuilder authenticatedRequest(String role, List<Integer> branches, Integer currentBranchId) {
        Instant now = Instant.now();
        com.auth0.jwt.JWTCreator.Builder builder = JWT.create()
                .withIssuer("test-issuer")
                .withAudience("test-audience")
                .withSubject("17")
                .withClaim("userId", 17)
                .withClaim("role", role)
                .withClaim("branch_ids", branches)
                .withIssuedAt(Date.from(now))
                .withExpiresAt(Date.from(now.plusSeconds(600)));
        if (currentBranchId != null) {
            builder.withClaim("current_branch_id", currentBranchId);
        }
        String token = builder.sign(Algorithm.HMAC256(JWT_SECRET));
        return new Http.RequestBuilder()
                .header("Authorization", "Bearer " + token);
    }

    private long createBranch(String code, String name) {
        Branch branch = new Branch();
        branch.setCode(code);
        branch.setName(name);
        branch.setType("STORE");
        return app.injector().instanceOf(BranchRepository.class).create(branch).getId();
    }

    private long[] createDrugReferences(String suffix) {
        DrugGroup group = new DrugGroup();
        group.setCode("G-" + suffix);
        group.setName("Drug image group " + suffix);
        long groupId = app.injector().instanceOf(DrugGroupRepository.class).create(group).getId();

        Manufacturer manufacturer = new Manufacturer();
        manufacturer.setName("Drug image manufacturer " + suffix);
        long manufacturerId = app.injector().instanceOf(ManufacturerRepository.class)
                .create(manufacturer).getId();

        Unit unit = new Unit();
        unit.setCode("UNIT-" + suffix);
        unit.setName("Drug image unit " + suffix);
        long unitId = app.injector().instanceOf(UnitRepository.class).create(unit).getId();
        return new long[] {groupId, manufacturerId, unitId};
    }

    private ObjectNode drugBody(String code, long[] references) {
        return Json.newObject()
                .put("code", code)
                .put("name", "Image test medicine")
                .put("groupId", references[0])
                .put("manufacturerId", references[1])
                .put("primaryUnitId", references[2])
                .put("drugType", "OTC");
    }

    private long[] createDrugForPricing(String suffix) {
        DrugGroup group = new DrugGroup();
        group.setCode("G-" + suffix);
        group.setName("Pricing group " + suffix);
        long groupId = app.injector().instanceOf(DrugGroupRepository.class).create(group).getId();

        Manufacturer manufacturer = new Manufacturer();
        manufacturer.setName("Pricing manufacturer " + suffix);
        long manufacturerId = app.injector().instanceOf(ManufacturerRepository.class)
                .create(manufacturer).getId();

        Unit base = new Unit();
        base.setCode("BASE" + suffix);
        base.setName("Base unit " + suffix);
        long baseUnitId = app.injector().instanceOf(UnitRepository.class).create(base).getId();

        Drug drug = new Drug();
        drug.setCode("D-" + suffix);
        drug.setName("Pricing drug " + suffix);
        drug.setGroupId(groupId);
        drug.setManufacturerId(manufacturerId);
        drug.setPrimaryUnitId(baseUnitId);
        drug.setDrugType("OTC");
        drug.setStatus("ACTIVE");
        long drugId = app.injector().instanceOf(DrugRepository.class).create(drug).getId();
        return new long[] {drugId, baseUnitId};
    }

    private JsonNode basePrice(JsonNode response) {
        for (JsonNode item : response.get("items")) {
            if (item.get("baseUnit").asBoolean()) return item;
        }
        throw new AssertionError("The base unit price row was not returned");
    }
}
