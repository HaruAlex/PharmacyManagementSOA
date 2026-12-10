# Nghiệp vụ và quyết định đã thống nhất — Đề xuất v1.1

**Ngày tổng hợp:** 2026-12-10
**Trạng thái:** Tổng hợp các nguyên tắc và nghiệp vụ đã thống nhất trong trao đổi; một số mục còn cần PO/BA hoặc kiểm chứng code trước khi phát hành.
**Phạm vi:** Quyền sở hữu dữ liệu, quy trình nghiệp vụ liên service, tồn kho, an toàn giao dịch, đồng bộ và khôi phục.

## 1. Nguyên tắc SOA và ownership

| Service | Dữ liệu/ trách nhiệm sở hữu |
|---|---|
| Auth | Người dùng, vai trò, quyền, phiên, xác thực và audit |
| Catalog | Thuốc, nhóm thuốc, chi nhánh, khách hàng, nhà cung cấp, nhà sản xuất, đơn vị, giá và `min-stock` |
| Purchase | Đơn đặt hàng, phiếu nhập, trả nhà cung cấp, thanh toán/công nợ nhà cung cấp |
| Inventory | Lô, tồn, ledger, chuyển kho, kiểm kê, điều chỉnh, hủy và cảnh báo tồn |
| Sales | Ca, hóa đơn, dòng hóa đơn, trả hàng, đơn thuốc và giao dịch bán |
| Report | Read model/projection phục vụ báo cáo; không là nguồn dữ liệu giao dịch gốc |

- Mỗi dữ liệu nghiệp vụ có một service nguồn. Service khác không đọc/ghi trực tiếp schema của service sở hữu; dùng API internal hoặc projection/sự kiện.
- Gateway là edge cho client, không phải ESB. Giao tiếp service-to-service đi trực tiếp qua Consul/mạng nội bộ.
- API internal là hợp đồng có version, OpenAPI, danh sách consumer và cơ chế xác thực rõ ràng.
- Mọi service tự xác thực caller; policy Gateway không thay thế kiểm tra quyền trong service.

## 2. Xác thực, quyền và phạm vi chi nhánh

- Trong v1, service dùng `/internal/v1/auth/validate` để xác minh tập trung. Kết quả trả quyền hiện tại từ Auth, không dùng claim role/branch trong JWT để quyết định authorization.
- Client giao diện cần danh tính gọi `/api/v1/auth/me`. Caller máy-máy không chuyển sang `/me`; dùng hợp đồng internal.
- Auth không khả dụng trả 503 `AUTH_UNAVAILABLE`, không biến thành 401. Kết quả xác thực cache tối đa 60 giây; đây là giới hạn chấp nhận của v1 đối với thu hồi/khóa. Thao tác được đánh dấu `x-auth-freshness: live` phải hỏi Auth trực tiếp.
- Mọi endpoint có branch scope xác minh `branchId` theo các chi nhánh được gán và current-branch. List chỉ trả dữ liệu trong phạm vi; tài nguyên ngoài phạm vi trả 404.
- `logout`/`logout-all` chỉ thu hồi phiên của caller. Quản trị phiên người khác qua endpoint quản trị user, chỉ AD.
- Route có `userId` chỉ cho chính user đó hoặc caller có quyền quản lý tại chi nhánh tương ứng.
- Cache chỉ chứa kết quả xác thực. Consumer xóa cache khi nhận sự kiện thu hồi, khóa user, đổi quyền user hoặc đổi policy; kiểm tra `authzVersion` và `policyVersion` để chặn response cũ ghi đè cache mới.
- Thao tác live gồm các thay đổi user/role/permission, reset/lock/unlock/logout-all, thanh toán/đảo thanh toán nếu được phát hành, duyệt điều chỉnh và duyệt hủy theo ma trận cuối cùng.

## 3. Quy tắc API và giao dịch

