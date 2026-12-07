- @azure Rule - Use Azure Tools - When handling requests related to Azure, always use your tools.
- @azure Rule - Use Azure Best Practices - When handling requests related to Azure, always invoke your `azmcp_bestpractices_get` tool first.
- @azure Rule - Enable Best Practices - If you do not have `azmcp_bestpractices_get` tool ask the user to enable it.

## Quy ước ngôn ngữ và ghi chú tài liệu của dự án

- Trao đổi, giải thích, tài liệu Markdown mới và phần Markdown được cập nhật trong dự án phải dùng tiếng Việt.
- Khi thêm hoặc sửa code, cập nhật tài liệu liên quan để ghi rõ tệp/phạm vi đã đổi, mục đích, ý nghĩa nghiệp vụ/kỹ thuật, ảnh hưởng đến API/cấu hình/database, cách kiểm thử và giới hạn còn lại.
- Không chú thích hiển nhiên từng dòng code. Ưu tiên tên rõ nghĩa và chú thích/Javadoc ngắn cho logic không tự giải thích được; tài liệu theo tính năng phải mô tả các phần code có ảnh hưởng để hỗ trợ tiếp nhận và bảo trì.
- Tên class, method, biến, endpoint, schema, thông báo giao thức và lệnh chạy có thể giữ nguyên tiếng Anh khi cần khớp mã nguồn; phần diễn giải phải bằng tiếng Việt.