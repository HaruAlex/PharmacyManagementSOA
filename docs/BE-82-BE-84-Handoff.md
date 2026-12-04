# Tài liệu bàn giao triển khai BE-82 và BE-84

**Dành cho:** Mỵ (đầu mối triển khai Sales Service)  
**Người phối hợp:** Châu (review và kiểm thử tích hợp)  
**Ngày rà soát mã nguồn:** 04/12/2026  
**Nhánh nền dành cho triển khai:** `integration/group-merge/sprint1`  
**Trạng thái:** Tài liệu đề xuất; các nội dung ghi “cần thống nhất” chưa phải hợp đồng API đã được duyệt.

## Hướng dẫn bắt đầu cho Mỵ

- **Tạo nhánh công việc từ bản mới nhất của `integration/group-merge/sprint1`**, không code trực tiếp trên nhánh tích hợp. Xác nhận với nhóm trước khi lấy thêm commit từ nhánh khác.
- **BE-84 có thể bắt đầu ngay trên nhánh này:** Catalog đã có API tìm thuốc, tra barcode và lấy chi tiết; Gateway đã định tuyến `/api/sales` đến Sales và cho phép vai trò `AD`, `SP`.
- **Không phụ thuộc các API chỉ có ở nhánh Catalog mới hơn:** trong baseline đã kiểm tra chưa có API giá, tồn tối thiểu/cấu hình, import/export Excel thuốc hoặc endpoint tồn liên chi nhánh BE-61. Nếu giao diện bắt buộc cần các chức năng đó, đưa chúng thành phụ thuộc riêng và tích hợp qua PR đã thống nhất; không tự đoán endpoint.
- **BE-82 cần thống nhất trước khi bắt đầu code tích hợp:** cách xác nhận thanh toán (kể cả tiền mặt), nguồn số tiền cuối cùng sau giảm giá, API Catalog chống cộng trùng cùng xác thực/outbox/retry, và cách đảo điểm khi hủy/trả.
- **Phân công đề xuất:** Mỵ làm đầu mối triển khai; Châu review hợp đồng, các ca lỗi liên service và kiểm thử tích hợp. Mỵ có thể rà soát BE-82 song song, nhưng chốt các mục trên trước khi nối Sales với Catalog.

## 1. Mục tiêu và ranh giới dịch vụ

Hai nhiệm vụ thuộc Sales Service:

- **BE-82 / FR-BH-10 — Cập nhật LoyaltyPoints:** cộng điểm khách hàng theo hóa đơn đủ điều kiện.
- **BE-84 / FR-BH-11 — Tra cứu thuốc phục vụ bán hàng:** cung cấp API tra cứu thuốc cho luồng bán hàng.

Ranh giới đề xuất:

1. Sales sở hữu hóa đơn, luồng thanh toán và quyết định khi nào hóa đơn đủ điều kiện phát sinh sự kiện tích điểm.
2. Catalog sở hữu dữ liệu khách hàng, số dư điểm và lịch sử giao dịch điểm.
3. Sales không cập nhật trực tiếp bảng `catalog.Customers` hoặc các bảng Catalog. Tích hợp giữa hai service phải đi qua API và Consul.
4. BE-84 là luồng đọc: Sales làm facade cho giao diện bán hàng và gọi Catalog; không sao chép danh mục thuốc vào database Sales.

## 2. Kết quả rà soát hiện trạng trên nhánh nền

Các ghi nhận dưới đây được xác minh trên `integration/group-merge/sprint1` tại commit `f004eb0` trong workspace ngày 04/12/2026. Nếu nhánh từ xa đã tiến thêm, Mỵ cần kiểm tra lại các route trước khi triển khai.

