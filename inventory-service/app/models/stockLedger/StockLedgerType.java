package models.stockLedger;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class StockLedgerType {

    private static final Map<String, String> DATABASE_CODES = Map.ofEntries(
            Map.entry("NHAP", "PURCHASE_IN"),
            Map.entry("BAN", "SALE_OUT"),
            Map.entry("TRA_KH", "SALE_RETURN"),
            Map.entry("TRA_NCC", "SUPPLIER_RETURN"),
            Map.entry("HUY", "DISPOSAL"),
            Map.entry("CHUYEN_XUAT", "TRANSFER_OUT"),
            Map.entry("CHUYEN_NHAN", "TRANSFER_IN"),
            Map.entry("DIEU_CHINH", "STOCKTAKE"),
            Map.entry("PURCHASE_IN", "PURCHASE_IN"),
            Map.entry("SALE_OUT", "SALE_OUT"),
            Map.entry("SALE_RETURN", "SALE_RETURN"),
            Map.entry("SUPPLIER_RETURN", "SUPPLIER_RETURN"),
            Map.entry("DISPOSAL", "DISPOSAL"),
            Map.entry("TRANSFER_OUT", "TRANSFER_OUT"),
            Map.entry("TRANSFER_IN", "TRANSFER_IN"),
            Map.entry("STOCKTAKE", "STOCKTAKE")
    );

    private static final Map<String, String> API_CODES = Map.of(
            "PURCHASE_IN", "NHAP",
            "SALE_OUT", "BAN",
            "SALE_RETURN", "TRA_KH",
            "SUPPLIER_RETURN", "TRA_NCC",
            "DISPOSAL", "HUY",
            "TRANSFER_OUT", "CHUYEN_XUAT",
            "TRANSFER_IN", "CHUYEN_NHAN",
            "STOCKTAKE", "DIEU_CHINH"
    );

    private StockLedgerType() {}

    public static boolean isValid(String code) {
        return code != null && DATABASE_CODES.containsKey(code.trim().toUpperCase(Locale.ROOT));
    }

    public static Set<String> acceptedCodes() {
        return DATABASE_CODES.keySet();
    }

    public static String toDatabaseCode(String code) {
        if (code == null) {
            throw new IllegalArgumentException("Loại biến động kho không được để trống");
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        String result = DATABASE_CODES.get(normalized);
        if (result == null) {
            throw new IllegalArgumentException("Loại biến động kho không hợp lệ: " + code);
        }
        return result;
    }

    public static String toApiCode(String databaseCode) {
        if (databaseCode == null) {
            return null;
        }
        return API_CODES.getOrDefault(databaseCode.trim().toUpperCase(Locale.ROOT), databaseCode);
    }
}
