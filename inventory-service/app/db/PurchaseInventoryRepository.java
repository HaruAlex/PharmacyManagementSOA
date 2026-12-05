package db;

import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Singleton
public class PurchaseInventoryRepository {
    private final Database database;

    @Inject
    public PurchaseInventoryRepository(Database database) {
        this.database = database;
    }

    public Lot getLot(long lotId) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT LotId,BranchId,DrugId,PurchaseReceiptDetailId,LotNumber,ManufactureDate,ExpiryDate,UnitCostBase " +
                             "FROM inventory.DrugLots WHERE LotId=?")) {
            statement.setLong(1, lotId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                Lot lot = new Lot();
                lot.id = result.getLong("LotId");
                lot.branchId = result.getInt("BranchId");
                lot.drugId = result.getInt("DrugId");
                long detailId = result.getLong("PurchaseReceiptDetailId");
                lot.purchaseReceiptDetailId = result.wasNull() ? null : detailId;
                lot.lotNumber = result.getString("LotNumber");
                lot.manufactureDate = result.getDate("ManufactureDate");
                lot.expiryDate = result.getDate("ExpiryDate");
                lot.unitCost = result.getBigDecimal("UnitCostBase");
                return lot;
            }
        }
    }

    public void receivePurchaseReceipt(long receiptId, int branchId, int actor, List<ReceiptLot> items)
            throws SQLException {
        List<ReceiptLot> groupedItems = groupReceiptItems(items);
        try (Connection connection = database.getConnection()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
            connection.setAutoCommit(false);
            try {
                if (alreadyApplied(connection, "PURCHASE_IN", "PURCHASE_RECEIPT", receiptId, groupedItems.size())) {
                    connection.commit();
                    return;
                }

                for (ReceiptLot item : groupedItems) {
                    long lotId = ensureLot(connection, branchId, item);
                    try (PreparedStatement update = connection.prepareStatement(
                            "UPDATE inventory.StockByLot SET QuantityBase=QuantityBase+?,UpdatedAt=SYSDATETIME() WHERE LotId=?")) {
                        update.setBigDecimal(1, item.quantity);
                        update.setLong(2, lotId);
                        if (update.executeUpdate() == 0) {
                            try (PreparedStatement insert = connection.prepareStatement(
                                    "INSERT INTO inventory.StockByLot(LotId,QuantityBase) VALUES(?,?)")) {
                                insert.setLong(1, lotId);
                                insert.setBigDecimal(2, item.quantity);
                                insert.executeUpdate();
                            }
                        }
                    }
                    insertLedger(connection, branchId, item.drugId, lotId, "PURCHASE_IN",
                            "PURCHASE_RECEIPT", receiptId, item.quantity, item.unitCost, actor,
                            "Approved purchase receipt");
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    public void confirmSupplierReturn(long returnId, int branchId, int actor, List<ReturnLot> items)
            throws SQLException {
        Map<Long, ReturnLot> groupedItems = new LinkedHashMap<>();
        for (ReturnLot item : items) {
            ReturnLot existing = groupedItems.get(item.lotId);
            if (existing == null) {
                groupedItems.put(item.lotId, item);
            } else {
                existing.quantity = existing.quantity.add(item.quantity);
                if (existing.unitCost.compareTo(item.unitCost) != 0) {
                    throw new IllegalArgumentException("Unit cost differs for the same lot");
                }
            }
        }
        try (Connection connection = database.getConnection()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
            connection.setAutoCommit(false);
            try {
                if (alreadyApplied(connection, "SUPPLIER_RETURN", "SUPPLIER_RETURN",
                        returnId, groupedItems.size())) {
                    connection.commit();
                    return;
                }

                for (ReturnLot item : groupedItems.values()) {
                    Lot lot = getLotForUpdate(connection, item.lotId);
                    if (lot == null) throw new SQLException("Lot not found", "23000");
                    if (lot.branchId != branchId) throw new SQLException("Lot belongs to another branch", "23000");
                    try (PreparedStatement update = connection.prepareStatement(
                            "UPDATE inventory.StockByLot SET QuantityBase=QuantityBase-?,UpdatedAt=SYSDATETIME() " +
                                    "WHERE LotId=? AND QuantityBase>=?")) {
                        update.setBigDecimal(1, item.quantity);
                        update.setLong(2, item.lotId);
                        update.setBigDecimal(3, item.quantity);
                        if (update.executeUpdate() != 1) {
                            throw new SQLException("Return quantity exceeds available stock", "23000");
                        }
                    }
                    insertLedger(connection, branchId, lot.drugId, item.lotId, "SUPPLIER_RETURN",
                            "SUPPLIER_RETURN", returnId, item.quantity.negate(), item.unitCost, actor,
                            "Supplier return confirmed");
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    private boolean alreadyApplied(Connection connection, String transactionType, String referenceType,
                                   long referenceId, int expectedRows) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM inventory.StockLedger WITH (UPDLOCK,HOLDLOCK) " +
                        "WHERE TransactionType=? AND ReferenceType=? AND ReferenceId=?")) {
            statement.setString(1, transactionType);
            statement.setString(2, referenceType);
            statement.setLong(3, referenceId);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                int existingRows = result.getInt(1);
                if (existingRows == 0) return false;
                if (existingRows != expectedRows) {
                    throw new SQLException("Existing inventory movement does not match the request", "23000");
                }
                return true;
            }
        }
    }

    private long ensureLot(Connection connection, int branchId, ReceiptLot item) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT LotId,ManufactureDate,ExpiryDate,UnitCostBase FROM inventory.DrugLots " +
                        "WITH (UPDLOCK,HOLDLOCK) WHERE BranchId=? AND DrugId=? AND LotNumber=?")) {
            statement.setInt(1, branchId);
            statement.setInt(2, item.drugId);
            statement.setString(3, item.lotNumber);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    if (!Objects.equals(result.getDate("ManufactureDate"), item.manufactureDate)
                            || !Objects.equals(result.getDate("ExpiryDate"), item.expiryDate)
                            || result.getBigDecimal("UnitCostBase").compareTo(item.unitCost) != 0) {
                        throw new SQLException("Lot number already exists with different dates or cost", "23000");
                    }
                    return result.getLong("LotId");
                }
            }
        }
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO inventory.DrugLots(BranchId,DrugId,PurchaseReceiptDetailId,LotNumber," +
                        "ManufactureDate,ExpiryDate,UnitCostBase) VALUES(?,?,?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, branchId);
            statement.setInt(2, item.drugId);
            statement.setLong(3, item.purchaseReceiptDetailId);
            statement.setString(4, item.lotNumber);
            if (item.manufactureDate == null) statement.setNull(5, Types.DATE);
            else statement.setDate(5, item.manufactureDate);
            statement.setDate(6, item.expiryDate);
            statement.setBigDecimal(7, item.unitCost);
            statement.executeUpdate();
            try (ResultSet result = statement.getGeneratedKeys()) {
                if (!result.next()) throw new SQLException("Unable to create inventory lot");
                return result.getLong(1);
            }
        }
    }

    private Lot getLotForUpdate(Connection connection, long lotId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT LotId,BranchId,DrugId FROM inventory.DrugLots WITH (UPDLOCK,HOLDLOCK) WHERE LotId=?")) {
            statement.setLong(1, lotId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                Lot lot = new Lot();
                lot.id = result.getLong("LotId");
                lot.branchId = result.getInt("BranchId");
                lot.drugId = result.getInt("DrugId");
                return lot;
            }
        }
    }

    private void insertLedger(Connection connection, int branchId, int drugId, long lotId,
                              String transactionType, String referenceType, long referenceId,
                              BigDecimal quantity, BigDecimal unitCost, int actor, String note)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO inventory.StockLedger(BranchId,DrugId,LotId,TransactionType,ReferenceType," +
                        "ReferenceId,QuantityChange,UnitCostBase,CreatedBy,Note) VALUES(?,?,?,?,?,?,?,?,?,?)")) {
            statement.setInt(1, branchId);
            statement.setInt(2, drugId);
            statement.setLong(3, lotId);
            statement.setString(4, transactionType);
            statement.setString(5, referenceType);
            statement.setLong(6, referenceId);
            statement.setBigDecimal(7, quantity);
            statement.setBigDecimal(8, unitCost);
            statement.setInt(9, actor);
            statement.setString(10, note);
            statement.executeUpdate();
        }
    }

    private List<ReceiptLot> groupReceiptItems(List<ReceiptLot> items) {
        Map<String, ReceiptLot> grouped = new LinkedHashMap<>();
        for (ReceiptLot item : items) {
            String key = item.drugId + "\u0000" + item.lotNumber;
            ReceiptLot existing = grouped.get(key);
            if (existing == null) {
                grouped.put(key, item);
            } else {
                if (!Objects.equals(existing.manufactureDate, item.manufactureDate)
                        || !Objects.equals(existing.expiryDate, item.expiryDate)
                        || existing.unitCost.compareTo(item.unitCost) != 0) {
                    throw new IllegalArgumentException("Lot details must have matching dates and cost");
                }
                existing.quantity = existing.quantity.add(item.quantity);
            }
        }
        return new ArrayList<>(grouped.values());
    }

    public static class Lot {
        public long id;
        public int branchId;
        public int drugId;
        public Long purchaseReceiptDetailId;
        public String lotNumber;
        public Date manufactureDate;
        public Date expiryDate;
        public BigDecimal unitCost;
    }

    public static class ReceiptLot {
        public long purchaseReceiptDetailId;
        public int drugId;
        public String lotNumber;
        public Date manufactureDate;
        public Date expiryDate;
        public BigDecimal quantity;
        public BigDecimal unitCost;
    }

    public static class ReturnLot {
        public long lotId;
        public BigDecimal quantity;
        public BigDecimal unitCost;
    }
}