| Khu vực | Hiện trạng phát hiện |
|---|---|
| Catalog tra cứu thuốc | Trên nhánh nền đã có `GET /api/v1/catalog/drugs`, `GET /api/v1/catalog/drugs/by-barcode/{code}` và `GET /api/v1/catalog/drugs/{id}` trong `catalog-service/conf/routes`. Tìm kiếm chỉ trả thuốc đang hoạt động; hỗ trợ `q`, `groupId`, `type`, `page`, `size`. |
| Phần Catalog không có trên baseline | Chưa có các route giá, tồn tối thiểu/cấu hình, import/export Excel thuốc. Không thiết kế BE-84 dựa trên các route này trừ khi nhóm tích hợp chúng vào nhánh nền. |
| BE-61 Inventory | Baseline chưa có `GET /api/v1/inventory/branches/{branchId}/stock`; đây là phần ở nhánh khác. BE-84 tra cứu danh mục thuốc không nên phụ thuộc endpoint tồn này nếu yêu cầu không bao gồm tồn kho. |
| Dữ liệu thuốc | `Drug` có mã, mã vạch, tên, hoạt chất, nồng độ, dạng bào chế, nhóm, nhà sản xuất, đơn vị cơ sở, phân loại OTC/RX/CONTROLLED và trạng thái. API chi tiết thuốc nạp thêm quy đổi đơn vị. Giá và tồn kho không nằm trong kết quả tra cứu danh mục thuốc. |
| Tích hợp liên dịch vụ trong Sales | Có `InventoryClient`, dùng `ServiceResolver` để tìm service qua Consul, cấu hình tên service/API prefix, truyền thông tin xác thực và request/branch ID. Đây là mẫu tham khảo để tạo `CatalogClient`. |
| API Sales hiện có | Trên baseline, Gateway định tuyến `/api/sales` tới Sales Service và cho vai trò `AD`, `SP`. Các route hiện hữu của Sales nằm trong `sales-service/conf/routes`; chưa có facade tra cứu thuốc. |
| Điểm khách hàng | `catalog.Customers.LoyaltyPoints` là số nguyên không âm. Customer API hiện cho phép tạo/cập nhật `loyaltyPoints` như một giá trị tuyệt đối; chưa có ledger điểm, API cộng điểm chuyên biệt hoặc khóa chống cộng lặp theo hóa đơn. Không dùng `PUT` cập nhật số dư tuyệt đối để tích điểm từ Sales. |
| Trạng thái hóa đơn | Sales có `DRAFT`, `PROCESSING`, `COMPLETED`, `CANCELLED`. `InvoiceService` chuyển hóa đơn sang `COMPLETED` sau khi Inventory xác nhận trừ tồn. Vì vậy `COMPLETED` hiện **không chứng minh đã nhận tiền**. |
| Thanh toán | Model/schema hiện lưu `PaymentMethod` (`CASH`, `BANK_TRANSFER`, `CARD`) nhưng không có `PaymentStatus`, số tiền đã thu hoặc thời điểm xác nhận thanh toán. Chưa thấy API xác nhận đã thanh toán. |
| Số tiền hóa đơn | Chi tiết hóa đơn có `LineTotal`; API tổng chi tiết tính `SUM(LineTotal)`. Tuy nhiên, trong luồng Sales đang có, chưa thấy chỗ đồng bộ tổng chi tiết sang `sales.Invoices.TotalAmount` sau khi thêm/sửa chi tiết. Không dùng mù quáng `Invoice.totalAmount` làm căn cứ tính điểm trước khi xác nhận và sửa nguồn tổng tiền cuối cùng. |
| Trừ tồn theo hóa đơn | Có `InvoiceService.deductInvoiceStock`, nhưng chưa thấy route/controller gọi phương thức này trong `sales-service/conf/routes` và controller hiện tại. Cần xác nhận luồng checkout thực tế trước khi gắn sự kiện tích điểm vào đó. |
| Hủy/trả hàng | Hóa đơn `COMPLETED` vẫn có thể bị hủy; Sales có luồng phiếu trả. Luồng duyệt trả hiện đổi trạng thái phiếu, chưa xử lý điều chỉnh điểm. Cần chốt cách đảo điểm khi hủy/trả trước khi coi BE-82 sẵn sàng phát hành. |

### Các tệp nên đọc khi bắt đầu

