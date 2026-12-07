# Quy ước ngôn ngữ và ghi chú tài liệu của dự án

## Ngôn ngữ

- Trao đổi và giải thích công việc của dự án bằng tiếng Việt.
- Tài liệu Markdown mới và phần Markdown được cập nhật phải viết bằng tiếng Việt.
- Tên class, method, biến, endpoint, schema, thông báo giao thức và lệnh chạy có thể giữ nguyên tiếng Anh khi cần khớp mã nguồn; phần diễn giải xung quanh phải bằng tiếng Việt.

## Ghi chú khi thay đổi code

Mỗi lần thêm hoặc sửa code, cập nhật tài liệu liên quan trong cùng thay đổi. Ghi rõ:

1. Tệp hoặc phạm vi code đã thay đổi.
2. Mục đích và ý nghĩa nghiệp vụ/kỹ thuật của phần thay đổi.
3. API, cấu hình, cơ sở dữ liệu hoặc hành vi người dùng bị ảnh hưởng.
4. Cách kiểm thử, kết quả và các bước triển khai cần thiết.
5. Giới hạn chưa xử lý hoặc giả định cần xác nhận.

Không cần viết chú thích hiển nhiên cho từng dòng code. Ưu tiên tên dễ hiểu, chú thích/Javadoc ngắn cho logic không tự giải thích được và tài liệu theo tính năng mô tả đầy đủ các phần code có ảnh hưởng để hỗ trợ bàn giao/bảo trì.

## Cách áp dụng

- Tài liệu tính năng đặt trong `docs/` và liên kết từ README hoặc tài liệu chạy phù hợp.
- Tài liệu vận hành phải ghi rõ lệnh, biến môi trường và thứ tự migration/deploy; tuyệt đối không ghi secret thật.
- Cập nhật kết quả kiểm thử sau khi chạy. Không ghi là đã xác minh nếu mới chỉ suy luận từ code.
