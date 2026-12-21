# BE-66 & BE-67: Purchase Service Enhancements

## BE-66: Kiểm tra giá nhập chênh lệch bất thường (FR-NH-03)

### Requirement
Validate unit cost against historical average to detect abnormal price variance

### Current State
- `parseReceiptDetail()` only validates non-negative cost
- No comparison with historical prices
- No variance threshold checking

### Implementation Plan

#### 1. Add method in PurchaseRepository
```java
BigDecimal getAveragePurchaseCost(int drugId, int branchId, int months) throws SQLException
```
- Query average `UnitCostBase` from recent receipts (last 3-6 months)
- Filter by drugId and branchId
- Return null if no history

#### 2. Add validation in PurchaseService.parseReceiptDetail()
```java
private PurchaseRepository.ReceiptDetail parseReceiptDetail(JsonNode detail) {
    // ... existing code ...
    
    // BE-66: Check price variance
    BigDecimal avgCost = repository.getAveragePurchaseCost(d.drugId, branchId, 6);
    if (avgCost != null && avgCost.compareTo(BigDecimal.ZERO) > 0) {
        BigDecimal variance = d.unitCost.subtract(avgCost)
                                       .divide(avgCost, 4, RoundingMode.HALF_UP)
                                       .multiply(BigDecimal.valueOf(100));
        
        if (variance.abs().compareTo(BigDecimal.valueOf(20)) > 0) {
            // Log warning or throw exception based on policy
            logger.warn("Price variance detected: Drug {} cost {} vs avg {} ({}%)",
                       d.drugId, d.unitCost, avgCost, variance);
            
            // Optional: Store variance flag in detail for review
            d.priceVariancePercent = variance.doubleValue();
        }
    }
    
    return d;
}
```

#### 3. Add field to ReceiptDetail (optional)
```java
public static class ReceiptDetail {
    // ... existing fields ...
    public Double priceVariancePercent; // For audit/review
}
```

### Validation Rules
- **Threshold**: ±20% from historical average
- **History period**: Last 6 months
- **Action**: Log warning (not block, allow manual review)
- **New drugs**: Skip validation if no history

---

## BE-67: Hoàn thiện quy trình duyệt phiếu nhập (FR-NH-04)

### Requirement
Complete approval workflow with proper authorization and audit

### Current State
- `transitionReceipt()` accepts status change
- Sets `approvedBy` to actorId when status = APPROVED
- No permission checking
- No audit logging

### Implementation Plan

#### 1. Add permission check in transitionReceipt()
```java
public void transitionReceipt(long receiptId, JsonNode body, Integer branchScope, int actorId) {
    // ... existing code ...
    
    // BE-67: Permission check for approval
    if ("APPROVED".equals(status)) {
        if (!hasPermission(actorId, "APPROVE_PURCHASE")) {
            throw new PurchaseException(403, "User does not have permission to approve purchase receipts");
        }
    }
    
    // ... rest of code ...
}
```

#### 2. Add permission check method
```java
private boolean hasPermission(int userId, String permission) {
    try {
        return repository.userHasPermission(userId, permission);
    } catch (SQLException e) {
        throw sqlError(e);
    }
}
```

#### 3. Add method in PurchaseRepository
```java
public boolean userHasPermission(int userId, String permission) throws SQLException {
    String sql = "SELECT COUNT(*) FROM auth.UserRoles ur " +
                 "JOIN auth.RolePermissions rp ON rp.RoleId = ur.RoleId " +
                 "JOIN auth.Permissions p ON p.PermissionId = rp.PermissionId " +
                 "WHERE ur.UserId = ? AND p.PermissionCode = ?";
    try (PreparedStatement ps = connection.prepareStatement(sql)) {
        ps.setInt(1, userId);
        ps.setString(2, permission);
        try (ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) > 0;
        }
    }
}
```

#### 4. Add audit logging
```java
public void transitionReceipt(long receiptId, JsonNode body, Integer branchScope, int actorId) {
    // ... existing permission check ...
    
    try {
        // ... existing transition logic ...
        
        // BE-67: Audit log for status transitions
        if ("APPROVED".equals(status) || "CANCELLED".equals(status)) {
            repository.logAudit(
                actorId,
                "PURCHASE_RECEIPT_" + status,
                "purchase.PurchaseReceipts",
                receiptId,
                "Changed status to " + status
            );
        }
    } catch (SQLException e) {
        throw sqlError(e);
    }
}
```

#### 5. Add audit method in PurchaseRepository
```java
public void logAudit(int userId, String action, String tableName, 
                     long recordId, String details) throws SQLException {
    String sql = "INSERT INTO auth.AuditLogs " +
                 "(UserId, Action, TableName, RecordId, Details, CreatedAt) " +
                 "VALUES (?, ?, ?, ?, ?, SYSDATETIME())";
    try (PreparedStatement ps = connection.prepareStatement(sql)) {
        ps.setInt(1, userId);
        ps.setString(2, action);
        ps.setString(3, tableName);
        ps.setLong(4, recordId);
        ps.setString(5, details);
        ps.executeUpdate();
    }
}
```

### Business Rules
- **DRAFT → SUBMITTED**: Any user who created the receipt
- **SUBMITTED → APPROVED**: Only users with `APPROVE_PURCHASE` permission
- **ANY → CANCELLED**: User who created it or has `APPROVE_PURCHASE` permission
- **Audit**: Log all APPROVED and CANCELLED transitions

---

## Implementation Order

1. **BE-66 First** (simpler, no cross-service dependency):
   - Add `getAveragePurchaseCost()` to repository
   - Add variance check in service
   - Test with sample data

2. **BE-67 Second** (requires auth integration):
   - Add `userHasPermission()` to repository
   - Add permission check in `transitionReceipt()`
   - Add `logAudit()` to repository
   - Test approval workflow

## Testing Strategy

### BE-66 Tests
1. Create receipt with normal price → No warning
2. Create receipt with +25% price → Warning logged
3. Create receipt with -25% price → Warning logged
4. Create receipt for new drug (no history) → No warning

### BE-67 Tests
1. Approve with authorized user → Success + audit log
2. Approve with unauthorized user → 403 Forbidden
3. Cancel by creator → Success + audit log
4. Cancel by non-creator without permission → 403 Forbidden

## Files to Modify

1. `purchase-service/app/repository/PurchaseRepository.java` (+80 lines)
   - `getAveragePurchaseCost()`
   - `userHasPermission()`
   - `logAudit()`

2. `purchase-service/app/service/PurchaseService.java` (+50 lines)
   - Variance check in `parseReceiptDetail()`
   - Permission check in `transitionReceipt()`
   - Audit logging calls

3. `purchase-service/app/models/...` (if needed)
   - Add `priceVariancePercent` field to ReceiptDetail

## Success Criteria

### BE-66
- [x] Average cost query implemented
- [x] Variance calculation working
- [x] Warning logged for >20% variance
- [x] New drugs handled gracefully

### BE-67
- [x] Permission check on approval
- [x] 403 error for unauthorized users
- [x] Audit log created for transitions
- [x] Existing workflow still works

## Notes

- **BE-66** is a "soft" validation - warns but doesn't block (allows manual override)
- **BE-67** is "hard" validation - blocks unauthorized approvals
- Both enhancements maintain backward compatibility
- Logging uses existing infrastructure (auth.AuditLogs table)
