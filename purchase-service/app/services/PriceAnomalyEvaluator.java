package services;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class PriceAnomalyEvaluator {
    public Result evaluate(BigDecimal current, BigDecimal reference, int thresholdPercent) {
        if (reference == null) {
            return new Result(true, "NO_HISTORY", null, "No approved purchase history is available for comparison");
        }
        if (reference.signum() == 0 && current.signum() > 0) {
            return new Result(true, "NO_BASELINE", null, "Historical reference cost is zero");
        }
        BigDecimal increase = reference.signum() == 0 ? BigDecimal.ZERO
                : current.subtract(reference).multiply(BigDecimal.valueOf(100))
                .divide(reference, 2, RoundingMode.HALF_UP);
        boolean abnormal = increase.compareTo(BigDecimal.valueOf(thresholdPercent)) > 0;
        String severity = !abnormal ? "NORMAL"
                : increase.compareTo(BigDecimal.valueOf(thresholdPercent * 2L)) >= 0 ? "CRITICAL" : "WARNING";
        String message = abnormal ? "Unit cost exceeds the configured historical threshold"
                : "Unit cost is within the configured threshold";
        return new Result(abnormal, severity, increase, message);
    }

    public static final class Result {
        public final boolean warning;
        public final String severity;
        public final BigDecimal changePercent;
        public final String message;

        private Result(boolean warning, String severity, BigDecimal changePercent, String message) {
            this.warning = warning;
            this.severity = severity;
            this.changePercent = changePercent;
            this.message = message;
        }
    }
}
