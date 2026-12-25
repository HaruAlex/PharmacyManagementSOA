package services.chat;

import javax.inject.Singleton;
import java.util.List;
import java.util.Locale;

/**
 * Gợi ý câu hỏi nhanh cá nhân hóa theo vai trò (AD/WH/SP) và màn hình đang mở.
 */
@Singleton
public class QuickPromptService {
    public List<String> getPrompts(String roleCode, String pageContext) {
        String role = roleCode == null ? "" : roleCode.trim().toUpperCase(Locale.ROOT);
        String page = pageContext == null ? "" : pageContext.trim().toLowerCase(Locale.ROOT);

        if (page.contains("sales/")) {
            if ("SP".equals(role) || "AD".equals(role)) {
                return List.of(
                        "Khi nào hóa đơn bắt buộc phải gắn đơn thuốc?",
                        "Quy tắc phân bổ lô FEFO khi bán hàng hoạt động thế nào?",
                        "Quy trình hủy hóa đơn và hoàn tồn thực hiện ra sao?",
                        "Điều kiện để khách hàng được trả hàng là gì?"
                );
            }
        }

        if (page.contains("inventory/")) {
            if ("WH".equals(role) || "AD".equals(role)) {
                return List.of(
                        "Nhận hàng chuyển kho bị thiếu cần ghi nhận những gì?",
                        "Các bước hoàn tất phiếu kiểm kê tồn kho?",
                        "Các mức cảnh báo hạn dùng trong hệ thống là gì?",
                        "Khóa lô thuốc ảnh hưởng đến bán hàng và chuyển kho thế nào?"
                );
            }
        }

        if (page.contains("purchase/")) {
            if ("WH".equals(role) || "AD".equals(role)) {
                return List.of(
                        "Quy trình duyệt đơn đặt hàng (PO) và lập phiếu nhập?",
                        "Điều kiện bắt buộc khi nhập lô thuốc mới là gì?",
                        "Quy trình trả hàng nhà cung cấp gồm những trạng thái nào?",
                        "Hệ thống kiểm soát thanh toán công nợ NCC thế nào?"
                );
            }
        }

        if (page.contains("catalog/")) {
            if ("AD".equals(role)) {
                return List.of(
                        "Cách quy đổi đơn vị tính cho thuốc?",
                        "Ngưỡng tồn tối thiểu (min-stock) có tác dụng và quy tắc cấu hình gì?",
                        "Sự khác biệt giữa thuốc OTC, RX và CONTROLLED là gì?"
                );
            }
            return List.of(
                    "Cách quy đổi đơn vị tính cho thuốc?",
                    "Sự khác biệt giữa thuốc OTC, RX và CONTROLLED là gì?",
                    "Ngưỡng tồn tối thiểu (min-stock) có tác dụng gì?"
            );
        }

        if (page.contains("reports/")) {
            if ("AD".equals(role)) {
                return List.of(
                        "Lợi nhuận trong báo cáo được tính dựa trên giá vốn nào?",
                        "Ai có quyền xem báo cáo so sánh chi nhánh?",
                        "Lưu ý gì về nguồn dữ liệu báo cáo tồn kho và hạn dùng?"
                );
            }
            if ("WH".equals(role)) {
                return List.of(
                        "Nhân viên kho được xem những báo cáo nào?",
                        "Lưu ý gì khi đối chiếu báo cáo tồn kho và hạn dùng?"
                );
            }
            return List.of(
                    "Nhân viên bán hàng được xem những báo cáo nào?",
                    "Báo cáo doanh thu hỗ trợ lọc theo những tiêu chí gì?"
            );
        }

        if (page.contains("admin/") && "AD".equals(role)) {
            return List.of(
                    "Quy tắc khóa tài khoản khi đăng nhập sai nhiều lần?",
                    "6 mã quyền nền tảng RBAC và ánh xạ mặc định là gì?",
                    "Cách gán vai trò và phạm vi chi nhánh cho nhân viên?"
            );
        }

        // Mặc định cho dashboard / ai-chat theo vai trò
        return switch (role) {
            case "AD" -> List.of(
                    "Quy tắc phân bổ lô FEFO hoạt động thế nào?",
                    "Sự khác biệt giữa thuốc OTC, RX và CONTROLLED là gì?",
                    "Quy trình khóa tài khoản và phân quyền RBAC?",
                    "Lợi nhuận trong báo cáo được tính dựa trên giá vốn nào?"
            );
            case "WH" -> List.of(
                    "Quy trình duyệt đơn đặt hàng (PO) và lập phiếu nhập?",
                    "Nhận hàng chuyển kho bị thiếu cần xử lý thế nào?",
                    "Các bước hoàn tất phiếu kiểm kê tồn kho?",
                    "Các mức cảnh báo hạn dùng trong hệ thống là gì?"
            );
            default -> List.of(
                    "Khi nào hóa đơn bắt buộc phải gắn đơn thuốc?",
                    "Quy tắc phân bổ lô FEFO khi bán hàng hoạt động thế nào?",
                    "Quy trình mở/đóng ca bán hàng và xử lý chênh lệch?",
                    "Điều kiện để khách hàng được trả hàng là gì?"
            );
        };
    }
}