- `sales-service/app/models/Invoice.java`
- `sales-service/app/services/InvoiceService.java`
- `sales-service/app/repositories/InvoiceRepository.java`
- `sales-service/app/clients/InventoryClient.java`
- `sales-service/conf/routes`
- `sales-service/conf/application.conf`
- `sales-service/app/services/SalesReturnService.java`
- `catalog-service/conf/routes`
- `catalog-service/app/controllers/DrugController.java`
- `catalog-service/app/repositories/DrugRepository.java`
- `catalog-service/app/controllers/CustomerController.java`
- `catalog-service/app/repositories/CustomerRepository.java`
- `api-gateway/conf/application.conf`
- `shared/src/main/java/integration/consul/ConsulServiceResolver.java`

## 3. BE-84 — API tra cứu thuốc phục vụ bán hàng

### Luồng đề xuất

```text
Giao diện/Postman
  -> API Gateway: /api/sales/...
  -> Sales Service (kiểm tra vai trò, xác thực đầu vào)
  -> CatalogClient
  -> Consul tìm instance khỏe mạnh của catalog-service
  -> Catalog API /api/v1/catalog/drugs/...
```

Sales dùng Catalog làm nguồn dữ liệu chuẩn. Không truy vấn database Catalog trực tiếp, không lưu bản sao thuốc trong Sales. Tham khảo `InventoryClient` để triển khai `CatalogClient` và cấu hình service name/API prefix trong `sales-service/conf/application.conf`.

### API facade đề xuất

Các đường dẫn sau là **đề xuất cho Sales**, cần Mỵ xác nhận với giao diện/nhóm trước khi chốt:

| Method | API công khai qua Gateway | Mục đích |
|---|---|---|
| GET | `/api/sales/drugs?q=&groupId=&type=&page=1&size=20` | Tìm thuốc theo tên, hoạt chất, mã vạch; lọc nhóm/loại nếu cần. |
| GET | `/api/sales/drugs/by-barcode/{code}` | Tra cứu nhanh bằng mã vạch. |
| GET | `/api/sales/drugs/{id}` | Lấy chi tiết thuốc và quy đổi đơn vị khi màn hình bán hàng cần. |

Các API Catalog tương ứng:

- `GET /api/v1/catalog/drugs?q=&groupId=&type=&page=1&size=20`
- `GET /api/v1/catalog/drugs/by-barcode/{code}`
- `GET /api/v1/catalog/drugs/{id}`

Quy tắc Catalog hiện tại:

- Tìm kiếm `q` trên tên/hoạt chất dạng chứa chuỗi hoặc mã vạch khớp chính xác.
- `type` nhận `OTC`, `RX`, `CONTROLLED`; `PRESCRIPTION` được chuẩn hóa thành `RX`.
- `page` mặc định `1`; `size` mặc định `20` và tối đa `100`.
- Tìm kiếm chỉ gồm thuốc đang hoạt động; mã vạch không tồn tại/không còn hoạt động trả `404`.
- Kết quả tìm kiếm có dạng `items`, `page`, `size`, `total`; chi tiết thuốc là một đối tượng thuốc. Giữ nguyên lỗi và mã HTTP có ý nghĩa khi facade chuyển tiếp; không biến lỗi Catalog thành danh sách rỗng.

### Phân quyền và dữ liệu

- Gateway hiện cho phép `AD` và `SP` gọi `/api/sales`. Sales controller cũng cần tự xác thực vai trò theo pattern `BranchContext`/`SalesBranchSupport`; không chỉ dựa vào Gateway.
- Client gọi Catalog trực tiếp qua Consul nên không đi qua rule phân quyền Gateway. Cần chuyển tiếp Authorization/request ID phù hợp với chính sách service-to-service hiện hành; xác nhận Catalog có kiểm tra quyền ở service khi bị gọi trực tiếp.
- Chỉ trả các trường cần cho thao tác bán thuốc. Baseline này chưa có các API giá/tồn mới hơn; không gộp hoặc tự dựng giá/tồn cho BE-84. Nếu màn hình cần chúng, thống nhất tích hợp các API đó như một phần việc riêng trước khi gọi.

### Kiểm thử BE-84

