package repositories.returns;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import models.returns.SalesReturnLineRequest;
import models.returns.SalesReturnLineResult;
import models.returns.SalesReturnRequest;
import models.returns.SalesReturnResponse;
import models.returns.StockLedgerEntry;
import play.db.Database;

@Singleton
public class JdbcSalesReturnRepository implements SalesReturnRepository {

    private static final String REFERENCE_TYPE = "SALES_RETURN";

    private final Database database;

    @Inject
    public JdbcSalesReturnRepository(Database database) {
        this.database = database;
    }

    @Override
    public SalesReturnResponse processSalesReturn(SalesReturnRequest request) {
        long invoiceId = Long.parseLong(request.getSalesOrderId().trim());
        int actorId = Integer.parseInt(request.getPerformedBy().trim());
        String returnCode = request.getReturnCode().trim();
        String reason = request.getNote().trim();

        return inTransaction(connection -> {
            acquireLock(connection, "inventory-sales-return-code-" + returnCode);
            ExistingReturn existing = findExistingReturn(connection, returnCode);
            if (existing == null) {
                throw new IllegalArgumentException("Sales return does not exist");
            }
            verifyHeader(existing, invoiceId, reason, request.getBranchId());

            acquireLock(connection, "inventory-sales-return-invoice-" + invoiceId);
            InvoiceRecord invoice = findInvoice(connection, invoiceId);
            if (invoice.branchId != request.getBranchId()) {
                throw new IllegalArgumentException("Invoice does not belong to the requested branch");
            }
            if (!"COMPLETED".equals(invoice.status) || !"PAID".equals(invoice.paymentStatus)) {
                throw new IllegalArgumentException("Returns require a paid, completed invoice");
            }

            List<ReturnAllocation> allocations = loadAndValidateReturnLines(
                    connection, existing, invoice, request.getItems());
            List<StockLedgerEntry> priorEntries = loadResponse(connection, existing, true).getLedgerEntries();
            if (!priorEntries.isEmpty()) {
                verifyLedgerReplay(allocations, priorEntries);
                return loadResponse(connection, existing, true);
            }
            if (!"DRAFT".equals(existing.status)) {
                throw new SalesReturnConflictException(
                        "Approved return has no matching Inventory ledger entries");
            }

            List<SalesReturnLineResult> results = new ArrayList<>();
            List<StockLedgerEntry> ledgers = new ArrayList<>();
            BigDecimal totalQuantity = BigDecimal.ZERO;
            Instant processedAt = Instant.now();

            for (ReturnAllocation allocation : allocations) {
                BigDecimal balanceBefore = getStockQuantity(connection, allocation.lotId);
                BigDecimal balanceAfter = balanceBefore.add(allocation.quantity);
                updateStock(connection, allocation.lotId, allocation.quantity);
                long ledgerId = insertLedger(
                        connection, invoice, actorId, returnCode, allocation,
                        balanceBefore, balanceAfter, processedAt);

                String externalLedgerId = "LDG-" + ledgerId;
                StockLedgerEntry ledger = new StockLedgerEntry(
                        externalLedgerId, "SALE_RETURN", REFERENCE_TYPE, String.valueOf(invoiceId),
                        invoice.branchId, allocation.drugId, allocation.drugCode, allocation.drugName,
                        allocation.lotNumber, allocation.quantity, balanceBefore, balanceAfter,
                        allocation.unitCost, String.valueOf(actorId), processedAt,
                        ledgerNote(returnCode, allocation, balanceBefore, balanceAfter));
                ledgers.add(ledger);
                results.add(new SalesReturnLineResult(
                        allocation.invoiceDetailLotId, allocation.drugId, allocation.drugCode,
                        allocation.drugName, allocation.lotNumber, allocation.quantity,
                        balanceBefore, balanceAfter, externalLedgerId));
                totalQuantity = totalQuantity.add(allocation.quantity);
            }

            return new SalesReturnResponse(
                    returnCode, String.valueOf(invoiceId), invoice.branchId, "COMPLETED",
                    false, totalQuantity, processedAt, results, ledgers);
        });
    }

