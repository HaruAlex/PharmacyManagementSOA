# Báo cáo đối chiếu nghiệp vụ v1.1 với mã nguồn hiện tại

**Ngày rà soát:** 2026-12-10
**Trạng thái:** Đánh giá tĩnh mã nguồn; chưa phải nghiệm thu runtime.
**Tài liệu đối chiếu:** [Business-Rules-v1.1-proposal.md](./Business-Rules-v1.1-proposal.md)
**Danh mục API hiện trạng:** [API-Documentation.md](./API-Documentation.md)

## 1. Kết luận điều hành

Mã nguồn hiện tại **chưa đáp ứng đầy đủ** các nghiệp vụ và nguyên tắc SOA đã ghi trong tài liệu v1.1. Một số luồng đã có triển khai hữu ích, nhưng các blocker chính còn tồn tại:

1. Purchase ghi trực tiếp schema Inventory; Catalog truy vấn schema Sales; Report truy vấn trực tiếp dữ liệu giao dịch của nhiều service.
2. Xác thực dựa trên JWT claims tại Gateway/service, chưa có hợp đồng `/internal/v1/auth/validate` trả quyền hiện tại từ Auth.
3. Inventory còn repository in-memory cho nhiều nghiệp vụ; low-stock threshold tồn tại song song với Catalog.
4. Chưa thấy transactional outbox/feed/snapshot/epoch cho đồng bộ `min-stock`, cũng chưa thấy pipeline restore theo quy trình đã thống nhất.
5. Idempotency có ở một số luồng riêng, nhưng Gateway filter không đáp ứng mô hình idempotency bền vững theo nghiệp vụ.
6. Report chưa là read model độc lập: một số repository dùng dữ liệu mẫu in-memory, các truy vấn khác đọc trực tiếp schema giao dịch.

Vì vậy, hiện chưa thể đánh dấu toàn bộ nghiệp vụ trong tài liệu là đã hoàn thành hoặc đã kiểm chứng.

## 2. Phạm vi và giới hạn rà soát

- Đọc tài liệu nghiệp vụ v1.1, route, controller/service, repository, cấu hình Gateway và một phần schema SQL liên quan.
- Đánh giá theo mã nguồn trong working tree tại thời điểm rà soát; repository đang có nhiều thay đổi chưa commit.
- Không chạy unit/integration test, không kết nối SQL Server/Consul, không chạy HTTP E2E.
- Không khẳng định route khai báo đã hoạt động runtime hoặc dữ liệu production đã đạt yêu cầu.

## 3. Bảng kết quả theo nhóm nghiệp vụ

| Nhóm | Kết quả | Tóm tắt |
|---|---|---|
| SOA và ownership dữ liệu | **Không đạt** | Có truy cập chéo schema, gồm cả ghi Inventory từ Purchase. |
| Auth, quyền và branch scope | **Đạt một phần** | Có kiểm tra JWT, role và một số branch scope; chưa có xác thực tập trung theo hợp đồng mới, policy vẫn theo prefix. |
| Idempotency và giao dịch | **Đạt một phần** | Một số luồng có app lock, ledger hoặc outbox; chưa có cơ chế bền vững và nhất quán cho mọi endpoint bắt buộc. |
| FEFO và tồn kho | **Đạt một phần** | Sales có khấu trừ FEFO bằng SQL; chưa có partition tồn, reservation và luồng phân bổ lại đã đề xuất. |
| Purchase nhận hàng | **Không đạt SOA** | State machine có trong code, nhưng Purchase tự ghi lô/tồn/ledger Inventory. |
| `min-stock` | **Không đạt mục tiêu đồng bộ** | Catalog có dữ liệu chuẩn; Inventory vẫn có threshold riêng, chưa thấy projection/outbox/snapshot. |
| Persistence Inventory | **Không đạt ở một số nghiệp vụ** | Điều chỉnh, kiểm kê, low-stock và transfer receive được bind sang in-memory repository. |
| Report | **Không đạt** | Có truy vấn trực tiếp các schema giao dịch và binding in-memory. |
| Restore/epoch | **Chưa thấy triển khai** | Không tìm thấy pipeline restore, epoch gate, fencing hoặc snapshot projection trong code service. |
| API/Gateway mục tiêu | **Chưa triển khai theo hợp đồng** | Gateway hiện route theo prefix; chưa thấy OpenAPI allowlist/generator và internal API versioned. |