1. Tìm theo tên và hoạt chất; kiểm tra phân trang và `total`.
2. Tìm bằng barcode; barcode không tồn tại trả `404`.
3. `groupId`, `type` không hợp lệ trả `400`; thuốc ngừng kinh doanh không xuất hiện.
4. Thiếu token/role không hợp lệ bị từ chối; `AD`/`SP` được phép.
5. Catalog không có instance khỏe mạnh, timeout hoặc trả lỗi: Sales trả lỗi upstream rõ ràng, không trả dữ liệu thành công giả.
6. Kiểm tra CatalogClient truyền query string, Authorization và request ID; kiểm thử route qua Gateway.

## 4. BE-82 — Cập nhật LoyaltyPoints

### Quy tắc nghiệp vụ đề xuất

- Điểm được tính trên **số tiền thực thu cuối cùng sau giảm giá/khuyến mãi**:  
  `điểm cộng = floor(số tiền đủ điều kiện / 1.000 VND)`.
- Ví dụ: 25.999 VND đủ điều kiện → 25 điểm; 999 VND → 0 điểm.
- Không có khách hàng gắn với hóa đơn thì không cộng điểm.
- Chỉ cộng khi đồng thời thỏa mãn:
  1. Sales đã xác nhận thanh toán thành công.
  2. Luồng xử lý hóa đơn/trừ tồn đã hoàn tất thành công.
  3. Hóa đơn chưa bị hủy và không thuộc trường hợp đã hoàn trả đủ.
- Với tiền mặt, nhân viên phải xác nhận đã nhận tiền. `PaymentMethod = CASH` tự nó không có nghĩa là đã thu tiền. Nếu có tiền thừa trả lại, số tiền tính điểm là số tiền bán hàng giữ lại, không phải mệnh giá tiền khách đưa.
- V1 không bao gồm đổi điểm, hết hạn điểm hoặc hạng thành viên. Tuy nhiên, điều chỉnh điểm do hủy/trả là quyết định cần chốt riêng vì Sales hiện cho phép hủy hóa đơn đã hoàn tất.

### Luồng tích hợp đề xuất

```text
Sales xác nhận thanh toán + hoàn tất tồn kho
  -> kiểm tra điều kiện tích điểm
  -> ghi sự kiện chờ gửi vào outbox Sales cùng transaction cập nhật trạng thái hóa đơn
  -> worker gửi yêu cầu cộng điểm tới Catalog và retry khi lỗi tạm thời
  -> Catalog ghi ledger + tăng LoyaltyPoints nguyên tử, chống trùng theo InvoiceId
```

Sales không được gọi API cộng điểm trước khi xác nhận thanh toán; không gọi Catalog từ request thanh toán theo cách mà lỗi/timeout làm mất sự kiện hoặc khiến nhân viên thanh toán lại hóa đơn. Outbox giúp không mất yêu cầu khi Sales dừng giữa lúc đã lưu hóa đơn và lúc Catalog nhận sự kiện. Catalog vẫn phải idempotent vì request có thể được gửi lặp.

### Hợp đồng Catalog cần thống nhất

Hiện chưa có API này. Có thể dùng một endpoint riêng, ví dụ:

```http
POST /api/v1/catalog/customers/{customerId}/loyalty/earn
Content-Type: application/json
Authorization: Bearer <token-hoặc-credential-service>
```

```json
{
  "invoiceId": 12345,
  "amountPaid": 25999,
  "currency": "VND"
}
```

Kết quả cần thể hiện rõ số điểm cộng, số dư mới và request đã được áp dụng trước đó hay chưa. Tên endpoint/JSON trên chỉ là bản nháp để hai service thống nhất.

Yêu cầu tối thiểu cho Catalog:

- Xác thực hóa đơn/khách hàng theo hợp đồng tin cậy giữa Sales và Catalog; không cho client bán hàng tự gửi số dư mới.
- Ledger có khóa duy nhất theo hóa đơn (hoặc event ID ổn định). Cùng hóa đơn/cùng dữ liệu gửi lại không tăng điểm lần hai; cùng hóa đơn nhưng dữ liệu khác phải trả conflict.
- Ghi ledger và cập nhật số dư trong cùng transaction. Lưu số tiền đủ điều kiện, điểm, khách hàng, hóa đơn, thời điểm và loại giao dịch.
- Không dùng Customer `PUT` hiện tại để ghi đè LoyaltyPoints; API cộng điểm chuyên biệt phải là đường ghi duy nhất cho luồng tích điểm.
- Chốt cơ chế xác thực cho Sales gọi trực tiếp qua Consul, nhất là khi worker outbox retry không còn request JWT của nhân viên ban đầu.

