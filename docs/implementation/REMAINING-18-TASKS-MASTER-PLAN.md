# Master Plan: 18 Remaining Backend Tasks

**Created**: 2026-12-21  
**Status**: In Progress  
**Total Estimated Time**: 43 hours  
**Current Progress**: 90/108 → Target: 108/108  

---

## Overview

This document tracks the completion of all 18 remaining backend tasks to achieve 100% project completion.

---

## Task Breakdown by Priority

### ✅ Priority 1: E2E Testing (6 hours)

#### BE-43: Sales-Inventory Integration E2E Tests
- **Service**: Sales Service (integration tests)
- **Estimated**: 2 hours
- **Status**: 🔄 Starting
- **Deliverables**:
  1. Happy path: Create invoice → Deduct → Complete
  2. Out of stock: Create invoice → Deduct fails → Cancel
  3. Timeout: Create invoice → Timeout → Retry → Success
  4. Concurrent sales: Multiple invoices for same drug
  5. Return flow: Invoice → Return → Stock restored
- **Files**:
  - `sales-service/test/integration/SalesInventoryE2ETest.java` (new)
  - `docs/implementation/BE-43-E2E-RESULTS.md` (new)

#### BE-47: Full System E2E Integration Tests
- **Service**: Cross-service integration
- **Estimated**: 4 hours
- **Status**: ⏳ Pending BE-43
- **Deliverables**:
  1. Auth → Gateway → Backend flow
  2. Gateway routing and load balancing
  3. Consul service discovery verification
  4. Database connectivity across all services
  5. Error handling and compensation flows
- **Files**:
  - `integration-tests/e2e/SystemE2ETest.java` (new)
  - `docs/implementation/BE-47-E2E-RESULTS.md` (new)

---

### ✅ Priority 2: Report Service (18 hours)

#### BE-99: Báo cáo tồn kho (Inventory Report)
- **Service**: Report Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P1
- **Current**: In-memory repository
- **Action**: Convert to JDBC
- **Files**:
  - `report-service/app/repositories/InventoryReportRepository.java` (convert to JDBC)
  - Query: Tồn đầu kỳ, nhập, xuất, tồn cuối kỳ

#### BE-102: Báo cáo thuốc hết hạn, cận date
- **Service**: Report Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P1
- **Current**: In-memory repository
- **Action**: Convert to JDBC
- **Files**:
  - `report-service/app/repositories/ExpiryReportRepository.java` (convert to JDBC)
  - Query: Danh sách và giá trị tổn thất

#### BE-103: Báo cáo chuyển kho (Transfer Report)
- **Service**: Report Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P1
- **Current**: In-memory repository
- **Action**: Convert to JDBC
- **Files**:
  - `report-service/app/repositories/TransferReportRepository.java` (convert to JDBC)
  - Query: Phiếu, hàng đang chuyển, chênh lệch

#### BE-100: Báo cáo nhập hàng (Purchase Report)
- **Service**: Report Service
- **Estimated**: 4 hours
- **Status**: ⏳ Pending P1
- **Current**: Endpoint not found
- **Action**: Implement from scratch
- **Files**:
  - `report-service/app/controllers/PurchaseReportController.java` (new)
  - `report-service/app/repositories/PurchaseReportRepository.java` (new)
  - `report-service/app/services/PurchaseReportService.java` (new)
  - Routes: GET /reports/purchase

#### BE-101: Báo cáo công nợ NCC (Supplier Debt Report)
- **Service**: Report Service
- **Estimated**: 4 hours
- **Status**: ⏳ Pending P1
- **Current**: Endpoint not found
- **Action**: Implement from scratch
- **Files**:
  - `report-service/app/controllers/SupplierDebtReportController.java` (new)
  - `report-service/app/repositories/SupplierDebtReportRepository.java` (new)
  - `report-service/app/services/SupplierDebtReportService.java` (new)
  - Routes: GET /reports/supplier-debt

#### BE-104: So sánh hiệu quả giữa các chi nhánh
- **Service**: Report Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P1
- **Current**: API exists but incomplete data
- **Action**: Add profit and expiry metrics
- **Files**:
  - `report-service/app/services/BranchComparisonService.java` (enhance)
  - Add queries for profit and expiry losses

