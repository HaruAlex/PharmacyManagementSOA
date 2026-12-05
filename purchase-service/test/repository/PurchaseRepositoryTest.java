package repository;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class PurchaseRepositoryTest {
    private final PurchaseRepository repository = new PurchaseRepository(null);

    @Test
    public void allocatesPartialChainPaymentAcrossBranchesInOrderWithoutFloatingPointLoss() {
        List<Map<String, Object>> allocations = repository.allocatePayment(
                Arrays.asList(debt(1, "40.10"), debt(2, "60.20")),
                null, new BigDecimal("75.15"));

        assertEquals(2, allocations.size());
        assertAllocation(allocations.get(0), 1, "40.10");
        assertAllocation(allocations.get(1), 2, "35.05");
    }

    @Test
    public void allocatesFullChainPaymentAcrossAllOutstandingBranches() {
        List<Map<String, Object>> allocations = repository.allocatePayment(
                Arrays.asList(debt(1, "40.00"), debt(2, "60.00")),
                null, new BigDecimal("100.00"));

        assertEquals(2, allocations.size());
        assertAllocation(allocations.get(0), 1, "40.00");
        assertAllocation(allocations.get(1), 2, "60.00");
    }

    @Test
    public void branchPaymentAllocatesOnlyToRequestedBranch() {
        List<Map<String, Object>> allocations = repository.allocatePayment(
                Arrays.asList(debt(1, "40.00"), debt(2, "60.00")),
                2, new BigDecimal("25.50"));

        assertEquals(1, allocations.size());
        assertAllocation(allocations.get(0), 2, "25.50");
    }

    @Test
    public void skipsBranchesWithoutPositiveOutstandingDebt() {
        List<Map<String, Object>> allocations = repository.allocatePayment(
                Arrays.asList(debt(1, "0.00"), debt(2, "-5.00"), debt(3, "12.00")),
                null, new BigDecimal("12.00"));

        assertEquals(1, allocations.size());
        assertAllocation(allocations.get(0), 3, "12.00");
    }

    @Test
    public void rejectsChainPaymentGreaterThanTotalOutstandingDebt() {
        assertPaymentExceedsDebt(Arrays.asList(debt(1, "10.00")), null, "10.01");
    }

    @Test
    public void rejectsBranchPaymentGreaterThanThatBranchOutstandingDebt() {
        assertPaymentExceedsDebt(Arrays.asList(debt(1, "10.00")), 1, "10.01");
    }

    private static void assertPaymentExceedsDebt(List<Map<String, Object>> debts,
                                                 Integer branchId, String amount) {
        try {
            new PurchaseRepository(null).allocatePayment(debts, branchId, new BigDecimal(amount));
            fail("Expected payment exceeding debt to be rejected");
        } catch (PurchaseRepository.ApiException exception) {
            assertEquals(422, exception.status);
            assertEquals("PAYMENT_EXCEEDS_DEBT", exception.code);
        }
    }

    private static Map<String, Object> debt(int branchId, String outstanding) {
        Map<String, Object> debt = new LinkedHashMap<>();
        debt.put("branchId", branchId);
        debt.put("outstanding", new BigDecimal(outstanding));
        return debt;
    }

    private static void assertAllocation(Map<String, Object> allocation, int branchId, String amount) {
        assertEquals(branchId, allocation.get("branchId"));
        assertEquals(0, new BigDecimal(amount).compareTo((BigDecimal) allocation.get("amount")));
    }
}