## 4. Bằng chứng chi tiết

### 4.1 Ranh giới SOA và ownership

- Purchase có SQL trực tiếp `UPDATE inventory.StockByLot`, `INSERT inventory.StockLedger` và tạo `inventory.DrugLots` khi duyệt phiếu nhập. Luồng trả nhà cung cấp cũng cập nhật tồn và ghi ledger trực tiếp. Điều này trái với quy tắc Inventory tự sở hữu lô/tồn/ledger. Xem [PurchaseRepository.java](../../purchase-service/app/repository/PurchaseRepository.java#L559) và [PurchaseRepository.java](../../purchase-service/app/repository/PurchaseRepository.java#L618).
- Catalog kiểm tra lịch sử khách hàng bằng cách đếm trực tiếp `sales.Invoices` và `sales.Prescriptions`. Xem [CustomerRepository.java](../../catalog-service/app/repositories/CustomerRepository.java#L124).
- ReportRepository truy vấn `sales`, `inventory`, `catalog` và `auth`; các báo cáo do đó không phải read model độc lập được cập nhật qua hợp đồng đồng bộ. Xem [ReportRepository.java](../../report-service/app/repositories/ReportRepository.java#L161).
- Giao tiếp Sales → Inventory/Catalog có sử dụng Consul ở một số client, nhưng route internal hiện chưa versioned và xác thực bằng service token cấu hình tĩnh. Ví dụ [InventoryClient.java](../../sales-service/app/clients/InventoryClient.java#L68) và [routes Catalog](../../catalog-service/conf/routes#L17).

**Kết luận:** cần ưu tiên loại bỏ ghi chéo Purchase → Inventory; sau đó xử lý đọc chéo Catalog → Sales và Report → schema giao dịch.

### 4.2 Auth, phân quyền và chi nhánh

- Auth hiện khai báo `GET /api/auth/validate` public; chưa thấy `GET /internal/v1/auth/validate`. Handler xác thực token và trả dữ liệu role/branch từ payload JWT sau khi kiểm tra trạng thái người dùng. Xem [routes Auth](../../auth-service/conf/routes#L22), [AuthController.java](../../auth-service/app/controllers/AuthController.java#L123) và [AuthService.java](../../auth-service/app/services/AuthService.java#L203).
- Gateway tự xác minh JWT HMAC và lấy role/branch claims; các `role-rules` hiện gắn theo path prefix, không phải allowlist/policy cho từng operation. Xem [GatewayJwtVerifier.java](../../api-gateway/app/services/GatewayJwtVerifier.java) và [application.conf](../../api-gateway/conf/application.conf#L154).
- `BranchContext` kiểm tra branch được chọn có nằm trong branch IDs của JWT; một số luồng Sales/Prescription truyền branch scope xuống repository. Tuy nhiên đây vẫn là quyền dựa trên claims trong token, chưa phải kết quả quyền hiện tại từ Auth như hợp đồng v1.1 yêu cầu. Xem [BranchContext.java](../../shared/src/main/java/security/BranchContext.java) và [PrescriptionRepository.java](../../sales-service/app/repositories/PrescriptionRepository.java#L44).
- `logout`/`logout-all` gọi thu hồi refresh token theo user hiện tại, phù hợp một phần với quy tắc chỉ thao tác phiên của caller. Chưa thấy cơ chế `TokenRevoked`, `authzVersion`, `policyVersion` hoặc đồng bộ cache xác thực giữa các service.

**Kết luận:** branch ownership đã có nền tảng ở một số endpoint, nhưng xác thực tập trung và hiệu lực thay đổi quyền chưa đạt.

### 4.3 Idempotency và giao dịch

- Gateway `IdempotencyFilter` dùng cache trong bộ nhớ, chỉ theo key, TTL một giờ; không hash payload/path/method và không lưu đầy đủ headers. Đây không đáp ứng hợp đồng idempotency nghiệp vụ bền vững. Xem [IdempotencyFilter.java](../../api-gateway/app/filters/IdempotencyFilter.java#L51) và [IdempotencyCache.java](../../api-gateway/app/services/IdempotencyCache.java).
- Inventory có app lock theo invoice và ledger trong luồng trừ tồn; Sales Return JDBC có transaction/idempotency cục bộ. Đây là các phần đã triển khai, nhưng không chứng minh mọi endpoint side-effect đều có cùng bảo đảm. Xem [SalesStockRepository.java](../../inventory-service/app/repositories/SalesStockRepository.java#L22) và [JdbcSalesReturnRepository.java](../../inventory-service/app/repositories/returns/JdbcSalesReturnRepository.java#L491).
- Sales có outbox cho loyalty và Catalog có xử lý replay theo event/invoice. Đây là bằng chứng tích cực cho riêng luồng loyalty; chưa thấy outbox/inbox tương ứng cho Purchase → Inventory hoặc đồng bộ `min-stock`. Xem [LoyaltyOutboxRepository.java](../../sales-service/app/repositories/LoyaltyOutboxRepository.java#L25) và [InternalLoyaltyController.java](../../catalog-service/app/controllers/InternalLoyaltyController.java).
- Purchase receipt có kiểm tra các chuyển trạng thái `DRAFT/SUBMITTED/APPROVED/CANCELLED`, nhưng thao tác approve ghi Inventory trực tiếp và chưa thấy idempotency header/transactional outbox theo hợp đồng. Xem [PurchaseRepository.java](../../purchase-service/app/repository/PurchaseRepository.java#L495).

### 4.4 FEFO, tồn và cảnh báo

- Sales có luồng FEFO trên SQL: chọn lô chưa bị khóa, còn hạn, sắp theo `ExpiryDate`, `ReceivedAt`, `LotId`; cập nhật tồn và ledger trong transaction. Đây là phần đáp ứng tốt nhất trong nhóm tồn. Xem [SalesStockRepository.java](../../inventory-service/app/repositories/SalesStockRepository.java#L90).
- Model tồn tổng hợp hiện có `onHandQuantity` và `minimumStock`, chưa thể hiện `expired`, `blocked`, `reserved`, `available`, `nearExpiry`, `inTransit`. Xem [BranchDrugStock.java](../../inventory-service/app/models/stockByLot/BranchDrugStock.java).
- Chưa tìm thấy luồng reservation cho invoice draft, `lotUnavailable`, tự phân bổ lại khi complete hoặc cập nhật trạng thái phiếu chuyển về chờ phân bổ lại theo quy tắc đề xuất.
- Một số nghiệp vụ đang dùng in-memory repository khi chạy: stock adjustment, stocktake, low-stock alert, transfer receive. Ví dụ [StockAdjustmentRepository.java](../../inventory-service/app/repositories/adjustments/StockAdjustmentRepository.java#L15), [StocktakeRepository.java](../../inventory-service/app/repositories/stocktakes/StocktakeRepository.java#L13), [LowStockAlertRepository.java](../../inventory-service/app/repositories/alerts/LowStockAlertRepository.java#L13) và [TransferReceiveRepository.java](../../inventory-service/app/repositories/transferReceive/TransferReceiveRepository.java#L13).
- Expiry alert và disposal có repository JDBC; không nên hiểu kết luận in-memory là áp dụng cho toàn bộ Inventory. Xem [ExpiryAlertRepository.java](../../inventory-service/app/repositories/expiry/ExpiryAlertRepository.java#L14) và [DisposalRepository.java](../../inventory-service/app/repositories/disposals/DisposalRepository.java#L13).
- Catalog đã lưu `MinimumStock` trong `catalog.BranchDrugSettings`, nhưng Inventory vẫn có route cập nhật low-stock threshold và repository in-memory. Chưa thấy event projection hoặc cơ chế snapshot/replay. Xem [MinimumStockRepository.java](../../catalog-service/app/repositories/MinimumStockRepository.java#L56), [routes Inventory](../../inventory-service/conf/routes#L40) và [LowStockAlertService.java](../../inventory-service/app/services/LowStockAlertService.java).
- Một số kiểm tra ngày dùng `GETDATE()` hoặc `LocalDate.now()` mà chưa chỉ định `Asia/Ho_Chi_Minh`; cần xác nhận timezone cấu hình runtime trước khi kết luận quy tắc ngày nghiệp vụ được đảm bảo.

### 4.5 Report và khôi phục

- `ReportModule` bind báo cáo tồn, expiry và transfer sang repository in-memory. Đồng thời một số truy vấn Report đọc trực tiếp bảng giao dịch. Xem [ReportModule.java](../../report-service/app/modules/ReportModule.java#L18) và [ReportRepository.java](../../report-service/app/repositories/ReportRepository.java#L221).
- Chưa tìm thấy trong code service các thành phần `MinStockChanged/Removed`, `MIN_ACTIVE_ROWVERSION`, `system_epoch`, restore ID/state, restore pipeline hoặc fencing token.
- Vì chưa có các thành phần trên, chưa thể xác nhận fail-closed khi restore, rebuild projection từ snapshot, hoặc đối soát giao dịch sau restore.

## 5. Hạng mục ưu tiên đề xuất

1. **Chặn mở rộng truy cập chéo:** thiết kế hợp đồng Purchase → Inventory cho nhận hàng; gỡ mọi ghi trực tiếp Inventory khỏi Purchase.
2. **Chốt persistence thật cho Inventory:** thay các binding in-memory ở adjustment, stocktake, low-stock và transfer receive bằng JDBC/SQL Server trước khi coi các nghiệp vụ này đã lưu bền vững.
3. **Chốt ownership `min-stock`:** Catalog là nguồn chuẩn; tắt ghi threshold tại Inventory, bổ sung outbox/feed/snapshot/projection và migration có đối soát.
4. **Chuẩn hóa Auth/Gateway:** triển khai internal validate qua Consul, policy theo endpoint, allowlist từ OpenAPI, cache/version và kiểm thử quyền/branch scope.
5. **Mở rộng idempotency ở service:** áp dụng unique business key, transaction và outbox/inbox cho các side effect; không dựa vào cache Gateway làm nguồn bảo đảm.
6. **Tách Report khỏi giao dịch:** thay repository in-memory, thiết kế read model và đối chiếu kết quả trước khi gỡ route báo cáo cũ của Sales.
7. **Định nghĩa/kiểm thử khôi phục:** triển khai epoch, runbook, fencing chống tiến trình restore cũ và test phục hồi/đối soát trên SQL Server.

## 6. Kiểm thử và giới hạn còn lại

- Báo cáo này chỉ đối chiếu mã nguồn và cấu hình; **chưa chạy test**.
- Chưa kiểm thử SQL Server với RCSI bật/tắt, đồng thời request idempotency, mất kết nối lúc commit, feed/snapshot, restore hay Consul health/routing.
- Chưa chạy HTTP E2E qua Gateway cho các luồng end-to-end.
- Việc route tồn tại hoặc test unit tồn tại không tự chứng minh dữ liệu SQL, quyền liên service và hành vi đa instance hoạt động đúng.
- Working tree có nhiều thay đổi chưa commit; kết quả phản ánh snapshot được đọc trong phiên rà soát này và cần rà lại sau khi các thay đổi được chốt.