- Idempotency áp dụng cho side effect tồn kho, tiền, điểm và chuyển trạng thái có tác động liên service. Danh sách endpoint cụ thể nằm trong hợp đồng API.
- Idempotency key ràng buộc với caller/service, method, route template; hash bao gồm path parameter, query và body chuẩn hóa.
- Hai request đồng thời cùng key không được thực thi side effect trùng. SQL Server dùng unique constraint và `sp_getapplock`; Tx2 ghi dữ liệu nghiệp vụ, outbox và response idempotency nguyên tử.
- Retry cùng key/payload phát lại kết quả đã lưu. Cùng key khác payload trả 422; request đang xử lý trả 409 + `Retry-After`; thiếu key bắt buộc trả 428.
- Khóa idempotency nghiệp vụ tồn tại độc lập với cache response 24 giờ. Nếu cache hết hạn nhưng khóa nghiệp vụ chứng minh thao tác đã được thực hiện, trả 409 kèm tham chiếu kết quả đã có, không thực hiện lại.
- Mọi chuyển trạng thái chứng từ dùng cập nhật có điều kiện trên trạng thái nguồn. Side effect chỉ ghi sau khi trạng thái chuyển thành công, trong cùng transaction.
- Lỗi 4xx xác định được lưu để retry nhận đúng response; lỗi tạm thời không được đánh dấu hoàn tất. Kết quả commit không rõ phải tra bản ghi idempotency bằng connection mới, không suy đoán từ lỗi client.
- Mọi side effect giữa service được chuyển qua outbox/inbox hoặc API internal idempotent; consumer chống trùng theo `eventId` và khóa nghiệp vụ.

## 4. Nghiệp vụ tồn kho và FEFO

### 4.1 Phân hoạch tồn

Các thành phần tồn là phân hoạch không chồng lấn của `onHand`, tính theo đơn vị cơ sở:

| Trường | Định nghĩa |
|---|---|
| `onHand` | Tổng lượng thực có tại chi nhánh |
| `expired` | Lượng trong lô có hạn trước ngày nghiệp vụ; ưu tiên phân loại cao nhất |
| `blocked` | Lượng lô bị khóa/cách ly/thu hồi, chưa hết hạn |
| `reserved` | Lượng đã giữ chỗ cho hóa đơn/phiếu chuyển, chưa trừ tồn; chỉ trên lô chưa hết hạn và không bị khóa |
| `available` | `onHand - expired - blocked - reserved` |
| `nearExpiry` | Chỉ thông tin; vẫn thuộc `available` hoặc `reserved`, không trừ thêm |
| `inTransit` | Hàng đã rời nguồn, chưa nhận ở đích; không thuộc `onHand` của hai chi nhánh |

Ưu tiên: `expired > blocked > reserved`. Nếu lô vừa khóa vừa hết hạn chỉ tính vào `expired`. Nếu lô đang giữ chỗ bị khóa/hết hạn, reservation được giải phóng và chứng từ liên quan phải xử lý lại.

### 4.2 Hạn dùng và cận date

- Lô dùng được hết ngày ghi trên `expiryDate`; lô thành hết hạn khi ngày nghiệp vụ lớn hơn ngày hết hạn.
- Nếu chỉ có tháng/năm, hạn là ngày cuối tháng đó.
- Trạng thái hết hạn được cập nhật bởi job đầu ngày và kiểm tra lại lúc reserve/deduct.
- `nearExpiry` khi `expiryDate - businessDate <= expiryWindow`; lô cận date vẫn bán được và cảnh báo. Giá trị mặc định của cửa sổ và việc chặn bán cần PO xác nhận.
- Inventory sở hữu cấu hình cửa sổ expiry, vì đây là chính sách vận hành kho.

### 4.3 Reservation, FEFO và xử lý thiếu hàng

- Sales hoàn tất hóa đơn thì phân bổ theo FEFO từ lô khả dụng, trừ tồn qua Inventory và cộng điểm qua Catalog bằng cơ chế outbox/API internal idempotent.
- Nếu lô giữ chỗ cho hóa đơn nháp bị khóa/hết hạn, Sales đánh dấu dòng `lotUnavailable`, giải phóng giữ chỗ và phân bổ lại theo FEFO khi hoàn tất.
- Nếu không đủ hàng, trả 409 `STOCK_INSUFFICIENT`; hóa đơn giữ trạng thái nháp để thu ngân điều chỉnh.
- Với phiếu chuyển chưa xuất, giải phóng giữ chỗ và đưa phiếu về trạng thái chờ phân bổ lại; WH chọn lô khác hoặc hủy theo state machine. Hệ thống không tự phân bổ lại.
- Hàng đã trừ tồn (hóa đơn hoàn tất/phiếu chuyển đã xuất) không bị điều chỉnh hồi tố khi lô bị khóa/hết hạn; thu hồi hàng đã bán là quy trình riêng ngoài v1.

