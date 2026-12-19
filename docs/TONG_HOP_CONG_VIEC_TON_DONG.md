# Báo cáo tổng hợp công việc còn tồn động - Pharmacy Management SOA

**Ngày rà soát:** 2026-12-11  
**Người thực hiện:** Kiro AI  
**Phạm vi:** Đọc toàn bộ dự án và tổng hợp các công việc chưa hoàn thành

---

## 📊 Tổng quan tình trạng

### Thống kê tổng thể
Dựa trên tài liệu **BE-Work-Status.md**, trong tổng số **108 công việc backend**:

- ✅ **86/108 công việc** (79.6%) đã có triển khai mã nguồn ở mức rà soát tĩnh
- ⚠️ **22/108 công việc** (20.4%) còn chưa hoàn thành hoặc có giới hạn

### ⚠️ Lưu ý quan trọng
- Các công việc được đánh dấu hoàn thành **chỉ ở mức rà soát tĩnh mã nguồn**
- **Chưa chạy build/test, chưa kết nối SQL Server/Consul**
- **Chưa chạy HTTP End-to-End testing**
- Nhiều repository đang dùng **in-memory**, không đảm bảo persistence

---

## 🔴 CÁC VẤN ĐỀ QUAN TRỌNG CẦN XỬ LÝ

### 1. Vi phạm kiến trúc SOA - Truy cập dữ liệu chéo service

**Mức độ: CAO - Cần xử lý ngay**

#### Vấn đề
Nhiều service vi phạm nguyên tắc ownership dữ liệu trong SOA:

**Purchase Service → Inventory:**
- Purchase tự ghi trực tiếp vào bảng `inventory.DrugLots`, `inventory.StockByLot`, `inventory.StockLedger`
- Vi phạm: Inventory phải là service duy nhất sở hữu và quản lý dữ liệu tồn kho
- File: `purchase-service/app/repository/PurchaseRepository.java` (dòng 559, 618)

**Catalog Service → Sales:**
- Catalog truy vấn trực tiếp bảng `sales.Invoices` và `sales.Prescriptions`
- Vi phạm: Sales phải sở hữu dữ liệu hóa đơn và đơn thuốc
- File: `catalog-service/app/repositories/CustomerRepository.java` (dòng 124)

**Report Service → Tất cả:**
- Report truy vấn trực tiếp schema của `sales`, `inventory`, `catalog`, `auth`
- Vi phạm: Report không nên truy cập trực tiếp OLTP database
- File: `report-service/app/repositories/ReportRepository.java` (dòng 161)

#### Giải pháp đề xuất
1. **Purchase → Inventory**: Thiết kế API hợp đồng `/internal/v1/inventory/receipts` để Inventory tự quản lý nhận hàng
2. **Catalog → Sales**: Dùng projection hoặc API query để lấy thông tin khách hàng
3. **Report**: Xây dựng read model riêng, cập nhật qua event/outbox thay vì query trực tiếp

---

### 2. Persistence chưa bền vững - Repository In-Memory

**Mức độ: CAO**

Nhiều tính năng quan trọng đang dùng **in-memory repository**, nghĩa là:
- ❌ Dữ liệu mất khi restart service
- ❌ Không đồng bộ giữa nhiều instance
- ❌ Không phù hợp cho production

#### Danh sách repository in-memory

**Inventory Service:**
- `StockAdjustmentRepository` - Điều chỉnh tồn kho
- `StocktakeRepository` - Kiểm kê
- `LowStockAlertRepository` - Cảnh báo tồn thấp
- `TransferReceiveRepository` - Nhận hàng chuyển kho

**Report Service:**
- `InventoryReportRepository` - Báo cáo tồn kho
- `ExpiryReportRepository` - Báo cáo hạn dùng
- `TransferReportRepository` - Báo cáo chuyển kho

#### Giải pháp
Chuyển tất cả repository trên sang JDBC implementation với SQL Server backend.

---

### 3. Xác thực và phân quyền chưa đạt chuẩn

**Mức độ: TRUNG BÌNH**

#### Vấn đề hiện tại
- Gateway tự verify JWT và dựa vào claims trong token
- Chưa có endpoint `/internal/v1/auth/validate` để lấy quyền hiện tại từ Auth Service
- Policy phân quyền theo path prefix, chưa phải theo từng operation cụ thể
- Chưa có cơ chế `authzVersion`, `policyVersion` để vô hiệu hóa token khi thay đổi quyền

#### Ảnh hưởng
- Token cũ vẫn có hiệu lực ngay cả khi đã thay đổi role/quyền
- Không thể thu hồi quyền real-time
- Khó kiểm soát quyền chi tiết theo từng API endpoint

