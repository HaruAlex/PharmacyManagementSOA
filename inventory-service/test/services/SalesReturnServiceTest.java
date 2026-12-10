package services;

import java.math.BigDecimal;
import java.util.List;
import models.returns.SalesReturnLineRequest;
import models.returns.SalesReturnRequest;
import models.returns.SalesReturnResponse;
import org.junit.Before;
import org.junit.Test;
import repositories.returns.SalesReturnRepository;
import services.returns.SalesReturnService;

import static org.junit.Assert.fail;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.*;

public class SalesReturnServiceTest {
    private SalesReturnRepository repository;
    private SalesReturnService service;

    @Before
    public void setUp() {
        repository = mock(SalesReturnRepository.class);
        service = new SalesReturnService(repository);
    }

    @Test
    public void processSalesReturnValidatesAndForwardsTheRequest() {
        SalesReturnRequest request = request();
        SalesReturnResponse response = mock(SalesReturnResponse.class);
        when(repository.processSalesReturn(request)).thenReturn(response);

        assertSame(response, service.processSalesReturn(request));
        verify(repository).processSalesReturn(request);
    }

    @Test
    public void processSalesReturnRejectsMismatchedIdempotencyKeyBeforeDatabaseCall() {
        SalesReturnRequest request = request();
        request.setIdempotencyKey("OTHER-RETURN");

        assertInvalid(request);
        verifyNoInteractions(repository);
    }

    @Test
    public void processSalesReturnRejectsDuplicateDrugAndLotLinesBeforeDatabaseCall() {
        SalesReturnRequest request = request();
        request.setItems(List.of(
                line(5001L, "1"),
                line(5001L, "2")));

        assertInvalid(request);
        verifyNoInteractions(repository);
    }

    @Test
    public void processSalesReturnRejectsReturnCodesUnsafeForDatabaseReplayKey() {
        SalesReturnRequest request = request();
        request.setReturnCode("RETURN_%");

        assertInvalid(request);
        verifyNoInteractions(repository);
    }

    private void assertInvalid(SalesReturnRequest request) {
        try {
            service.processSalesReturn(request);
            fail("Expected validation to reject the request");
        } catch (IllegalArgumentException expected) {
            // Expected validation result.
        }
    }

    private SalesReturnRequest request() {
        return new SalesReturnRequest(
                "RET-001", "1001", 2, "Branch 2", "RET-001", "7",
                "Customer return", List.of(line(5001L, "1.00")));
    }

    private SalesReturnLineRequest line(Long invoiceDetailLotId, String quantity) {
        SalesReturnLineRequest line = new SalesReturnLineRequest();
        line.setInvoiceDetailLotId(invoiceDetailLotId);
        line.setQuantityBase(new BigDecimal(quantity));
        return line;
    }
}
