package models.reports.inventory;

/**
 * Loại biến động tồn kho phục vụ tính Tồn đầu kỳ, Nhập, Xuất và Tồn cuối kỳ (BE-99).
 */
public enum StockMovementType {
    IMPORT_PURCHASE("INBOUND"),
    TRANSFER_IN("INBOUND"),
    SALES_RETURN("INBOUND"),
    ADJUSTMENT_IN("INBOUND"),

    SALE_OUT("OUTBOUND"),
    TRANSFER_OUT("OUTBOUND"),
    DISPOSAL_OUT("OUTBOUND"),
    ADJUSTMENT_OUT("OUTBOUND");

    private final String direction;

    StockMovementType(String direction) {
        this.direction = direction;
    }

    public boolean isInbound() {
        return "INBOUND".equals(direction);
    }

    public boolean isOutbound() {
        return "OUTBOUND".equals(direction);
    }
}