### Trạng thái thanh toán và tiền hóa đơn cần xử lý ở Sales

1. Không đổi ngữ nghĩa hiện tại của `InvoiceStatus.COMPLETED`: hiện trạng thái này biểu thị trừ tồn xong, không phải đã thanh toán.
2. Bổ sung trạng thái xác nhận thanh toán riêng (ví dụ `PENDING`/`PAID`) và API thao tác có phân quyền, hoặc thống nhất một mô hình tương đương với nhóm Sales.
3. Xác định nguồn tiền cuối cùng duy nhất. Hiện `InvoiceDetailRepository` tính tổng `SUM(LineTotal)`, còn `Invoice.TotalAmount` được tạo mặc định bằng 0; chưa thấy Sales đồng bộ hai giá trị sau khi cập nhật dòng hóa đơn. Sửa/kiểm chứng luồng này trước khi dùng số tiền tính điểm.
4. Khi cả trạng thái thanh toán và tồn kho đạt điều kiện, chỉ tạo một outbox record cho một hóa đơn. Nếu một điều kiện xảy ra trước điều kiện kia, chưa phát điểm cho tới khi điều kiện còn lại thành công.
5. Nếu Catalog tạm thời lỗi, hóa đơn vẫn giữ kết quả thanh toán/hoàn tất; outbox ở trạng thái chờ retry và có log/giám sát. Không cộng lại khi retry.

### Hủy và trả hàng — cần quyết định trước khi hoàn tất BE-82

Sales có thể hủy hóa đơn `COMPLETED`, và có luồng duyệt phiếu trả. Nếu điểm đã cộng rồi mà không có giao dịch đảo, số dư khách hàng sẽ sai. Khuyến nghị Catalog hỗ trợ giao dịch điều chỉnh/đảo điểm có liên kết với hóa đơn hoặc phiếu trả, đồng thời Sales phát outbox tương ứng khi hủy/duyệt trả. Với trả một phần, cần chốt cách phân bổ tiền/điểm theo các dòng trả. Nếu chưa làm trong BE-82, phải ghi rõ và được nhóm/người phụ trách nghiệp vụ chấp thuận như giới hạn phát hành; không âm thầm coi luồng này đã được hỗ trợ.

### Kiểm thử BE-82

1. Hóa đơn chưa xác nhận thanh toán: không phát sinh điểm, kể cả `PaymentMethod = CASH`.
2. Đã thanh toán nhưng chưa hoàn tất tồn: chưa phát điểm; hoàn tất điều kiện còn lại mới phát đúng một lần.
3. Chỉ tính trên số tiền ròng sau giảm giá; kiểm thử các biên 999, 1.000, 1.999 và 2.000 VND.
4. Không có customer, hóa đơn bị hủy, số tiền âm/sai, hoặc dữ liệu thanh toán không hợp lệ: không cộng điểm.
5. Gửi lặp cùng InvoiceId, chạy song song hoặc retry sau timeout: số dư chỉ tăng một lần.
6. Catalog unavailable: outbox được giữ lại và retry; sau khi Catalog phục hồi, ledger và số dư khớp.
7. Hủy hóa đơn/duyệt trả: kiểm thử theo chính sách đảo điểm đã thống nhất.
8. Kiểm tra quyền xác nhận thanh toán và quyền gọi API nội bộ; không cho phép sửa số dư qua API cập nhật khách hàng thông thường.

## 5. Thứ tự triển khai và phân công đề xuất

### Tạo nhánh làm việc

Lấy bản mới nhất của nhánh tích hợp rồi tạo nhánh riêng cho Sales; không commit trực tiếp lên nhánh tích hợp:

