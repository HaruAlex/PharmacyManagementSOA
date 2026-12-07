package controllers;

import models.stockByLot.BranchDrugStock;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.Before;
import org.junit.Test;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import security.JwtIdentity;
import services.InventoryService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static play.mvc.Http.Status.FORBIDDEN;
import static play.mvc.Http.Status.NOT_FOUND;
import static play.mvc.Http.Status.OK;

/** Kiểm tra quyền truy cập và response tồn kho tổng hợp khi tra cứu chi nhánh khác. */
public class BranchStockControllerTest {
    private InventoryService inventory;
    private InventoryController controller;

    @Before
    public void setUp() {
        inventory = mock(InventoryService.class);
        controller = new InventoryController(inventory);
    }

    @Test
    public void salesUserCanLookUpAnotherBranchWithoutReceivingLotDetails() {
        BranchDrugStock stock = new BranchDrugStock();
        stock.setBranchId(7L);
        stock.setBranchName("Branch Seven");
        stock.setDrugId(42L);
        stock.setDrugCode("D-42");
        stock.setDrugName("Sample medicine");
        stock.setBaseUnitCode("TAB");
        stock.setBaseUnitName("Tablet");
        stock.setOnHandQuantity(new BigDecimal("12.00"));
        stock.setMinimumStock(new BigDecimal("4.00"));
        when(inventory.getBranchDrugStock(7L, 42L)).thenReturn(Optional.of(stock));

        Result result = controller.getBranchDrugStock(
                authenticatedRequest("SP", List.of(1)), 7L, 42L);

        assertEquals(OK, result.status());
        assertEquals("req-branch-stock", result.header("X-Request-Id").orElse(null));
        JsonNode body = Json.parse(Helpers.contentAsString(result));
        assertEquals(0, body.get("onHandQuantity").decimalValue().compareTo(new BigDecimal("12.00")));
        assertTrue(body.get("inStock").asBoolean());
        assertTrue(!body.has("lotId"));
        verify(inventory).getBranchDrugStock(7L, 42L);
    }

    @Test
    public void missingBranchOrDrugReturnsNotFound() {
        when(inventory.getBranchDrugStock(7L, 999L)).thenReturn(Optional.empty());

        Result result = controller.getBranchDrugStock(
                authenticatedRequest("AD", List.of()), 7L, 999L);

        assertEquals(NOT_FOUND, result.status());
    }

    @Test
    public void unsupportedRoleCannotReadCrossBranchStock() {
        Result result = controller.getBranchDrugStock(
                authenticatedRequest("GUEST", List.of()), 7L, 42L);

        assertEquals(FORBIDDEN, result.status());
    }

    private Http.Request authenticatedRequest(String role, List<Integer> branchIds) {
        return Helpers.fakeRequest("GET", "/api/v1/inventory/branches/7/stock?drugId=42")
                .header("X-Request-Id", "req-branch-stock")
                .build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, new JwtIdentity(17, role, branchIds, null));
    }
}
