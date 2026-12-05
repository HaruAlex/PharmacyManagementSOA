package repository;

import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Singleton
public class PurchaseRepository {
    private final Database database;

    @Inject
    public PurchaseRepository(Database database) {
        this.database = database;
    }

    public Page<Map<String, Object>> listDebts(Integer supplierId, Integer branchId,
                                               LocalDate from, LocalDate to, String status, int page, int size) throws SQLException {
        try (Connection connection = database.getConnection()) {
            return listDebts(connection, supplierId, branchId, from, to, status, page, size);
        }
    }

    public List<Map<String, Object>> getDebt(int supplierId, Integer branchId,
                                             LocalDate from, LocalDate to, String status) throws SQLException {
        try (Connection connection = database.getConnection()) {
            DebtQuery query = debtQuery(supplierId, branchId, from, to, branchId != null, status);
            List<Map<String, Object>> values = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(query.sql + " ORDER BY SupplierId, BranchId")) {
                bind(statement, query.parameters);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) values.add(readDebt(result));
                }
            }
            return values;
        }
    }

    public Page<Map<String, Object>> listDebtTransactions(int supplierId, Integer branchId,
                                                          LocalDate from, LocalDate to,
                                                          int page, int size) throws SQLException {
        String movements = "WITH Movements AS (" +
                " SELECT r.SupplierId, r.BranchId, r.PurchaseReceiptId AS TransactionId, " +
                " CAST('PURCHASE_RECEIPT' AS VARCHAR(25)) AS TransactionType, r.ReceiptCode AS ReferenceCode, " +
                " r.ReceiptDate AS TransactionDate, r.TotalAmount AS Amount, CAST(NULL AS VARCHAR(20)) AS PaymentMethod " +
                " FROM purchase.PurchaseReceipts r WHERE r.Status = 'APPROVED' " +
                " UNION ALL " +
                " SELECT r.SupplierId, r.BranchId, r.SupplierReturnId, CAST('SUPPLIER_RETURN' AS VARCHAR(25)), " +
                " r.ReturnCode, r.ReturnDate, CAST(SUM(d.QuantityBase * d.UnitCostBase) AS DECIMAL(18,2)), " +
                " CAST(NULL AS VARCHAR(20)) " +
                " FROM purchase.SupplierReturns r JOIN purchase.SupplierReturnDetails d ON d.SupplierReturnId = r.SupplierReturnId " +
                " WHERE r.Status = 'APPROVED' GROUP BY r.SupplierId, r.BranchId, r.SupplierReturnId, r.ReturnCode, r.ReturnDate " +
                " UNION ALL " +
                " SELECT p.SupplierId, a.BranchId, p.SupplierPaymentId, CAST('SUPPLIER_PAYMENT' AS VARCHAR(25)), " +
                " p.PaymentCode, p.PaymentDate, a.Amount, p.PaymentMethod " +
                " FROM purchase.SupplierPayments p JOIN purchase.SupplierPaymentAllocations a ON a.SupplierPaymentId = p.SupplierPaymentId " +
                " UNION ALL " +
                " SELECT p.SupplierId, p.BranchId, p.SupplierPaymentId, CAST('SUPPLIER_PAYMENT' AS VARCHAR(25)), " +
                " p.PaymentCode, p.PaymentDate, p.Amount, p.PaymentMethod " +
                " FROM purchase.SupplierPayments p WHERE p.BranchId IS NOT NULL " +
                " AND NOT EXISTS (SELECT 1 FROM purchase.SupplierPaymentAllocations a WHERE a.SupplierPaymentId = p.SupplierPaymentId)" +
                ") ";
        StringBuilder where = new StringBuilder(" WHERE SupplierId = ?");
        List<Object> parameters = new ArrayList<>();
        parameters.add(supplierId);
        if (branchId != null) {
            where.append(" AND BranchId = ?");
            parameters.add(branchId);
        }
        if (from != null) {
            where.append(" AND TransactionDate >= ?");
            parameters.add(Timestamp.valueOf(from.atStartOfDay()));
        }
        if (to != null) {
            where.append(" AND TransactionDate < ?");
            parameters.add(Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
        }
        int total;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(movements + "SELECT COUNT(*) FROM Movements" + where)) {
            bind(statement, parameters);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                total = result.getInt(1);
            }
        }
        String sql = movements + "SELECT TransactionId, TransactionType, ReferenceCode, BranchId, " +
                "TransactionDate, Amount, PaymentMethod FROM Movements" + where +
                " ORDER BY TransactionDate DESC, TransactionId DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        List<Map<String, Object>> items = new ArrayList<>();
        try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            List<Object> values = new ArrayList<>(parameters);
            values.add((page - 1) * size);
            values.add(size);
            bind(statement, values);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("transactionId", result.getLong("TransactionId"));
                    item.put("transactionType", result.getString("TransactionType"));
                    item.put("referenceCode", result.getString("ReferenceCode"));
                    item.put("branchId", result.getInt("BranchId"));
                    item.put("transactionDate", result.getTimestamp("TransactionDate").toInstant().toString());
                    item.put("amount", result.getBigDecimal("Amount"));
                    item.put("paymentMethod", result.getString("PaymentMethod"));
                    items.add(item);
                }
            }
        }
        return new Page<>(items, total, page, size);
    }

    private Page<Map<String, Object>> listDebts(Connection connection, Integer supplierId, Integer branchId,
                                                LocalDate from, LocalDate to, String status, int page, int size) throws SQLException {
        DebtQuery query = debtQuery(supplierId, branchId, from, to, branchId != null, status);
        int total;
        try (PreparedStatement statement = connection.prepareStatement(query.countSql)) {
            bind(statement, query.parameters);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                total = result.getInt(1);
            }
        }
        List<Map<String, Object>> items = new ArrayList<>();
        String sql = query.sql + " ORDER BY SupplierId, BranchId OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            List<Object> parameters = new ArrayList<>(query.parameters);
            parameters.add((page - 1) * size);
            parameters.add(size);
            bind(statement, parameters);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) items.add(readDebt(result));
            }
        }
        return new Page<>(items, total, page, size);
    }

    private DebtQuery debtQuery(Integer supplierId, Integer branchId, LocalDate from, LocalDate to,
                                boolean groupByBranch, String status) {
        List<Object> parameters = new ArrayList<>();
        StringBuilder movements = new StringBuilder(
                "WITH Movements AS (" +
                " SELECT r.SupplierId, r.BranchId, r.TotalAmount AS Purchased, CAST(0 AS DECIMAL(18,2)) AS Returned, CAST(0 AS DECIMAL(18,2)) AS Paid " +
                " FROM purchase.PurchaseReceipts r WHERE r.Status = 'APPROVED'");
        addDateRange(movements, "r.ReceiptDate", from, to, parameters);
        movements.append(
                " UNION ALL " +
                " SELECT r.SupplierId, r.BranchId, CAST(0 AS DECIMAL(18,2)), CAST(SUM(d.QuantityBase * d.UnitCostBase) AS DECIMAL(18,2)), CAST(0 AS DECIMAL(18,2)) " +
                " FROM purchase.SupplierReturns r JOIN purchase.SupplierReturnDetails d ON d.SupplierReturnId = r.SupplierReturnId " +
                " WHERE r.Status = 'APPROVED'");
        addDateRange(movements, "r.ReturnDate", from, to, parameters);
        movements.append(" GROUP BY r.SupplierId, r.BranchId");
        movements.append(
                " UNION ALL " +
                " SELECT p.SupplierId, a.BranchId, CAST(0 AS DECIMAL(18,2)), CAST(0 AS DECIMAL(18,2)), a.Amount " +
                " FROM purchase.SupplierPayments p JOIN purchase.SupplierPaymentAllocations a ON a.SupplierPaymentId = p.SupplierPaymentId " +
                " WHERE 1 = 1");
        addDateRange(movements, "p.PaymentDate", from, to, parameters);
        movements.append(
                " UNION ALL " +
                " SELECT p.SupplierId, p.BranchId, CAST(0 AS DECIMAL(18,2)), CAST(0 AS DECIMAL(18,2)), p.Amount " +
                " FROM purchase.SupplierPayments p WHERE p.BranchId IS NOT NULL " +
                " AND NOT EXISTS (SELECT 1 FROM purchase.SupplierPaymentAllocations a WHERE a.SupplierPaymentId = p.SupplierPaymentId)");
        addDateRange(movements, "p.PaymentDate", from, to, parameters);
        movements.append("), Aggregated AS (");
        if (groupByBranch) {
            movements.append(
                    " SELECT SupplierId, BranchId, SUM(Purchased) AS Purchased, SUM(Returned) AS Returned, SUM(Paid) AS Paid " +
                    " FROM Movements GROUP BY SupplierId, BranchId");
        } else {
            movements.append(
                    " SELECT SupplierId, CAST(NULL AS INT) AS BranchId, SUM(Purchased) AS Purchased, SUM(Returned) AS Returned, SUM(Paid) AS Paid " +
                    " FROM Movements GROUP BY SupplierId");
        }
        movements.append(
                "), Scoped AS (" +
                " SELECT a.SupplierId, a.BranchId, a.Purchased, a.Returned, a.Paid, a.Purchased - a.Returned - a.Paid AS Outstanding, " +
                " CASE WHEN a.Purchased - a.Returned - a.Paid > 0 THEN CASE WHEN a.Paid = 0 THEN 'UNPAID' ELSE 'PARTIALLY_PAID' END " +
                " WHEN a.Purchased - a.Returned - a.Paid = 0 THEN 'PAID' ELSE 'CREDIT' END AS DebtStatus " +
                " FROM Aggregated a WHERE 1 = 1");
        if (supplierId != null) {
            movements.append(" AND a.SupplierId = ?");
            parameters.add(supplierId);
        }
        if (branchId != null) {
            movements.append(" AND a.BranchId = ?");
            parameters.add(branchId);
        }
        movements.append("), Filtered AS (SELECT * FROM Scoped WHERE 1 = 1");
        if (status != null) {
            movements.append(" AND DebtStatus = ?");
            parameters.add(status);
        }
        movements.append(")");
        String base = movements.toString();
        return new DebtQuery(
                base + " SELECT SupplierId, BranchId, Purchased, Returned, Paid, Outstanding, DebtStatus FROM Filtered",
                base + " SELECT COUNT(1) FROM Filtered",
                parameters);
    }

    public Map<String, Object> createPayment(int supplierId, Integer branchId, int paidBy,
                                             BigDecimal amount, String method, String note,
                                             String idempotencyKey, String requestHash) throws Exception {
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                acquireLock(connection, "supplier-payment-key:" + idempotencyKey);
                Map<String, Object> existing = findPaymentByKey(connection, idempotencyKey);
                if (existing != null) {
                    if (!requestHash.equals(existing.get("requestHash"))) {
                        throw new ApiException(409, "IDEMPOTENCY_CONFLICT",
                                "Idempotency-Key was already used with a different request");
                    }
                    connection.commit();
                    existing.remove("requestHash");
                    existing.put("replayed", true);
                    return existing;
                }

                acquireLock(connection, "supplier-debt:" + supplierId);
                DebtQuery debtQuery = debtQuery(supplierId, branchId, null, null, branchId == null, null);
                List<Map<String, Object>> debts = new ArrayList<>();
                try (PreparedStatement statement = connection.prepareStatement(debtQuery.sql + " ORDER BY SupplierId, BranchId")) {
                    bind(statement, debtQuery.parameters);
                    try (ResultSet result = statement.executeQuery()) {
                        while (result.next()) debts.add(readDebt(result));
                    }
                }
                List<Map<String, Object>> allocations = allocatePayment(debts, branchId, amount);
                String paymentCode = "TT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
                long paymentId;
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO purchase.SupplierPayments(PaymentCode, SupplierId, BranchId, PaidBy, Amount, PaymentMethod, Note, IdempotencyKey, RequestHash) " +
                                "OUTPUT INSERTED.SupplierPaymentId VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    statement.setString(1, paymentCode);
                    statement.setInt(2, supplierId);
                    if (branchId == null) statement.setNull(3, java.sql.Types.INTEGER);
                    else statement.setInt(3, branchId);
                    statement.setInt(4, paidBy);
                    statement.setBigDecimal(5, amount);
                    statement.setString(6, method);
                    statement.setString(7, note);
                    statement.setString(8, idempotencyKey);
                    statement.setString(9, requestHash);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) throw new SQLException("Payment insert did not return an ID");
                        paymentId = result.getLong(1);
                    }
                }
                for (Map<String, Object> allocation : allocations) {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO purchase.SupplierPaymentAllocations(SupplierPaymentId, BranchId, Amount) VALUES(?, ?, ?)")) {
                        statement.setLong(1, paymentId);
                        statement.setInt(2, (Integer) allocation.get("branchId"));
                        statement.setBigDecimal(3, (BigDecimal) allocation.get("amount"));
                        statement.executeUpdate();
                    }
                }
                connection.commit();
                Map<String, Object> created = findPaymentById(connection, paymentId);
                created.put("replayed", false);
                return created;
            } catch (Exception e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    List<Map<String, Object>> allocatePayment(List<Map<String, Object>> debts,
                                             Integer branchId, BigDecimal amount) {
        List<Map<String, Object>> allocations = new ArrayList<>();
        BigDecimal remaining = amount;
        if (branchId != null) {
            BigDecimal due = debts.isEmpty() ? BigDecimal.ZERO : (BigDecimal) debts.get(0).get("outstanding");
            if (due.compareTo(amount) < 0) {
                throw new ApiException(422, "PAYMENT_EXCEEDS_DEBT", "Payment exceeds outstanding debt for this branch");
            }
            allocations.add(allocation(branchId, amount));
            return allocations;
        }
        for (Map<String, Object> debt : debts) {
            BigDecimal due = (BigDecimal) debt.get("outstanding");
            if (due.signum() <= 0) continue;
            BigDecimal applied = due.min(remaining);
            if (applied.signum() > 0) {
                allocations.add(allocation((Integer) debt.get("branchId"), applied));
                remaining = remaining.subtract(applied);
            }
            if (remaining.signum() == 0) break;
        }
        if (remaining.signum() > 0) {
            throw new ApiException(422, "PAYMENT_EXCEEDS_DEBT", "Payment exceeds total outstanding debt");
        }
        return allocations;
    }

    private Map<String, Object> allocation(int branchId, BigDecimal amount) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("branchId", branchId);
        value.put("amount", amount);
        return value;
    }

    private void acquireLock(Connection connection, String resource) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "DECLARE @result INT; EXEC @result = sys.sp_getapplock @Resource = ?, @LockMode = 'Exclusive', " +
                        "@LockOwner = 'Transaction', @LockTimeout = 10000; SELECT @result")) {
            statement.setString(1, resource);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next() || result.getInt(1) < 0) {
                    throw new ApiException(503, "PAYMENT_LOCK_TIMEOUT", "Could not safely lock supplier debt for payment");
                }
            }
        }
    }

    private Map<String, Object> findPaymentByKey(Connection connection, String key) throws SQLException {
        long paymentId;
        String requestHash;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT SupplierPaymentId, RequestHash FROM purchase.SupplierPayments WHERE IdempotencyKey = ?")) {
            statement.setString(1, key);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                paymentId = result.getLong("SupplierPaymentId");
                requestHash = result.getString("RequestHash");
            }
        }
        Map<String, Object> payment = findPaymentById(connection, paymentId);
        payment.put("requestHash", requestHash);
        return payment;
    }

    private Map<String, Object> findPaymentById(Connection connection, long paymentId) throws SQLException {
        Map<String, Object> payment = null;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT SupplierPaymentId, PaymentCode, SupplierId, BranchId, PaidBy, PaymentDate, Amount, PaymentMethod, Note " +
                        "FROM purchase.SupplierPayments WHERE SupplierPaymentId = ?")) {
            statement.setLong(1, paymentId);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    payment = new LinkedHashMap<>();
                    payment.put("paymentId", result.getLong("SupplierPaymentId"));
                    payment.put("paymentCode", result.getString("PaymentCode"));
                    payment.put("supplierId", result.getInt("SupplierId"));
                    int branchId = result.getInt("BranchId");
                    payment.put("branchId", result.wasNull() ? null : branchId);
                    payment.put("paidBy", result.getInt("PaidBy"));
                    payment.put("paymentDate", result.getTimestamp("PaymentDate").toInstant().toString());
                    payment.put("amount", result.getBigDecimal("Amount"));
                    payment.put("paymentMethod", result.getString("PaymentMethod"));
                    payment.put("note", result.getString("Note"));
                }
            }
        }
        if (payment == null) throw new ApiException(404, "PAYMENT_NOT_FOUND", "Payment not found");
        List<Map<String, Object>> allocations = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT BranchId, Amount FROM purchase.SupplierPaymentAllocations WHERE SupplierPaymentId = ? ORDER BY BranchId")) {
            statement.setLong(1, paymentId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Map<String, Object> allocation = new LinkedHashMap<>();
                    allocation.put("branchId", result.getInt("BranchId"));
                    allocation.put("amount", result.getBigDecimal("Amount"));
                    allocations.add(allocation);
                }
            }
        }
        payment.put("allocations", allocations);
        return payment;
    }

    public Page<Map<String, Object>> listPayments(Integer supplierId, Integer branchId,
                                                  LocalDate from, LocalDate to, int page, int size) throws SQLException {
        List<Object> parameters = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (supplierId != null) {
            where.append(" AND p.SupplierId = ?");
            parameters.add(supplierId);
        }
        if (from != null) {
            where.append(" AND p.PaymentDate >= ?");
            parameters.add(Timestamp.valueOf(from.atStartOfDay()));
        }
        if (to != null) {
            where.append(" AND p.PaymentDate < ?");
            parameters.add(Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
        }
        String source = " FROM purchase.SupplierPayments p LEFT JOIN purchase.SupplierPaymentAllocations a " +
                "ON a.SupplierPaymentId = p.SupplierPaymentId";
        if (branchId != null) {
            where.append(" AND (a.BranchId = ? OR (a.SupplierPaymentId IS NULL AND p.BranchId = ?))");
            parameters.add(branchId);
            parameters.add(branchId);
        }
        int total;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(DISTINCT p.SupplierPaymentId)" + source + where)) {
            bind(statement, parameters);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                total = result.getInt(1);
            }
        }
        List<Map<String, Object>> items = new ArrayList<>();
        String scopedAmount = branchId == null ? "MAX(p.Amount)" :
                "SUM(CASE WHEN a.BranchId = ? THEN a.Amount " +
                        "WHEN a.SupplierPaymentId IS NULL AND p.BranchId = ? THEN p.Amount ELSE 0 END)";
        String sql = "SELECT p.SupplierPaymentId, p.PaymentCode, p.SupplierId, p.BranchId, p.PaidBy, p.PaymentDate, " +
                "p.Amount, p.PaymentMethod, p.Note, " + scopedAmount + " AS ScopedAmount " +
                source + where + " GROUP BY p.SupplierPaymentId, p.PaymentCode, p.SupplierId, p.BranchId, p.PaidBy, " +
                "p.PaymentDate, p.Amount, p.PaymentMethod, p.Note ORDER BY p.PaymentDate DESC, p.SupplierPaymentId DESC " +
                "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            List<Object> values = new ArrayList<>();
            if (branchId != null) {
                values.add(branchId);
                values.add(branchId);
            }
            values.addAll(parameters);
            values.add((page - 1) * size);
            values.add(size);
            bind(statement, values);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("paymentId", result.getLong("SupplierPaymentId"));
                    item.put("paymentCode", result.getString("PaymentCode"));
                    item.put("supplierId", result.getInt("SupplierId"));
                    int itemBranchId = result.getInt("BranchId");
                    item.put("branchId", result.wasNull() ? null : itemBranchId);
                    item.put("paidBy", result.getInt("PaidBy"));
                    item.put("paymentDate", result.getTimestamp("PaymentDate").toInstant().toString());
                    item.put("amount", result.getBigDecimal("ScopedAmount"));
                    item.put("paymentMethod", result.getString("PaymentMethod"));
                    item.put("note", result.getString("Note"));
                    items.add(item);
                }
            }
        }
        return new Page<>(items, total, page, size);
    }

    public Map<String, Object> getPayment(long paymentId, Integer branchId) throws SQLException {
        try (Connection connection = database.getConnection()) {
            Map<String, Object> payment = findPaymentById(connection, paymentId);
            if (branchId != null) {
                List<Map<String, Object>> scoped = new ArrayList<>();
                BigDecimal total = BigDecimal.ZERO;
                Object allocationRows = payment.get("allocations");
                if (!(allocationRows instanceof List<?>)) throw new SQLException("Payment allocation data is invalid");
                for (Object row : (List<?>) allocationRows) {
                    if (!(row instanceof Map<?, ?>)) throw new SQLException("Payment allocation data is invalid");
                    Map<?, ?> allocation = (Map<?, ?>) row;
                    if (branchId.equals(allocation.get("branchId"))) {
                        Map<String, Object> scopedAllocation = new LinkedHashMap<>();
                        scopedAllocation.put("branchId", allocation.get("branchId"));
                        scopedAllocation.put("amount", allocation.get("amount"));
                        scoped.add(scopedAllocation);
                        total = total.add((BigDecimal) allocation.get("amount"));
                    }
                }
                if (scoped.isEmpty()) throw new ApiException(404, "PAYMENT_NOT_FOUND", "Payment not found");
                payment.put("allocations", scoped);
                payment.put("amount", total);
            }
            return payment;
        }
    }

    public BigDecimal referenceUnitCost(int drugId, Integer supplierId) throws SQLException {
        String base = "SELECT SUM(d.QuantityBase * d.UnitCostBase) / NULLIF(SUM(d.QuantityBase), 0) AS AverageCost " +
                "FROM purchase.PurchaseReceiptDetails d JOIN purchase.PurchaseReceipts r ON r.PurchaseReceiptId = d.PurchaseReceiptId " +
                "WHERE r.Status = 'APPROVED' AND d.DrugId = ?";
        try (Connection connection = database.getConnection()) {
            if (supplierId != null) {
                try (PreparedStatement statement = connection.prepareStatement(base + " AND r.SupplierId = ?")) {
                    statement.setInt(1, drugId);
                    statement.setInt(2, supplierId);
                    try (ResultSet result = statement.executeQuery()) {
                        result.next();
                        BigDecimal average = result.getBigDecimal("AverageCost");
                        if (average != null) return average;
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(base)) {
                statement.setInt(1, drugId);
                try (ResultSet result = statement.executeQuery()) {
                    result.next();
                    return result.getBigDecimal("AverageCost");
                }
            }
        }
    }

    private void addDateRange(StringBuilder sql, String column, LocalDate from, LocalDate to, List<Object> parameters) {
        if (from != null) {
            sql.append(" AND ").append(column).append(" >= ?");
            parameters.add(Timestamp.valueOf(from.atStartOfDay()));
        }
        if (to != null) {
            sql.append(" AND ").append(column).append(" < ?");
            parameters.add(Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
        }
    }

    private Map<String, Object> readDebt(ResultSet result) throws SQLException {
        Map<String, Object> debt = new LinkedHashMap<>();
        debt.put("supplierId", result.getInt("SupplierId"));
        int branchId = result.getInt("BranchId");
        debt.put("branchId", result.wasNull() ? null : branchId);
        BigDecimal purchased = result.getBigDecimal("Purchased");
        BigDecimal returned = result.getBigDecimal("Returned");
        BigDecimal paid = result.getBigDecimal("Paid");
        BigDecimal outstanding = result.getBigDecimal("Outstanding");
        debt.put("purchasedAmount", purchased);
        debt.put("returnedAmount", returned);
        debt.put("paidAmount", paid);
        debt.put("outstandingAmount", outstanding);
        debt.put("status", result.getString("DebtStatus"));
        return debt;
    }

    private void bind(PreparedStatement statement, List<Object> values) throws SQLException {
        for (int i = 0; i < values.size(); i++) {
            Object value = values.get(i);
            if (value instanceof Integer) statement.setInt(i + 1, (Integer) value);
            else if (value instanceof Timestamp) statement.setTimestamp(i + 1, (Timestamp) value);
            else if (value instanceof Date) statement.setDate(i + 1, (Date) value);
            else statement.setObject(i + 1, value);
        }
    }

    private static final class DebtQuery {
        private final String sql;
        private final String countSql;
        private final List<Object> parameters;

        private DebtQuery(String sql, String countSql, List<Object> parameters) {
            this.sql = sql;
            this.countSql = countSql;
            this.parameters = parameters;
        }
    }

    public static final class Page<T> {
        public final List<T> items;
        public final int total;
        public final int page;
        public final int size;

        public Page(List<T> items, int total, int page, int size) {
            this.items = items;
            this.total = total;
            this.page = page;
            this.size = size;
        }
    }

    public static class ApiException extends RuntimeException {
        public final int status;
        public final String code;

        public ApiException(int status, String code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }
    }
}
