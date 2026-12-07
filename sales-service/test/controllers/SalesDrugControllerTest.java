package controllers;

import clients.CatalogClient;
import clients.CatalogClient.CatalogClientException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import security.JwtIdentity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SalesDrugControllerTest {
	private CatalogClient catalogClient;
	private SalesDrugController controller;

	@BeforeEach
	void setUp() {
		catalogClient = mock(CatalogClient.class);
		controller = new SalesDrugController(catalogClient);
	}

	// BE-84: Search is delegated to Catalog with validated filters and the caller's branch scope.
	@Test
	void searchValidatesFiltersAndForwardsTheAuthenticatedScope() throws Exception {
		when(catalogClient.searchDrugs(
				eq("amoxi"), eq(7L), eq("RX"), eq(2), eq(25), eq(2L), any()))
				.thenReturn("{\"items\":[],\"page\":2,\"size\":25,\"total\":0}");
		Http.Request request = authenticated(
				Helpers.fakeRequest("GET", "/api/sales/drugs?q=amoxi&groupId=7&type=prescription&page=2&size=25")
						.header("X-Branch-Id", "2"),
				"SP", 9, List.of(2));

		Result result = controller.search(request);

		assertEquals(Http.Status.OK, result.status());
		assertTrue(Helpers.contentAsString(result).contains("\"total\":0"));
		verify(catalogClient).searchDrugs("amoxi", 7L, "RX", 2, 25, 2L, request);
	}

	@Test
	void searchRejectsInvalidTypeBeforeCallingCatalog() {
		Http.Request request = authenticated(
				Helpers.fakeRequest("GET", "/api/sales/drugs?type=INJECTABLE"),
				"AD", 1, List.of());

		Result result = controller.search(request);

		assertEquals(Http.Status.BAD_REQUEST, result.status());
		verifyNoInteractions(catalogClient);
	}

	@Test
	void searchRejectsInvalidGroupIdBeforeCallingCatalog() {
		Http.Request request = authenticated(
				Helpers.fakeRequest("GET", "/api/sales/drugs?groupId=not-a-number"),
				"AD", 1, List.of());

		Result result = controller.search(request);

		assertEquals(Http.Status.BAD_REQUEST, result.status());
		verifyNoInteractions(catalogClient);
	}

	@Test
	void searchRejectsRolesOutsideSalesAndAdmin() {
		Http.Request request = authenticated(
				Helpers.fakeRequest("GET", "/api/sales/drugs"),
				"WH", 1, List.of(2));

		Result result = controller.search(request);

		assertEquals(Http.Status.FORBIDDEN, result.status());
		verifyNoInteractions(catalogClient);
	}

	@Test
	void barcodeLookupPreservesCatalogNotFoundResponse() throws Exception {
		when(catalogClient.getDrugByBarcode(eq("missing"), eq(2L), any()))
				.thenThrow(new CatalogClientException(404, "{\"error\":\"Drug barcode not found\"}"));
		Http.Request request = authenticated(
				Helpers.fakeRequest("GET", "/api/sales/drugs/by-barcode/missing")
						.header("X-Branch-Id", "2"),
				"SP", 9, List.of(2));

		Result result = controller.getByBarcode(request, "missing");

		assertEquals(Http.Status.NOT_FOUND, result.status());
		assertTrue(Helpers.contentAsString(result).contains("Drug barcode not found"));
		verify(catalogClient).getDrugByBarcode("missing", 2L, request);
	}

	@Test
	void adminCanSearchWithoutSelectingABranch() throws Exception {
		when(catalogClient.searchDrugs(
				isNull(), isNull(), isNull(), eq(1), eq(20), isNull(), any()))
				.thenReturn("{\"items\":[],\"page\":1,\"size\":20,\"total\":0}");
		Http.Request request = authenticated(
				Helpers.fakeRequest("GET", "/api/sales/drugs"),
				"AD", 1, List.of());

		Result result = controller.search(request);

		assertEquals(Http.Status.OK, result.status());
		verify(catalogClient).searchDrugs(null, null, null, 1, 20, null, request);
	}

	private Http.Request authenticated(
			Http.RequestBuilder request, String role, int userId, List<Integer> branchIds) {
		return request.build().addAttr(
				JwtIdentity.REQUEST_IDENTITY,
				new JwtIdentity(userId, role, branchIds, null));
	}
}