```powershell
git switch integration/group-merge/sprint1
git pull --ff-only origin integration/group-merge/sprint1
git switch -c feature/sales/be-84
```

Sau khi BE-84 được review và test, mở PR về `integration/group-merge/sprint1`. Không merge toàn bộ `feature/trang-chau/be/catalog-service-next` chỉ để lấy các API tra cứu thuốc vì baseline đã có ba API đó. Nếu nhiệm vụ phát sinh phụ thuộc vào route giá/tồn mới hơn, nhờ người phụ trách tích hợp đưa đúng thay đổi vào baseline bằng PR riêng.

### Trình tự công việc

1. **Mỵ:** bắt đầu BE-84 trên nhánh Sales mới: CatalogClient, facade/controller, route và test.
2. **Châu:** review API contract BE-84, test lỗi Consul/Catalog và chạy kiểm thử tích hợp/Postman.
3. **Mỵ:** trước BE-82, xác nhận với nhóm trạng thái thanh toán, nguồn `amountPaid`, xác thực Sales-to-Catalog, outbox và chính sách hủy/trả.
4. **Mỵ + người phụ trách Catalog:** thống nhất endpoint/ledger idempotent Catalog. Catalog thay đổi trên nhánh/PR riêng dựa trên baseline; Sales không tự sửa schema/bảng Catalog.
5. **Mỵ:** sau khi hợp đồng được chốt, tạo/cập nhật nhánh Sales BE-82 từ baseline mới nhất, sửa luồng tổng tiền và xác nhận thanh toán, thêm outbox/retry.
6. **Châu:** review các trường hợp race/retry, hủy/trả, kiểm thử E2E và kiểm tra route Gateway.

## 6. Điều kiện hoàn thành

- BE-84 hoạt động qua Gateway, tìm thuốc và barcode bằng dữ liệu Catalog, không truy cập database Catalog trực tiếp.
- BE-82 không xem `COMPLETED` hay `PaymentMethod` là bằng chứng đã thu tiền; số tiền tính điểm là số tiền cuối cùng đã xác nhận.
- Không mất điểm do lỗi tạm thời liên service và không cộng lặp khi retry.
- Có kiểm thử unit/integration cho các nhánh điều kiện, quyền, lỗi upstream, chống trùng và chính sách hủy/trả đã được duyệt.
- Hợp đồng API Sales–Catalog được Mỵ, người phụ trách Catalog và người review xác nhận; tài liệu này được cập nhật theo quyết định cuối.

## 7. Chạy kiểm thử tích hợp cục bộ

Theo `docs/RUN_LOCAL.md` trên nhánh nền, các cổng mặc định là Gateway `9000`, Catalog `9002`, Sales `9005`, Consul `8500`. Chạy stack cục bộ với database/secret development đã cấu hình theo hướng dẫn; không ghi secret thật vào tài liệu hoặc repository.

Luồng Postman đề xuất sau khi API được triển khai:

1. Lấy token có vai trò `SP` và branch phù hợp.
2. Gọi `GET http://localhost:9000/api/sales/drugs?q=...` và kiểm tra dữ liệu, phân trang.
3. Gọi `GET http://localhost:9000/api/sales/drugs/by-barcode/{code}` với barcode có/không có.
4. Tạo hóa đơn có khách hàng, thêm dòng thuốc, xác nhận tổng tiền cuối, hoàn tất trừ tồn nhưng chưa xác nhận thanh toán: kiểm tra điểm chưa đổi.
5. Xác nhận đã nhận tiền, kiểm tra điểm đúng theo số tiền ròng.
6. Gửi lặp sự kiện/cho worker retry, kiểm tra không cộng lần hai.
7. Kiểm thử Catalog dừng/tạm lỗi rồi phục hồi; kiểm tra outbox gửi lại thành công.
8. Kiểm thử hủy/trả theo chính sách đã chốt.

---

**Lưu ý:** Tài liệu này là handoff kỹ thuật dựa trên code hiện có và phương án đã trao đổi. Các đường dẫn API mới, trường payment mới, cơ chế outbox/ledger và xử lý đảo điểm đều cần được xác nhận trước khi xem là yêu cầu đã chốt.