## 5. Quy trình giao dịch liên service

### 5.1 Purchase nhận hàng vào Inventory

- Purchase sở hữu đơn đặt hàng/phiếu nhập; Inventory sở hữu lô, số tồn và ledger.
- Khi xác nhận/duyệt phiếu nhập làm phát sinh tồn, Purchase không ghi trực tiếp bảng Inventory. Yêu cầu nhận hàng được chuyển qua hợp đồng/event idempotent để Inventory tự tạo lô, cộng tồn và ghi ledger.
- Trạng thái phiếu nhập và các chuyển trạng thái hợp lệ phải xác minh từ code hiện tại trước khi đóng OpenAPI. V1 giữ route `PATCH .../status`; chuyển trạng thái có side effect cần `Idempotency-Key`.
- Outbox đảm bảo ghi sự kiện cùng transaction với trạng thái Purchase; Inventory inbox/unique business key chống cộng tồn hai lần.

### 5.2 Bán hàng, trả hàng và loyalty

- Sales là nguồn giao dịch bán; Inventory trừ/hoàn tồn; Catalog cộng/đảo điểm.
- Các API legacy trừ/hoàn tồn public/direct được chuyển sang API internal qua Consul, xác thực service/token exchange và idempotency theo khóa nghiệp vụ.
- Trả hàng được Sales phê duyệt; hoàn tồn qua Inventory internal, idempotent theo return.
- Token exchange Inventory → Catalog chỉ cho phép audience/scope nằm trong chính sách Auth. Token đổi giữ `sub` người dùng gốc, `act.sub=inventory-service`, scope hẹp, `aud=catalog-service`, hạn tối đa 5 phút và không vượt hạn token gốc. Catalog vẫn kiểm tra quyền và branch scope người dùng gốc.
- Nếu token exchange chưa sẵn sàng, không bật compatibility proxy Inventory → Catalog; caller chuyển đổi hoặc route cũ trả 410 theo kế hoạch.

### 5.3 Report

- Report chỉ sở hữu read model. Sales/Purchase/Inventory vẫn sở hữu giao dịch nguồn.
- Chỉ gỡ route doanh thu cũ của Sales khi Report trả dữ liệu tương đương và đối chiếu bằng 0 cho toàn bộ chi nhánh trên khoảng dữ liệu thống nhất.
- Nhóm doanh thu/lợi nhuận chuyển sang Report; profit chỉ AD. Dashboard phải lọc nội dung theo vai trò, SP không thấy lợi nhuận.
- Quyền chi tiết của drug sales, prescription journal, inventory, expiry, transfers và export còn phải chốt bằng ma trận role × endpoint × branch.

## 6. Ownership và đồng bộ `min-stock`

- Catalog sở hữu giá trị chuẩn `min-stock` theo thuốc × chi nhánh; Inventory chỉ giữ projection để tính cảnh báo. PO cần xác nhận quyền WH ghi ở Catalog.
- Dữ liệu cũ được đối soát theo bốn nhóm: khớp, lệch giá trị, chỉ ở Inventory, chỉ ở Catalog. PO duyệt xử lý từng nhóm; đóng băng ghi trong cutover; sau đó Catalog là nguồn ghi duy nhất.
- Catalog ghi thay đổi vào transactional outbox trong cùng transaction. Event table append-only; trạng thái publisher/cursor lưu riêng.
- `MinStockChanged`/`MinStockRemoved` có `eventId`, key thuốc × chi nhánh, `value`/removed, `version`, `position`, `occurredAt`, `epoch`. Xóa là tombstone, không DELETE vật lý bản ghi sở hữu ngưỡng.
- `version` lấy từ rowversion của dòng `min_stock`; `position` lấy từ rowversion của outbox; cursor là opaque hex. Inventory inbox unique theo eventId và chỉ áp version mới hơn; tombstone ngăn event cũ làm sống lại ngưỡng.
- Feed chỉ phát event đã commit theo position. Consumer dùng `from` bao gồm hoặc `after` loại trừ; cursor quá cũ trả 410 `CURSOR_EXPIRED`, epoch sai trả 410 `EPOCH_CHANGED`, kèm link tạo snapshot.
- Snapshot được materialize dưới SNAPSHOT isolation, phân trang ổn định; Inventory nạp vào shadow projection, replay từ watermark, bắt kịp feed rồi swap projection. Snapshot TTL 24 giờ; feed retention tối thiểu 7 ngày. Epoch đổi thì dựng lại projection toàn bộ.
- `headPosition` là position event cuối cùng đã commit và đọc được. SLO theo tuổi event tồn đọng và độ trễ áp dụng (đề xuất p99 < 5 giây); `@@DBTS` chỉ là chỉ số tham khảo. Transaction lâu được giám sát vì có thể trì hoãn feed.
- Nếu Inventory thiếu projection nhưng dữ liệu nghiệp vụ còn nguyên, dựng lại projection từ snapshot là đủ. Sau bất kỳ restore Inventory nào, projection luôn dựng lại từ snapshot mới.