#### BE-107: Xuất báo cáo Excel/PDF
- **Service**: Report Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P1
- **Current**: Only revenue/profit export
- **Action**: Extend to all report types
- **Files**:
  - `report-service/app/services/ExportService.java` (enhance)
  - Add export for inventory, purchase, supplier debt reports

---

### ✅ Priority 3: API Gateway (3 hours)

#### BE-95: Chuẩn hóa phản hồi lỗi
- **Service**: API Gateway + All Services
- **Estimated**: 3 hours
- **Status**: ⏳ Pending P2
- **Current**: Inconsistent error formats across services
- **Action**: Standardize error response structure
- **Deliverables**:
  1. Common error response model
  2. Update all services to use standard format
  3. Gateway error transformation middleware
- **Files**:
  - `shared/app/models/ErrorResponse.java` (new, shared model)
  - `api-gateway/app/filters/ErrorStandardizationFilter.java` (new)
  - Update all service error handlers

---

### ✅ Priority 4: Inventory Service E2E (16 hours)

#### BE-32: API xác nhận nhận hàng (Transfer Receive)
- **Service**: Inventory Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P3
- **Current**: JDBC repository exists
- **Action**: E2E testing and runtime verification
- **Tests**:
  - Create transfer → Receive with matching quantity → Success
  - Create transfer → Receive with shortage → Record discrepancy
  - Create transfer → Receive with damage → Record reason

#### BE-33: API kiểm kê kho (Stocktakes)
- **Service**: Inventory Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P3
- **Current**: JDBC repository exists
- **Action**: E2E testing and runtime verification
- **Tests**:
  - Create stocktake → Count items → Compare with system quantity
  - Stocktake with discrepancies → Approve → Generate adjustment
  - Stocktake draft → Cancel → No adjustment created

#### BE-34: API điều chỉnh tồn kho (Stock Adjustment)
- **Service**: Inventory Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P3
- **Current**: JDBC repository exists
- **Action**: E2E testing and runtime verification
- **Tests**:
  - Create adjustment with reason → Approve → Update stock
  - Create adjustment → Cancel → Stock unchanged
  - Adjustment creates StockLedger entry → Verify audit trail

#### BE-35: API cảnh báo tồn tối thiểu (Low Stock Alert)
- **Service**: Inventory Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P3
- **Current**: JDBC repository exists, duplicate with Catalog
- **Action**: 
  1. E2E testing
  2. Resolve duplicate threshold issue (sync with Catalog or remove)
- **Tests**:
  - Stock drops below threshold → Alert generated
  - Stock replenished above threshold → Alert resolved
  - Alert query filters by branch

#### BE-69: Ghi nhận chênh lệch khi nhận hàng
- **Service**: Inventory Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P3
- **Current**: Logic exists with JDBC repository
- **Action**: E2E testing
- **Tests**:
  - Receive with shortage → Discrepancy recorded
  - Receive with damage → Reason required
  - Discrepancy reports by transfer

#### BE-71: Duyệt yêu cầu và sinh phiếu chuyển kho
- **Service**: Inventory Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P3
- **Current**: SQL code exists
- **Action**: Verify SQL read-back and E2E flow
- **Tests**:
  - Create request → Approve → Transfer created
  - Create request → Reject → No transfer
  - Request with insufficient stock → Partial approval

#### BE-72: Hoàn thiện kiểm kê và so sánh tồn thực tế
- **Service**: Inventory Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P3
- **Current**: Logic with JDBC repository
- **Action**: E2E testing for SystemQuantity vs ActualQuantity comparison
- **Tests**:
  - Stocktake with matched quantities → No adjustment
  - Stocktake with discrepancies → Adjustment proposed
  - Compare SystemQuantity before/after adjustment

#### BE-73: Phiếu điều chỉnh tồn có lý do và lưu vết
- **Service**: Inventory Service
- **Estimated**: 2 hours
- **Status**: ⏳ Pending P3
- **Current**: Logic with JDBC repository
- **Action**: E2E testing for adjustment + StockLedger trail
- **Tests**:
  - Adjustment without reason → Rejected
  - Adjustment with reason → Creates StockLedger entry
  - Query StockLedger by adjustment ID → Verify trail

---

## Execution Plan

### Week 1 (Days 1-2): E2E Foundation
**Goal**: Verify existing integrations work end-to-end