    @Override
    public List<StockLedgerEntry> findLedgerByReferenceId(String referenceId) {
        long invoiceId;
        try {
            invoiceId = Long.parseLong(referenceId.trim());
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("referenceId must be a positive invoice ID", e);
        }
        if (invoiceId <= 0) {
            throw new IllegalArgumentException("referenceId must be a positive invoice ID");
        }

        String sql = "SELECT l.StockLedgerId, l.TransactionType, l.ReferenceType, l.ReferenceId, " +
                "l.BranchId, l.DrugId, d.DrugCode, d.DrugName, lot.LotNumber, l.QuantityChange, " +
                "l.UnitCostBase, l.CreatedBy, l.CreatedAt, l.Note " +
                "FROM inventory.StockLedger l " +
                "JOIN inventory.DrugLots lot ON lot.LotId = l.LotId " +
                "JOIN catalog.Drugs d ON d.DrugId = l.DrugId " +
                "WHERE l.ReferenceType = ? AND l.ReferenceId = ? ORDER BY l.StockLedgerId";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, REFERENCE_TYPE);
            statement.setLong(2, invoiceId);
            try (ResultSet rows = statement.executeQuery()) {
                List<StockLedgerEntry> entries = new ArrayList<>();
                while (rows.next()) {
                    entries.add(mapLedger(rows));
                }
                return entries;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not read Sales return ledger", e);
        }
    }

    private List<ReturnAllocation> loadAndValidateReturnLines(
            Connection connection,
            ExistingReturn existing,
            InvoiceRecord invoice,
            List<SalesReturnLineRequest> requestedLines) throws SQLException {
        Map<Long, BigDecimal> requested = new HashMap<>();
        for (SalesReturnLineRequest line : requestedLines) {
            requested.put(line.getInvoiceDetailLotId(), line.getQuantityBase());
        }

        String sql = "SELECT rd.InvoiceDetailLotId, rd.QuantityBase AS ReturnQuantity, rd.RefundAmount, " +
                "il.LotId, il.QuantityBase AS SoldLotQuantity, il.CostBaseAtSale, " +
                "lot.BranchId AS LotBranchId, lot.DrugId AS LotDrugId, lot.LotNumber, lot.ExpiryDate, " +
                "detail.InvoiceId, detail.DrugId, d.DrugCode, d.DrugName, " +
                "detail.QuantityBase AS LineQuantityBase, detail.LineTotal, " +
                "COALESCE(inv.PromotionPercent, 0) AS PromotionPercent, " +
                "COALESCE((SELECT SUM(other.QuantityBase) " +
                "FROM sales.SalesReturnDetails other WITH (UPDLOCK, HOLDLOCK) " +
                "JOIN sales.SalesReturns otherReturn WITH (UPDLOCK, HOLDLOCK) " +
                "ON otherReturn.SalesReturnId = other.SalesReturnId " +
                "WHERE other.InvoiceDetailLotId = rd.InvoiceDetailLotId " +
                "AND otherReturn.Status IN ('DRAFT','APPROVED') " +
                "AND otherReturn.SalesReturnId <> ?), 0) AS PreviouslyReturned " +
                "FROM sales.SalesReturnDetails rd WITH (UPDLOCK, HOLDLOCK) " +
                "JOIN sales.InvoiceDetailLots il WITH (UPDLOCK, HOLDLOCK) " +
                "ON il.InvoiceDetailLotId = rd.InvoiceDetailLotId " +
                "JOIN sales.InvoiceDetails detail WITH (UPDLOCK, HOLDLOCK) " +
                "ON detail.InvoiceDetailId = il.InvoiceDetailId " +
                "JOIN sales.Invoices inv WITH (UPDLOCK, HOLDLOCK) ON inv.InvoiceId = detail.InvoiceId " +
                "JOIN inventory.DrugLots lot WITH (UPDLOCK, HOLDLOCK) ON lot.LotId = il.LotId " +
                "JOIN catalog.Drugs d ON d.DrugId = detail.DrugId " +
                "WHERE rd.SalesReturnId = ? ORDER BY rd.InvoiceDetailLotId";

        List<ReturnAllocation> allocations = new ArrayList<>();
        BigDecimal currentRefund = BigDecimal.ZERO;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, existing.salesReturnId);
            statement.setLong(2, existing.salesReturnId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    ReturnAllocation allocation = new ReturnAllocation();
                    allocation.invoiceDetailLotId = rows.getLong("InvoiceDetailLotId");
                    allocation.quantity = rows.getBigDecimal("ReturnQuantity").setScale(2);
                    BigDecimal requestedQuantity = requested.remove(allocation.invoiceDetailLotId);
                    if (requestedQuantity == null || requestedQuantity.compareTo(allocation.quantity) != 0) {
                        throw new IllegalArgumentException(
                                "Request return lines must match the saved Sales return details");
                    }

                    long detailInvoiceId = rows.getLong("InvoiceId");
                    long detailDrugId = rows.getLong("DrugId");
                    allocation.lotId = rows.getLong("LotId");
                    allocation.drugId = detailDrugId;
                    allocation.drugCode = rows.getString("DrugCode");
                    allocation.drugName = rows.getString("DrugName");
                    allocation.lotNumber = rows.getString("LotNumber");
                    allocation.expiryDate = rows.getDate("ExpiryDate").toLocalDate();
                    allocation.soldQuantity = rows.getBigDecimal("SoldLotQuantity");
                    allocation.previouslyReturned = rows.getBigDecimal("PreviouslyReturned");
                    allocation.lineQuantityBase = rows.getBigDecimal("LineQuantityBase");
                    allocation.lineTotal = rows.getBigDecimal("LineTotal");
                    allocation.unitCost = rows.getBigDecimal("CostBaseAtSale");

                    if (detailInvoiceId != invoice.invoiceId
                            || rows.getInt("LotBranchId") != invoice.branchId
                            || rows.getLong("LotDrugId") != detailDrugId) {
                        throw new IllegalArgumentException(
                                "Return detail lot must belong to the invoice branch and drug");
                    }
                    if (allocation.expiryDate.isBefore(LocalDate.now(ZoneOffset.UTC))) {
                        throw new IllegalArgumentException(
                                "Cannot return an expired lot: " + allocation.lotNumber);
                    }
                    if (allocation.previouslyReturned.add(allocation.quantity)
                            .compareTo(allocation.soldQuantity) > 0) {
                        throw new IllegalArgumentException(
                                "Return quantity exceeds the unreturned quantity sold from this lot");
                    }

                    BigDecimal promotionPercent = rows.getBigDecimal("PromotionPercent");
                    BigDecimal promotionFactor = BigDecimal.ONE.subtract(
                            promotionPercent.divide(BigDecimal.valueOf(100), 8, RoundingMode.HALF_UP));
                    allocation.refundAmount = allocation.lineTotal
                            .divide(allocation.lineQuantityBase, 8, RoundingMode.HALF_UP)
                            .multiply(allocation.quantity)
                            .multiply(promotionFactor)
                            .setScale(2, RoundingMode.HALF_UP);
                    BigDecimal persistedRefund = rows.getBigDecimal("RefundAmount");
                    if (persistedRefund == null || persistedRefund.compareTo(allocation.refundAmount) != 0) {
                        throw new SalesReturnConflictException(
                                "Saved return refund does not match the invoice price");
                    }
                    currentRefund = currentRefund.add(allocation.refundAmount);
                    allocations.add(allocation);
                }
            }
        }
        if (allocations.isEmpty() || !requested.isEmpty()) {
            throw new IllegalArgumentException("Sales return must contain saved return details");
        }

        BigDecimal priorInvoiceRefund = getPriorInvoiceRefund(
                connection, invoice.invoiceId, existing.salesReturnId);
        if (priorInvoiceRefund.add(currentRefund).compareTo(invoice.totalAmount) > 0) {
            throw new IllegalArgumentException("Total refunds cannot exceed the invoice total");
        }
        return allocations;
    }

    private BigDecimal getPriorInvoiceRefund(Connection connection, long invoiceId, long salesReturnId)
            throws SQLException {
        String sql = "SELECT COALESCE(SUM(rd.RefundAmount), 0) " +
                "FROM sales.SalesReturnDetails rd WITH (UPDLOCK, HOLDLOCK) " +
                "JOIN sales.SalesReturns ret WITH (UPDLOCK, HOLDLOCK) " +
                "ON ret.SalesReturnId = rd.SalesReturnId " +
                "JOIN sales.InvoiceDetailLots il ON il.InvoiceDetailLotId = rd.InvoiceDetailLotId " +
                "JOIN sales.InvoiceDetails detail ON detail.InvoiceDetailId = il.InvoiceDetailId " +
                "WHERE detail.InvoiceId = ? AND ret.Status IN ('DRAFT','APPROVED') " +
                "AND ret.SalesReturnId <> ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, invoiceId);
            statement.setLong(2, salesReturnId);
            try (ResultSet row = statement.executeQuery()) {
                row.next();
                return row.getBigDecimal(1);
            }
        }
    }

    private long insertLedger(
            Connection connection,
            InvoiceRecord invoice,
            int actorId,
            String returnCode,
            ReturnAllocation allocation,
            BigDecimal balanceBefore,
            BigDecimal balanceAfter,
            Instant processedAt) throws SQLException {
        String sql = "INSERT INTO inventory.StockLedger " +
                "(BranchId, DrugId, LotId, TransactionType, ReferenceType, ReferenceId, " +
                "QuantityChange, UnitCostBase, CreatedBy, CreatedAt, Note) " +
                "VALUES (?, ?, ?, 'SALE_RETURN', ?, ?, ?, ?, ?, ?, ?)";
        String note = ledgerNote(returnCode, allocation, balanceBefore, balanceAfter);
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, invoice.branchId);
            statement.setLong(2, allocation.drugId);
            statement.setLong(3, allocation.lotId);
            statement.setString(4, REFERENCE_TYPE);
            statement.setLong(5, invoice.invoiceId);
            statement.setBigDecimal(6, allocation.quantity);
            statement.setBigDecimal(7, allocation.unitCost);
            statement.setInt(8, actorId);
            statement.setTimestamp(9, Timestamp.from(processedAt));
            statement.setString(10, note);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new IllegalStateException("StockLedgerId was not generated");
                return keys.getLong(1);
            }
        }
    }

    private String ledgerNote(
            String returnCode, ReturnAllocation allocation, BigDecimal balanceBefore, BigDecimal balanceAfter) {
        return "RETURN_CODE=" + returnCode
                + ";RETURN_DETAIL_LOT_ID=" + allocation.invoiceDetailLotId
                + ";BALANCE_BEFORE=" + balanceBefore.toPlainString()
                + ";BALANCE_AFTER=" + balanceAfter.toPlainString();
    }

    private BigDecimal getStockQuantity(Connection connection, long lotId) throws SQLException {
        String sql = "SELECT QuantityBase FROM inventory.StockByLot WITH (UPDLOCK, ROWLOCK) WHERE LotId = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, lotId);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) throw new IllegalArgumentException("No stock record exists for lot " + lotId);
                return row.getBigDecimal(1);
            }
        }
    }

    private void updateStock(Connection connection, long lotId, BigDecimal quantity) throws SQLException {
        String sql = "UPDATE inventory.StockByLot " +
                "SET QuantityBase = QuantityBase + ?, UpdatedAt = SYSDATETIME() WHERE LotId = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, quantity);
            statement.setLong(2, lotId);
            if (statement.executeUpdate() != 1) {
                throw new SalesReturnConflictException("Stock row changed while applying Sales return");
            }
        }
    }

    private ExistingReturn findExistingReturn(Connection connection, String returnCode) throws SQLException {
        String sql = "SELECT r.SalesReturnId, r.InvoiceId, r.Reason, r.ReturnDate, r.Status, i.BranchId " +
                "FROM sales.SalesReturns r WITH (UPDLOCK, HOLDLOCK) " +
                "JOIN sales.Invoices i WITH (UPDLOCK, HOLDLOCK) ON i.InvoiceId = r.InvoiceId " +
                "WHERE r.ReturnCode = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, returnCode);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) return null;
                ExistingReturn existing = new ExistingReturn();
                existing.salesReturnId = row.getLong("SalesReturnId");
                existing.invoiceId = row.getLong("InvoiceId");
                existing.reason = row.getString("Reason");
                existing.returnCode = returnCode;
                existing.returnDate = row.getTimestamp("ReturnDate").toInstant();
                existing.status = row.getString("Status");
                existing.branchId = row.getInt("BranchId");
                return existing;
            }
        }
    }

    private void verifyHeader(
            ExistingReturn existing, long invoiceId, String reason, int branchId) {
        if (existing.invoiceId != invoiceId
                || existing.branchId != branchId || !existing.reason.equals(reason)) {
            throw new SalesReturnConflictException("returnCode was already used for a different return");
        }
    }

    private void verifyLedgerReplay(
            List<ReturnAllocation> allocations, List<StockLedgerEntry> ledgerEntries) {
        Map<Long, BigDecimal> expected = new HashMap<>();
        for (ReturnAllocation allocation : allocations) {
            expected.put(allocation.invoiceDetailLotId, allocation.quantity);
        }
        Map<Long, BigDecimal> actual = new HashMap<>();
        for (StockLedgerEntry entry : ledgerEntries) {
            Long detailLotId = noteLong(entry.getNote(), "RETURN_DETAIL_LOT_ID");
            if (detailLotId == null || actual.put(detailLotId, entry.getQuantityDelta()) != null) {
                throw new SalesReturnConflictException("Existing return ledger does not match its saved details");
            }
        }
        if (expected.size() != actual.size()) {
            throw new SalesReturnConflictException("Existing return ledger does not match its saved details");
        }
        for (Map.Entry<Long, BigDecimal> expectedLine : expected.entrySet()) {
            BigDecimal actualQuantity = actual.get(expectedLine.getKey());
            if (actualQuantity == null || actualQuantity.compareTo(expectedLine.getValue()) != 0) {
                throw new SalesReturnConflictException("Existing return ledger does not match its saved details");
            }
        }
    }

    private SalesReturnResponse loadResponse(
            Connection connection, ExistingReturn existing, boolean replayed) throws SQLException {
        String sql = "SELECT l.StockLedgerId, l.TransactionType, l.ReferenceType, l.ReferenceId, " +
                "l.BranchId, l.DrugId, d.DrugCode, d.DrugName, lot.LotNumber, l.QuantityChange, " +
                "l.UnitCostBase, l.CreatedBy, l.CreatedAt, l.Note " +
                "FROM inventory.StockLedger l " +
                "JOIN inventory.DrugLots lot ON lot.LotId = l.LotId " +
                "JOIN catalog.Drugs d ON d.DrugId = l.DrugId " +
                "WHERE l.ReferenceType = ? AND l.ReferenceId = ? AND l.Note LIKE ? " +
                "ORDER BY l.StockLedgerId";
        List<StockLedgerEntry> ledgers = new ArrayList<>();
        List<SalesReturnLineResult> lines = new ArrayList<>();
        BigDecimal totalQuantity = BigDecimal.ZERO;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, REFERENCE_TYPE);
            statement.setLong(2, existing.invoiceId);
            statement.setString(3, "RETURN_CODE=" + existing.returnCode + ";%");
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    StockLedgerEntry ledger = mapLedger(rows);
                    ledgers.add(ledger);
                    lines.add(new SalesReturnLineResult(
                            noteLong(ledger.getNote(), "RETURN_DETAIL_LOT_ID"),
                            ledger.getDrugId(), ledger.getDrugCode(), ledger.getDrugName(),
                            ledger.getLotNumber(), ledger.getQuantityDelta(),
                            ledger.getBalanceBefore(), ledger.getBalanceAfter(), ledger.getLedgerId()));
                    totalQuantity = totalQuantity.add(ledger.getQuantityDelta());
                }
            }
        }
        return new SalesReturnResponse(
                existing.returnCode, String.valueOf(existing.invoiceId), existing.branchId,
                "COMPLETED", replayed, totalQuantity, existing.returnDate, lines, ledgers);
    }

    private StockLedgerEntry mapLedger(ResultSet row) throws SQLException {
        String note = row.getString("Note");
        BigDecimal balanceBefore = noteDecimal(note, "BALANCE_BEFORE");
        BigDecimal balanceAfter = noteDecimal(note, "BALANCE_AFTER");
        BigDecimal cost = row.getBigDecimal("UnitCostBase");
        int actorId = row.getInt("CreatedBy");
        String actor = row.wasNull() ? null : String.valueOf(actorId);
        return new StockLedgerEntry(
                "LDG-" + row.getLong("StockLedgerId"),
                row.getString("TransactionType"),
                row.getString("ReferenceType"),
                String.valueOf(row.getLong("ReferenceId")),
                row.getInt("BranchId"),
                row.getLong("DrugId"),
                row.getString("DrugCode"),
                row.getString("DrugName"),
                row.getString("LotNumber"),
                row.getBigDecimal("QuantityChange"),
                balanceBefore,
                balanceAfter,
                cost,
                actor,
                row.getTimestamp("CreatedAt").toInstant(),
                note);
    }

    private BigDecimal noteDecimal(String note, String name) {
        String value = noteValue(note, name);
        return value == null ? null : new BigDecimal(value);
    }

    private Long noteLong(String note, String name) {
        String value = noteValue(note, name);
        return value == null ? null : Long.valueOf(value);
    }

    private String noteValue(String note, String name) {
        String prefix = name + "=";
        if (note == null) return null;
        for (String part : note.split(";")) {
            if (part.startsWith(prefix)) return part.substring(prefix.length());
        }
        return null;
    }

    private InvoiceRecord findInvoice(Connection connection, long invoiceId) throws SQLException {
        String sql = "SELECT InvoiceId, BranchId, Status, PaymentStatus, TotalAmount " +
                "FROM sales.Invoices WITH (UPDLOCK, HOLDLOCK) WHERE InvoiceId = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, invoiceId);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) throw new IllegalArgumentException("Invoice does not exist");
                InvoiceRecord invoice = new InvoiceRecord();
                invoice.invoiceId = row.getLong("InvoiceId");
                invoice.branchId = row.getInt("BranchId");
                invoice.status = row.getString("Status");
                invoice.paymentStatus = row.getString("PaymentStatus");
                invoice.totalAmount = row.getBigDecimal("TotalAmount");
                return invoice;
            }
        }
    }

    private void acquireLock(Connection connection, String resource) throws SQLException {
        String sql = "DECLARE @result int; " +
                "EXEC @result = sys.sp_getapplock @Resource = ?, @LockMode = 'Exclusive', " +
                "@LockOwner = 'Transaction', @LockTimeout = 10000; SELECT @result";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, resource);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next() || row.getInt(1) < 0) {
                    throw new SalesReturnConflictException("Could not lock Sales return transaction");
                }
            }
        }
    }

    private <T> T inTransaction(SqlWork<T> work) {
        try (Connection connection = database.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            int previousIsolation = connection.getTransactionIsolation();
            connection.setAutoCommit(false);
            connection.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (Exception e) {
                connection.rollback();
                if (e instanceof RuntimeException) throw (RuntimeException) e;
                throw new IllegalStateException("Sales return transaction failed", e);
            } finally {
                connection.setTransactionIsolation(previousIsolation);
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Sales return database operation failed", e);
        }
    }

    @FunctionalInterface
    private interface SqlWork<T> {
        T run(Connection connection) throws Exception;
    }

    private static final class InvoiceRecord {
        private long invoiceId;
        private int branchId;
        private String status;
        private String paymentStatus;
        private BigDecimal totalAmount;
    }

    private static final class ExistingReturn {
        private long salesReturnId;
        private long invoiceId;
        private String reason;
        private String returnCode;
        private String status;
        private Instant returnDate;
        private int branchId;
    }

    private static final class ReturnAllocation {
        private long invoiceDetailLotId;
        private long lotId;
        private long drugId;
        private String drugCode;
        private String drugName;
        private String lotNumber;
        private LocalDate expiryDate;
        private BigDecimal quantity;
        private BigDecimal soldQuantity;
        private BigDecimal previouslyReturned;
        private BigDecimal lineQuantityBase;
        private BigDecimal lineTotal;
        private BigDecimal refundAmount;
        private BigDecimal unitCost;
    }
}
