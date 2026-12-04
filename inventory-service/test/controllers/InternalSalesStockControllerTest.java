package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.typesafe.config.ConfigFactory;
import models.OutOfStockException;
import org.junit.Test;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import services.SalesStockService;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class InternalSalesStockControllerTest {
	@Test
	public void deductRejectsRequestsWithoutTheSalesServiceCredential() throws Exception {
		SalesStockService service = mock(SalesStockService.class);
		InternalSalesStockController controller = controller(service);
		Http.Request request = Helpers.fakeRequest("POST", "/api/v1/inventory/internal/sales/deduct")
				.bodyJson(Json.parse("{\"branchId\":2,\"invoiceId\":9,\"userId\":7,\"items\":[]}"))
				.build();

		Result result = controller.deduct(request);

		assertEquals(401, result.status());
		verifyNoInteractions(service);
	}

	@Test
	public void deductReturnsStructuredConflictWhenStockIsInsufficient() throws Exception {
		SalesStockService service = mock(SalesStockService.class);
		when(service.deductInvoice(eq(2L), eq(9L), eq(7L), anyList()))
				.thenThrow(new OutOfStockException(3L, new BigDecimal("1.25")));
		InternalSalesStockController controller = controller(service);
		Http.Request request = Helpers.fakeRequest("POST", "/api/v1/inventory/internal/sales/deduct")
				.header("Authorization", "Bearer shared-token")
				.bodyJson(Json.parse("{\"branchId\":2,\"invoiceId\":9,\"userId\":7," +
						"\"items\":[{\"invoiceDetailId\":12,\"drugId\":3,\"quantityBase\":2}]}"))
				.build();

		Result result = controller.deduct(request);
		JsonNode response = Json.parse(Helpers.contentAsString(result));

		assertEquals(409, result.status());
		assertEquals("OUT_OF_STOCK", response.path("code").asText());
		assertEquals(3L, response.path("details").path("drugId").asLong());
		assertTrue(response.path("details").path("available").isNumber());
	}

	private InternalSalesStockController controller(SalesStockService service) {
		return new InternalSalesStockController(service,
				ConfigFactory.parseString("sales.service-token=\"shared-token\""));
	}
}
