# BE-32 to BE-35: Inventory JDBC Repository Conversion - Summary

## Completion Status: IN PROGRESS ⚠️

### Tasks Overview
- **BE-32**: StockTransferReceiveRepository (Already JDBC - SKIP) ✅
- **BE-33**: StocktakeRepository → JdbcStocktakeRepository (IN PROGRESS)
- **BE-34**: StockAdjustmentRepository → JdbcStockAdjustmentRepository (IN PROGRESS)
- **BE-35**: LowStockAlertRepository → JdbcLowStockAlertRepository (IN PROGRESS)

### Files Created
1. `docs/database/inventory_missing_tables.sql` - Missing DB schema (StockAdjustments, LowStockAlerts)
2. `inventory-service/app/repositories/adjustments/JdbcStockAdjustmentRepository.java` - NEEDS FIX
3. `inventory-service/app/repositories/stocktakes/JdbcStocktakeRepository.java` - NEEDS FIX
4. `inventory-service/app/repositories/alerts/JdbcLowStockAlertRepository.java` - NEEDS FIX

### Model Field Name Mismatches Found

#### StockAdjustment Model
- ❌ `getAdjustmentDate()` → ✅ `getCreatedAt()` (Instant)
- ❌ `setAdjustmentDate()` → ✅ `setCreatedAt()` (Instant)
- Has: `createdAt`, `approvedAt` (both Instant)

#### StockAdjustmentItem Model
- ❌ `getOldQuantity()` → ✅ `getBeforeQuantity()`
- ❌ `getNewQuantity()` → ✅ `getAfterQuantity()`
- ❌ `getDeltaQuantity()` → ✅ `getAdjustmentQuantity()`
- ❌ `setOldQuantity()` → ✅ `setBeforeQuantity()`
- ❌ `setNewQuantity()` → ✅ `setAfterQuantity()`
- ❌ `setDeltaQuantity()` → ✅ `setAdjustmentQuantity()`

#### Stocktake Model
- ❌ `getStartedAt()` → ✅ `getCreatedAt()` (Instant)
- ❌ `getApprovedBy()` → ✅ `getCompletedBy()`
- ❌ `setStartedAt()` → ✅ `setCreatedAt()`
- ❌ `setApprovedBy()` → ✅ `setCompletedBy()`
- Has: `createdAt`, `completedAt` (both Instant)

#### StocktakeItem Model
- ❌ `getActualQuantity()` → ✅ `getCountedQuantity()` (Integer, nullable)
- ❌ `setActualQuantity()` → ✅ `setCountedQuantity()`

#### LowStockAlert Model
- Uses **Instant** for all timestamps (detectedAt, updatedAt, resolvedAt)
- ❌ LocalDateTime → ✅ Instant conversions needed
- Need: `Timestamp.from(instant)` and `rs.getTimestamp().toInstant()`

#### StockAdjustmentLedgerResponse.StockLedgerRecord
- Need to check actual field names in this nested class

### Database Schema Mapping

#### StockAdjustments Table → StockAdjustment Model
```
AdjustmentDate (DATETIME2) → createdAt (Instant)
ApprovedBy → approvedBy
```

#### StockAdjustmentDetails Table → StockAdjustmentItem Model
```
OldQuantity → beforeQuantity  
NewQuantity → afterQuantity
DeltaQuantity (computed) → adjustmentQuantity
```

#### Stocktakes Table → Stocktake Model
```
StartedAt (DATETIME2) → createdAt (Instant)
CompletedAt → completedAt
ApprovedBy → completedBy
```

#### StocktakeDetails Table → StocktakeItem Model
```
SystemQuantity → systemQuantity
ActualQuantity → countedQuantity (nullable)
```

### Next Steps
1. Read StockAdjustmentLedgerResponse.StockLedgerRecord to check field names
2. Fix all 3 JDBC repository files with correct field mappings
3. Handle Instant ↔ Timestamp conversions properly
4. Recompile and verify

### Instant ↔ Timestamp Conversion Pattern
```java
// Instant → Timestamp (for SQL insert/update)
Timestamp.from(instant)

// Timestamp → Instant (for reading from ResultSet)
rs.getTimestamp("column").toInstant()

// Nullable Instant handling
Instant value = rs.getTimestamp("column");
instant = (value == null) ? null : value.toInstant();
```
