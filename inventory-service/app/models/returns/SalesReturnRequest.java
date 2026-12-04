package models.returns;

import java.util.List;

/**
 * Payload yeu cau hoan ton cho Sales (BE-75).
 * - returnCode / referenceId: ma phieu hoan tra hoac ma tham chieu don hang Sales
 * - idempotencyKey: khoa chong xu ly trung lap khi retry
 */
public class SalesReturnRequest {
    private String returnCode;
    private String salesOrderId;
    private Integer branchId;
    private String branchName;
    private String idempotencyKey;
    private String performedBy;
    private String note;
    private List<SalesReturnLineRequest> items;

    public SalesReturnRequest() {
    }

    public SalesReturnRequest(
            String returnCode,
            String salesOrderId,
            Integer branchId,
            String branchName,
            String idempotencyKey,
            String performedBy,
            String note,
            List<SalesReturnLineRequest> items
    ) {
        this.returnCode = returnCode;
        this.salesOrderId = salesOrderId;
        this.branchId = branchId;
        this.branchName = branchName;
        this.idempotencyKey = idempotencyKey;
        this.performedBy = performedBy;
        this.note = note;
        this.items = items;
    }

    public String getReturnCode() { return returnCode; }
    public void setReturnCode(String returnCode) { this.returnCode = returnCode; }
    public String getSalesOrderId() { return salesOrderId; }
    public void setSalesOrderId(String salesOrderId) { this.salesOrderId = salesOrderId; }
    public Integer getBranchId() { return branchId; }
    public void setBranchId(Integer branchId) { this.branchId = branchId; }
    public String getBranchName() { return branchName; }
    public void setBranchName(String branchName) { this.branchName = branchName; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getPerformedBy() { return performedBy; }
    public void setPerformedBy(String performedBy) { this.performedBy = performedBy; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public List<SalesReturnLineRequest> getItems() { return items; }
    public void setItems(List<SalesReturnLineRequest> items) { this.items = items; }
}