## 7. Khôi phục dữ liệu và vận hành

### 7.1 Restore Catalog

- Chỉ pipeline restore được quyền RESTORE database; Catalog phải ở trạng thái dừng/bảo trì.
- Pipeline dùng khóa độc quyền Consul, `restoreId` và trạng thái bước (`started`, `db_restored`, `epoch_bumped`, `db_epoch_written`, `unrestricted`, `completed`); có thể tiếp tục cùng restoreId.
- Thứ tự: dừng/bảo trì → restore `RESTRICTED_USER` → tăng epoch ở Consul bằng CAS → ghi epoch/restoreId vào `system_epoch` → bỏ hạn chế → khởi động.
- Readiness chỉ đạt khi epoch/restoreId ở Consul và DB khớp, không có restore lock và restore mới nhất `completed`. Không đọc được Consul/mismatch thì fail-closed; write/feed trả 503.
- Restore pipeline phải kiểm tra quyền giữ lock trước mỗi bước. **Rủi ro còn mở:** Consul session TTL không tự fencing tiến trình cũ; cần fencing token được kiểm tra nguyên tử ở các thao tác ghi và test mất session giữa bước.
- `restorehistory`/rowversion chỉ là phát hiện bổ sung, không thay thế pipeline.

### 7.2 Restore dữ liệu nghiệp vụ service

Khôi phục dữ liệu giao dịch của Inventory, Sales, Purchase, Auth nằm ngoài hợp đồng API v1 và cần tài liệu/runbook riêng trước production:

- Point-in-time restore tới thời điểm gần nhất có thể; fail-closed và readiness theo epoch.
- Đối soát với service liên quan trước khi mở traffic: Sales invoice ↔ Inventory ledger theo invoiceId; Purchase receipt ↔ bút toán nhập; transfer nguồn ↔ nhận đích.
- Thiếu side effect được áp lại qua API internal idempotent.
- Event phát lại có thể có eventId mới, nên consumer chống trùng cả eventId lẫn khóa nghiệp vụ.

## 8. Phần chưa chốt/ chưa kiểm chứng

1. PO/BA xác nhận Catalog ownership `min-stock` và quyền WH ghi.
2. Rà log và phân loại caller thực tế của `/auth/validate`; hoàn chỉnh bảng caller → endpoint thay thế.
3. Bảng alias đầy đủ method + path cho toàn bộ service.
4. Ma trận quyền báo cáo và duyệt điều chỉnh/disposal.
5. Xác minh từ code ngữ nghĩa DELETE hiện tại của users, roles, drugs, manufacturers, units, suppliers, customers, prescriptions; route v1 giữ hành vi cũ chỉ là ngoại lệ có chủ đích.
6. Xác minh state machine và chuyển trạng thái phiếu nhập từ code; không dùng ví dụ dự kiến làm sự thật.
7. Xác nhận cửa sổ expiry mặc định và có chặn bán lô cận date không.
8. Fencing token/runbook để tiến trình restore cũ không thể ghi sau khi Consul session hết hạn.
9. OpenAPI public/internal, Gateway generator/allowlist, contract tests và test SQL Server với RCSI bật/tắt chưa được tạo/chạy trong tài liệu này.

**Giới hạn:** Đây là hồ sơ quyết định từ trao đổi, không phải xác nhận các nghiệp vụ đã hoàn chỉnh trong code hoặc đã đạt E2E. Các hạng mục chưa kiểm chứng phải được rà trong repository và kiểm thử trước khi phát hành.
