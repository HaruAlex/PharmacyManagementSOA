package services;

import org.junit.Test;

import java.math.BigDecimal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PriceAnomalyEvaluatorTest {
    private final PriceAnomalyEvaluator evaluator = new PriceAnomalyEvaluator();

    @Test
    public void onlyWarnsWhenIncreaseIsAboveConfiguredThreshold() {
        PriceAnomalyEvaluator.Result atLimit = evaluator.evaluate(
                new BigDecimal("130.00"), new BigDecimal("100.00"), 30);
        PriceAnomalyEvaluator.Result aboveLimit = evaluator.evaluate(
                new BigDecimal("130.01"), new BigDecimal("100.00"), 30);

        assertFalse(atLimit.warning);
        assertEquals("NORMAL", atLimit.severity);
        assertTrue(aboveLimit.warning);
        assertEquals("WARNING", aboveLimit.severity);
        assertEquals(new BigDecimal("30.01"), aboveLimit.changePercent);
    }

    @Test
    public void reportsMissingAndZeroReferenceSeparately() {
        PriceAnomalyEvaluator.Result noHistory = evaluator.evaluate(
                BigDecimal.ONE, null, 30);
        PriceAnomalyEvaluator.Result noBaseline = evaluator.evaluate(
                BigDecimal.ONE, BigDecimal.ZERO, 30);

        assertEquals("NO_HISTORY", noHistory.severity);
        assertNull(noHistory.changePercent);
        assertEquals("NO_BASELINE", noBaseline.severity);
        assertNull(noBaseline.changePercent);
    }

    @Test
    public void classifiesAtTwiceTheThresholdAsCriticalAndPriceDropsAsNormal() {
        PriceAnomalyEvaluator.Result critical = evaluator.evaluate(
                new BigDecimal("160.00"), new BigDecimal("100.00"), 30);
        PriceAnomalyEvaluator.Result lowerPrice = evaluator.evaluate(
                new BigDecimal("80.00"), new BigDecimal("100.00"), 30);

        assertTrue(critical.warning);
        assertEquals("CRITICAL", critical.severity);
        assertEquals(new BigDecimal("60.00"), critical.changePercent);
        assertFalse(lowerPrice.warning);
        assertEquals("NORMAL", lowerPrice.severity);
        assertEquals(new BigDecimal("-20.00"), lowerPrice.changePercent);
    }
}