#### Giải pháp
1. Triển khai `/internal/v1/auth/validate` ở Auth Service
2. Gateway và các service gọi Auth để xác minh quyền thực tế
3. Thêm version vào token để có thể vô hiệu hóa khi thay đổi policy

---

### 4. Idempotency chưa đầy đủ

**Mức độ: TRUNG BÌNH**

#### Vấn đề
- Gateway có `IdempotencyFilter` nhưng chỉ cache trong memory
- Không hash payload/path/method, chỉ dựa vào key
- TTL 1 giờ, không lưu bền vững
- Chưa phải giải pháp idempotency cho nghiệp vụ

#### Ảnh hưởng
- Request trùng lặp có thể tạo nhiều transaction
- Đặc biệt nguy hiểm với:
  - Approve phiếu nhập (trừ tồn nhiều lần)
  - Hoàn tất hóa đơn (trừ tồn, cộng điểm nhiều lần)
  - Thanh toán (trừ tiền nhiều lần)

#### Giải pháp
Triển khai idempotency bền vững:
- Lưu idempotency key vào database
- Hash toàn bộ request (method + path + body)
- TTL phù hợp với nghiệp vụ
- Return kết quả đã lưu nếu request trùng

---

### 5. Đồng bộ min-stock giữa Catalog và Inventory

**Mức độ: TRUNG BÌNH**

#### Vấn đề
- Catalog lưu `MinimumStock` trong `catalog.BranchDrugSettings`
- Inventory vẫn có threshold riêng và API cập nhật riêng
- Chưa có cơ chế đồng bộ/projection giữa hai service

#### Ảnh hưởng
- Dữ liệu không nhất quán
- Cảnh báo tồn thấp có thể sai
- Khó xác định nguồn chuẩn

#### Giải pháp
1. Catalog là nguồn chuẩn duy nhất
2. Inventory subscribe event từ Catalog hoặc dùng projection
3. Tắt API ghi threshold tại Inventory

---

## 📋 DANH SÁCH 22 CÔNG VIỆC CHƯA HOÀN THÀNH

### Inventory Service (10 công việc)

| ID | Công việc | Trạng thái | Lý do |
|----|-----------|------------|-------|
| **BE-32** | API xác nhận nhận hàng chuyển kho | ⚠️ Giới hạn | Repository in-memory, chưa persistence |
| **BE-33** | API kiểm kê kho | ⚠️ Giới hạn | Repository in-memory |
| **BE-34** | API điều chỉnh tồn kho | ⚠️ Giới hạn | Repository in-memory |
| **BE-35** | API cảnh báo tồn tối thiểu | ⚠️ Giới hạn | Repository in-memory, trùng với Catalog |
| **BE-69** | Ghi nhận chênh lệch nhận hàng | ⚠️ Giới hạn | Repository in-memory |
| **BE-71** | Duyệt yêu cầu chuyển kho | ⚠️ Chưa xác minh | Có code SQL nhưng chưa E2E |
| **BE-72** | Hoàn thiện kiểm kê | ⚠️ Giới hạn | Repository in-memory |
| **BE-73** | Phiếu điều chỉnh có lý do | ⚠️ Giới hạn | Repository in-memory |

### Purchase Service (2 công việc)

| ID | Công việc | Trạng thái | Lý do |
|----|-----------|------------|-------|
| **BE-66** | Kiểm tra giá nhập chênh lệch | ❌ Chưa có | Chưa tìm thấy validation trong code |
| **BE-67** | Quy trình duyệt phiếu nhập | ⚠️ Chưa đủ | Có state machine nhưng chưa xác minh phân quyền |

### Sales Service (2 công việc)

| ID | Công việc | Trạng thái | Lý do |
|----|-----------|------------|-------|
| **BE-43** | Tích hợp Inventory API | ⚠️ Chưa hoàn tất | Có hàm trong InventoryClient chưa triển khai |
| **BE-80** | Quy trình đổi hàng | ⚠️ Chưa đủ | Có trả hàng, chưa xác nhận đổi hàng và chênh lệch |

### Integration (2 công việc)

| ID | Công việc | Trạng thái | Lý do |
|----|-----------|------------|-------|
| **BE-47** | Tích hợp các Service | ❌ Chưa xác minh | Chưa chạy E2E HTTP qua Gateway/Consul/SQL |
| **BE-86** | Xử lý lỗi liên service | ⚠️ Chưa đủ | Có xử lý bù trừ nhưng chưa đủ các nhánh lỗi |

### Gateway (1 công việc)

| ID | Công việc | Trạng thái | Lý do |
|----|-----------|------------|-------|
| **BE-95** | Chuẩn hóa phản hồi lỗi | ⚠️ Chưa đồng nhất | Cấu trúc lỗi giữa services chưa thống nhất |

