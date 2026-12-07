package models.disposals;

import java.util.ArrayList;
import java.util.List;

/**
 * [BE-74] Kết quả bàn giao của nghiệp vụ hủy thuốc hết hạn hoặc hư hỏng:
 * bao gồm phiếu hủy (disposal - Disposals) và danh sách chi tiết hủy (details - DisposalDetails).
 */
public class DisposalResult {

    private Disposal disposal;
    private List<DisposalDetail> details = new ArrayList<>();

    public DisposalResult() {
    }

    public DisposalResult(Disposal disposal, List<DisposalDetail> details) {
        this.disposal = disposal;
        this.details = details != null ? details : new ArrayList<>();
    }

    public Disposal getDisposal() {
        return disposal;
    }

    public void setDisposal(Disposal disposal) {
        this.disposal = disposal;
    }

    public List<DisposalDetail> getDetails() {
        return details;
    }

    public void setDetails(List<DisposalDetail> details) {
        this.details = details != null ? details : new ArrayList<>();
    }
}