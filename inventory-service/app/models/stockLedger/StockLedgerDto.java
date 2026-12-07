package models.stockLedger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DTO tráº£ vá» cho API tra cá»©u tháº» kho (GET /api/v1/inventory/ledger).
 * Bá»• sung thÃªm sá»‘ lÃ´ vÃ  háº¡n dÃ¹ng tá»« báº£ng LoThuoc Ä‘á»ƒ phá»¥c vá»¥ tra cá»©u nhanh trÃªn giao diá»‡n.
 */
public class StockLedgerDto {
    public Long id;
    public Integer branchId;
    public Integer drugId;
    public Integer lotId;
    public String lotNumber;          
    public LocalDate expiryDate;      
    public String movementType;       
    public Integer quantityChange;   
    public Integer balanceAfter;     
    public BigDecimal unitCost;       
    public String referenceType;      
    public Long referenceId;         
    public String referenceCode;      
    public String note;               
    public Integer createdBy;        
    public LocalDateTime createdAt;  

    public StockLedgerDto() {}
}