### Report Service (5 công việc)

| ID | Công việc | Trạng thái | Lý do |
|----|-----------|------------|-------|
| **BE-99** | Báo cáo tồn kho | ⚠️ Giới hạn | Repository in-memory |
| **BE-100** | Báo cáo nhập hàng | ❌ Chưa có | Chưa tìm thấy endpoint |
| **BE-101** | Báo cáo công nợ NCC | ❌ Chưa có | Chưa tìm thấy endpoint |
| **BE-102** | Báo cáo thuốc hết hạn | ⚠️ Giới hạn | Repository in-memory |
| **BE-103** | Báo cáo chuyển kho | ⚠️ Giới hạn | Repository in-memory |
| **BE-107** | Xuất Excel/PDF | ⚠️ Chưa đủ | Chỉ hỗ trợ doanh thu/lợi nhuận |

---

## 🎯 KẾ HOẠCH KHẮC PHỤC ƯU TIÊN

### Phase 1: Khắc phục vi phạm SOA (Ưu tiên CAO)

**Mục tiêu:** Loại bỏ truy cập dữ liệu chéo service

**Task 1.1: Purchase → Inventory**
- [ ] Thiết kế API contract `/internal/v1/inventory/receipts` 
- [ ] Inventory tự tạo lô, cập nhật tồn, ghi ledger
- [ ] Loại bỏ SQL ghi `inventory.*` khỏi PurchaseRepository
- [ ] Test idempotency, retry, timeout
- **Timeline:** 2-3 ngày
- **Người thực hiện:** Backend developer có kinh nghiệm SOA

**Task 1.2: Catalog → Sales**
- [ ] Chốt semantics khi khách hàng đã có hóa đơn
- [ ] Loại bỏ query `sales.*` khỏi CustomerRepository
- [ ] Test xóa mềm/tra cứu khách hàng
- **Timeline:** 1-2 ngày

**Task 1.3: Report → Read Model**
- [ ] Thiết kế schema read model cho Report
- [ ] Triển khai cơ chế cập nhật (outbox/CDC/scheduled)
- [ ] Chuyển dần các query sang read model
- **Timeline:** 3-5 ngày

### Phase 2: Khắc phục Persistence (Ưu tiên CAO)

**Task 2.1: Chuyển Inventory repositories sang JDBC**
- [ ] StockAdjustmentRepository → JDBC
- [ ] StocktakeRepository → JDBC
- [ ] LowStockAlertRepository → JDBC
- [ ] TransferReceiveRepository → JDBC
- [ ] Thêm migration schema nếu thiếu bảng
- [ ] Test persistence, transaction, read-back
- **Timeline:** 3-4 ngày

**Task 2.2: Chuyển Report repositories sang JDBC**
- [ ] InventoryReportRepository → JDBC/read model
- [ ] ExpiryReportRepository → JDBC/read model
- [ ] TransferReportRepository → JDBC/read model
- **Timeline:** 2-3 ngày

### Phase 3: Cải thiện Authentication & Authorization

**Task 3.1: Triển khai xác thực tập trung**
- [ ] Tạo `/internal/v1/auth/validate` ở Auth Service
- [ ] Gateway và services gọi Auth để verify
- [ ] Thêm `authzVersion`/`policyVersion` vào token
- [ ] Test real-time revocation
- **Timeline:** 2-3 ngày

**Task 3.2: Cải thiện phân quyền**
- [ ] Chuyển từ path prefix sang operation-based policy
- [ ] Tạo allowlist từ OpenAPI spec
- [ ] Test quyền chi tiết theo endpoint
- **Timeline:** 2-3 ngày

### Phase 4: Idempotency & Min-Stock Sync

**Task 4.1: Idempotency bền vững**
- [ ] Thiết kế schema lưu idempotency key
- [ ] Triển khai middleware idempotency cho services
- [ ] Test với các side-effect endpoints
- **Timeline:** 2-3 ngày

**Task 4.2: Đồng bộ min-stock**
- [ ] Catalog là nguồn chuẩn duy nhất
- [ ] Inventory subscribe từ Catalog
- [ ] Tắt API ghi threshold tại Inventory
- [ ] Migration và đối soát dữ liệu
- **Timeline:** 2-3 ngày

### Phase 5: Hoàn thiện các công việc còn thiếu

**Task 5.1: Purchase Service**
- [ ] BE-66: Validation giá nhập chênh lệch
- [ ] BE-67: Hoàn thiện quy trình duyệt với phân quyền
- **Timeline:** 1-2 ngày

**Task 5.2: Sales Service**
- [ ] BE-43: Hoàn thiện InventoryClient
- [ ] BE-80: Quy trình đổi hàng và chênh lệch tiền
- **Timeline:** 2-3 ngày