| Task | Hours | Day | Status |
|------|-------|-----|--------|
| BE-43: Sales-Inventory E2E | 2 | Day 1 | 🔄 |
| BE-47: System E2E | 4 | Day 2 | ⏳ |

**Deliverable**: E2E test suite + verification report

---

### Week 1 (Days 3-5): Report Service JDBC + New Endpoints
**Goal**: Complete all Report Service missing features

| Task | Hours | Day | Status |
|------|-------|-----|--------|
| BE-99: Inventory Report JDBC | 2 | Day 3 AM | ⏳ |
| BE-102: Expiry Report JDBC | 2 | Day 3 PM | ⏳ |
| BE-103: Transfer Report JDBC | 2 | Day 4 AM | ⏳ |
| BE-100: Purchase Report (new) | 4 | Day 4 PM - Day 5 AM | ⏳ |
| BE-101: Supplier Debt Report (new) | 4 | Day 5 PM | ⏳ |

**Deliverable**: 7 Report Service tasks complete

---

### Week 2 (Days 6-7): Report Enhancements + Gateway
**Goal**: Polish Report Service and standardize errors

| Task | Hours | Day | Status |
|------|-------|-----|--------|
| BE-104: Branch Comparison | 2 | Day 6 AM | ⏳ |
| BE-107: Export All Reports | 2 | Day 6 PM | ⏳ |
| BE-95: Gateway Error Std | 3 | Day 7 | ⏳ |

**Deliverable**: Report Service 100% + Gateway error standardization

---

### Week 2 (Days 8-10): Inventory Service E2E
**Goal**: Verify all Inventory JDBC repositories work end-to-end

| Task | Hours | Day | Status |
|------|-------|-----|--------|
| BE-32: Transfer Receive E2E | 2 | Day 8 AM | ⏳ |
| BE-33: Stocktake E2E | 2 | Day 8 PM | ⏳ |
| BE-34: Stock Adjustment E2E | 2 | Day 9 AM | ⏳ |
| BE-35: Low Stock Alert E2E | 2 | Day 9 PM | ⏳ |
| BE-69: Transfer Discrepancy E2E | 2 | Day 10 AM | ⏳ |
| BE-71: Request Approval E2E | 2 | Day 10 PM | ⏳ |
| BE-72: Stocktake Comparison E2E | 2 | Day 11 AM | ⏳ |
| BE-73: Adjustment Audit E2E | 2 | Day 11 PM | ⏳ |

**Deliverable**: All Inventory JDBC repositories verified

---

## Success Criteria

### Code Completion
- [ ] All 18 tasks have implemented code
- [ ] All new files created and existing files updated
- [ ] All services compile successfully
- [ ] Database migrations executed

### Testing
- [ ] BE-43: Sales-Inventory E2E tests pass
- [ ] BE-47: System E2E tests pass
- [ ] All Inventory E2E tests pass (BE-32-35, BE-69-73)
- [ ] All Report Service endpoints return valid data

### Documentation
- [ ] Each task has completion documentation
- [ ] API documentation updated for new endpoints
- [ ] Database schema changes documented
- [ ] E2E test results documented

### Work Status
- [ ] BE-Work-Status.md updated: 108/108 complete
- [ ] All task checkboxes marked [x]
- [ ] Final summary report created

---

## Tracking Progress

| Priority | Total Tasks | Completed | Remaining | % Complete |
|----------|-------------|-----------|-----------|------------|
| P1: E2E | 2 | 0 | 2 | 0% |
| P2: Report | 7 | 0 | 7 | 0% |
| P3: Gateway | 1 | 0 | 1 | 0% |
| P4: Inventory | 8 | 0 | 8 | 0% |
| **TOTAL** | **18** | **0** | **18** | **0%** |

**Last Updated**: 2026-12-21 20:30  
**Next Checkpoint**: After BE-43 completion

---

## Notes

- All tasks follow Option 1 priority order
- E2E tests are prerequisites for declaring tasks "complete"
- Report Service tasks can be parallelized after E2E foundation
- Inventory E2E tests verify existing JDBC repositories work correctly
- Gateway error standardization affects all services, do last in P2/P3

---

**Status Legend**:
- 🔄 In Progress
- ⏳ Pending (waiting for dependencies)
- ✅ Complete
- ❌ Blocked

