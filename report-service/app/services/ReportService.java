package services;

import repositories.ReportRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Singleton
public class ReportService {
    private static final Set<String> GROUPINGS = Set.of("day", "month", "quarter", "year");
    private static final Set<String> PAYMENT_METHODS = Set.of("CASH", "BANK_TRANSFER", "CARD");
    private final ReportRepository repository;

    @Inject
    public ReportService(ReportRepository repository) {
        this.repository = repository;
    }

    public List<Map<String, Object>> revenue(String from, String to, Long branchId,
                                              String groupBy, String paymentMethod) {
        LocalDate[] range = dateRange(from, to);
        String grouping = groupBy == null || groupBy.isBlank() ? "day" : groupBy.trim().toLowerCase(Locale.ROOT);
        if (!GROUPINGS.contains(grouping)) {
            throw new IllegalArgumentException("groupBy must be day, month, quarter, or year");
        }
        String method = paymentMethod == null || paymentMethod.isBlank()
                ? null : paymentMethod.trim().toUpperCase(Locale.ROOT);
        if (method != null && !PAYMENT_METHODS.contains(method)) {
            throw new IllegalArgumentException("paymentMethod must be CASH, BANK_TRANSFER, or CARD");
        }
        return repository.revenue(range[0], range[1], branchId, grouping, method);
    }

    public List<Map<String, Object>> profit(String from, String to, Long branchId, String groupBy) {
        LocalDate[] range = dateRange(from, to);
        String grouping = groupBy == null || groupBy.isBlank() ? "drug" : groupBy.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("drug", "group").contains(grouping)) {
            throw new IllegalArgumentException("groupBy must be drug or group");
        }
        return repository.profit(range[0], range[1], branchId, grouping);
    }

    public List<Map<String, Object>> branchKpis(String from, String to, Long branchId) {
        LocalDate[] range = dateRange(from, to);
        return repository.branchKpis(range[0], range[1], branchId);
    }

    public static LocalDate[] dateRange(String from, String to) {
        if (from == null || to == null || from.isBlank() || to.isBlank()) {
            throw new IllegalArgumentException("from and to are required in YYYY-MM-DD format");
        }
        try {
            LocalDate start = LocalDate.parse(from);
            LocalDate end = LocalDate.parse(to);
            if (end.isBefore(start)) {
                throw new IllegalArgumentException("to must be on or after from");
            }
            return new LocalDate[]{start, end};
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("from and to must use YYYY-MM-DD format", exception);
        }
    }
}