**Task 5.3: Report Service**
- [ ] BE-100: Báo cáo nhập hàng theo NCC
- [ ] BE-101: Báo cáo công nợ NCC
- [ ] BE-107: Mở rộng export Excel/PDF cho các báo cáo
- **Timeline:** 2-3 ngày

### Phase 6: Testing & Integration

**Task 6.1: End-to-End Testing**
- [ ] Chuẩn bị môi trường test (SQL Server, Consul)
- [ ] Test từng service riêng lẻ
- [ ] Test tích hợp qua Gateway
- [ ] Test các luồng nghiệp vụ end-to-end
- **Timeline:** 3-5 ngày

**Task 6.2: Performance & Load Testing**
- [ ] Test với nhiều instance (load balancing)
- [ ] Test failover khi service down
- [ ] Test đồng thời và idempotency
- **Timeline:** 2-3 ngày

---

## 📈 TỔNG THỜI GIAN ƯỚC TÍNH

| Phase | Timeline | Độ ưu tiên |
|-------|----------|------------|
| Phase 1: SOA Violations | 6-10 ngày | ⭐⭐⭐ Cao nhất |
| Phase 2: Persistence | 5-7 ngày | ⭐⭐⭐ Cao |
| Phase 3: Auth/Authz | 4-6 ngày | ⭐⭐ Trung bình |
| Phase 4: Idempotency | 4-6 ngày | ⭐⭐ Trung bình |
| Phase 5: Remaining Tasks | 5-8 ngày | ⭐ Thấp |
| Phase 6: Testing | 5-8 ngày | ⭐⭐⭐ Cao |
| **TỔNG** | **29-45 ngày** (5-8 tuần) | |

---

## 🎓 KIẾN NGHỊ

### Về Kiến trúc
1. **Tuân thủ nghiêm ngặt ranh giới SOA**: Mỗi service chỉ sở hữu và quản lý dữ liệu của mình
2. **API Contract rõ ràng**: Dùng OpenAPI để định nghĩa hợp đồng giữa services
3. **Event-driven cho đồng bộ**: Dùng outbox pattern hoặc message broker cho đồng bộ dữ liệu

### Về Persistence
1. **Không dùng in-memory cho production**: Tất cả repository phải có JDBC backend
2. **Migration có version**: Dùng Flyway hoặc Liquibase quản lý schema
3. **Transaction boundary rõ ràng**: Mỗi service quản lý transaction của mình

### Về Testing
1. **Thiết lập CI/CD pipeline**: Tự động chạy test khi commit
2. **Test coverage target**: Ít nhất 80% cho business logic
3. **Contract testing**: Đảm bảo API contract giữa services
4. **E2E testing**: Test các luồng nghiệp vụ hoàn chỉnh

### Về Documentation
1. **Cập nhật tài liệu khi thay đổi code**: Theo quy ước QUY_UOC_TAI_LIEU.md
2. **API documentation**: Duy trì OpenAPI spec cập nhật
3. **Architecture Decision Records (ADR)**: Ghi lại các quyết định kiến trúc quan trọng

---

## 📝 KẾT LUẬN

Dự án **Pharmacy Management SOA** đã có nền tảng tốt với **79.6% công việc đã triển khai**. Tuy nhiên, còn một số **vấn đề nghiêm trọng** cần khắc phục:

### Vấn đề nghiêm trọng nhất:
1. ❌ **Vi phạm kiến trúc SOA** - Purchase/Catalog/Report truy cập chéo dữ liệu
2. ❌ **Persistence không bền vững** - Nhiều repository dùng in-memory
3. ⚠️ **Chưa test E2E** - Chưa xác minh hoạt động thực tế

### Điểm tích cực:
1. ✅ Cấu trúc service rõ ràng, đầy đủ
2. ✅ Có Gateway, Service Discovery (Consul)
3. ✅ Có authentication/authorization cơ bản
4. ✅ Có FEFO logic cho bán hàng
5. ✅ Có documentation tương đối đầy đủ

### Khuyến nghị ưu tiên:
**Tập trung vào Phase 1 và Phase 2 trước** - khắc phục vi phạm SOA và chuyển sang persistence bền vững. Đây là **foundation** cần thiết trước khi tiếp tục phát triển.

Sau khi hoàn thành Phase 1-2, hệ thống sẽ có nền tảng vững chắc để:
- Scale horizontal (nhiều instance)
- Deploy độc lập từng service
- Maintain và extend dễ dàng hơn
- Đảm bảo data consistency

---

**Người lập:** Kiro AI  
**Ngày:** 2026-12-11  
**Phiên bản:** 1.0
