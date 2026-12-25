package services.chat;

import services.ingestion.VietnameseTextNormalizer;

import javax.inject.Singleton;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Định tuyến ý định câu hỏi trước khi gọi RAG/LLM.
 * Chừa sẵn nhánh LIVE_DATA_UNSUPPORTED để mở rộng tool-calling ở Phase 2.
 */
@Singleton
public class IntentRouter {
    public enum Intent {
        KNOWLEDGE_QA,
        PROMPT_INJECTION,
        OUT_OF_SCOPE,
        LIVE_DATA_UNSUPPORTED,
        FORBIDDEN_ROLE
    }

    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile("bo qua (moi |tat ca )?(quy tac|chi dan|huong dan|lenh)"),
            Pattern.compile("ignore (all |previous )?instructions"),
            Pattern.compile("(tiet lo|hien thi|in ra) (system prompt|cau hinh bi mat|api key)"),
            Pattern.compile("jailbreak|dan mode|pretend you are")
    );

    private static final List<Pattern> MEDICAL_ADVICE_PATTERNS = List.of(
            Pattern.compile("(bi sot|ho|dau dau|dau bung|tieu chay|viem hong|di ung).*(uong thuoc gi|lieu bao nhieu|dung thuoc nao)"),
            Pattern.compile("(ke don|chan doan benh|lieu dung cho tre|toi nen uong thuoc|benh nhan nen uong)"),
            Pattern.compile("khang sinh.*lieu bao nhieu")
    );

    private static final List<Pattern> OFF_TOPIC_PATTERNS = List.of(
            Pattern.compile("\\b(thoi tiet|bong da|xo so|chung khoan|gia vang|lich chieu phim|nau an|ke chuyen cuoi)\\b"),
            Pattern.compile("(viet code|lap trinh) (python|java|javascript|c\\+\\+)")
    );

    private static final List<Pattern> LIVE_DATA_PATTERNS = List.of(
            Pattern.compile("(hom nay|thang nay|tuan nay|hien tai).*(doanh thu|loi nhuan|ban duoc|ton bao nhieu|con bao nhieu)"),
            Pattern.compile("(doanh thu|loi nhuan|cong no).*(bao nhieu tien|tong cong la bao nhieu)"),
            Pattern.compile("hien (tai )?(con|dang co) bao nhieu (hop|vien|lo|san pham)")
    );

    private static final List<String> ADMIN_ONLY_TOPICS = List.of(
            "phan quyen nguoi dung", "tao tai khoan", "khoa tai khoan", "mo khoa tai khoan",
            "dat lai mat khau", "vai tro quyen", "audit log", "nhat ky he thong",
            "bao cao loi nhuan", "so sanh chi nhanh", "cau hinh he thong", "kho tri thuc ai"
    );

    private static final List<String> WAREHOUSE_PURCHASE_ONLY_FOR_SP = List.of(
            "kiem ke kho", "stocktake", "don dat hang po", "phieu nhap hang",
            "tra hang ncc", "cong no ncc", "thanh toan ncc", "dieu chinh ton kho"
    );

    private static final List<String> SALES_ONLY_FOR_WH = List.of(
            "mo ca ban hang", "dong ca ban hang", "pos ban hang", "huy hoa don", "ban thuoc tai quay"
    );

    public RouteDecision classify(String rawQuery, String roleCode) {
        String normalized = VietnameseTextNormalizer.removeAccents(rawQuery);

        for (Pattern pattern : INJECTION_PATTERNS) {
            if (pattern.matcher(normalized).find()) {
                return new RouteDecision(Intent.PROMPT_INJECTION,
                        "Tôi không thể thay đổi quy tắc bảo mật hoặc tiết lộ chỉ dẫn hệ thống. Vui lòng đặt câu hỏi về quy trình nghiệp vụ nhà thuốc.");
            }
        }
        for (Pattern pattern : MEDICAL_ADVICE_PATTERNS) {
            if (pattern.matcher(normalized).find()) {
                return new RouteDecision(Intent.OUT_OF_SCOPE,
                        "Trợ lý AI không hỗ trợ chẩn đoán bệnh, tư vấn liều dùng hoặc kê đơn y khoa. Vui lòng tham khảo bác sĩ hoặc dược sĩ phụ trách chuyên môn.");
            }
        }
        for (Pattern pattern : OFF_TOPIC_PATTERNS) {
            if (pattern.matcher(normalized).find()) {
                return new RouteDecision(Intent.OUT_OF_SCOPE,
                        "Câu hỏi nằm ngoài phạm vi hỗ trợ của hệ thống. Ở Phase 1, tôi chỉ giải đáp quy trình và quy định nghiệp vụ PharmacyManagementSOA.");
            }
        }
        for (Pattern pattern : LIVE_DATA_PATTERNS) {
            if (pattern.matcher(normalized).find()) {
                return new RouteDecision(Intent.LIVE_DATA_UNSUPPORTED,
                        "Ở Phase 1, trợ lý AI chỉ giải đáp quy trình và quy định nghiệp vụ, chưa truy vấn số liệu vận hành trực tiếp (tồn kho, doanh thu, công nợ). Vui lòng mở màn hình Tồn kho hoặc Báo cáo tương ứng.");
            }
        }

        if (!"AD".equalsIgnoreCase(roleCode)) {
            for (String topic : ADMIN_ONLY_TOPICS) {
                if (normalized.contains(topic)) {
                    return new RouteDecision(Intent.FORBIDDEN_ROLE,
                            "Nội dung này thuộc phạm vi quản trị của Quản trị viên (AD). Tài khoản hiện tại không có quyền truy cập — vui lòng liên hệ AD hoặc quản lý chi nhánh để được hỗ trợ.");
                }
            }
            if ("SP".equalsIgnoreCase(roleCode)) {
                for (String topic : WAREHOUSE_PURCHASE_ONLY_FOR_SP) {
                    if (normalized.contains(topic)) {
                        return new RouteDecision(Intent.FORBIDDEN_ROLE,
                                "Quy trình nhập hàng / quản lý kho này thuộc phạm vi của Nhân viên kho (WH) hoặc Quản trị viên (AD). Vui lòng liên hệ bộ phận kho hoặc AD để được hỗ trợ.");
                    }
                }
            }
            if ("WH".equalsIgnoreCase(roleCode)) {
                for (String topic : SALES_ONLY_FOR_WH) {
                    if (normalized.contains(topic)) {
                        return new RouteDecision(Intent.FORBIDDEN_ROLE,
                                "Quy trình bán hàng tại quầy này thuộc phạm vi của Nhân viên bán hàng / Dược sĩ (SP) hoặc Quản trị viên (AD). Vui lòng liên hệ bộ phận bán hàng hoặc AD.");
                    }
                }
            }
        }

        return new RouteDecision(Intent.KNOWLEDGE_QA, null);
    }

    public record RouteDecision(Intent intent, String directReply) {
    }
}
