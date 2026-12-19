package services;

import models.reports.StockByBranchAggregation;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * InventoryReportService - Provides aggregated inventory data for reporting.
 * 
 * This service exposes internal APIs for Report Service to consume,
 * eliminating the need for Report Service to query inventory schema directly.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class InventoryReportService {
    
    private final Database database;
    
    @Inject
    public InventoryReportService(Database database) {
        this.database = database;
    }
    
    /**
     * Get stock aggregation by branch.
     * 
     * Returns current stock (non-blocked, non-expired) for each branch.
     * 
     * @param branchId Optional branch filter (null = all branches)
     * @return List of stock by branch aggregations
     */
    public List<StockByBranchAggregation> getStockByBranchAggregation(Long branchId) {
        StringBuilder sql = new StringBuilder()
            .append("SELECT l.BranchId, ")
            .append("SUM(s.QuantityBase) AS currentStockBase ")
            .append("FROM inventory.DrugLots l ")
            .append("JOIN inventory.StockByLot s ON s.LotId = l.LotId ")
            .append("WHERE l.IsBlocked = 0 ")
            .append("AND l.ExpiryDate >= CAST(GETDATE() AS date) ");
        
        if (branchId != null) {
            sql.append("AND l.BranchId = ? ");
        }
        
        sql.append("GROUP BY l.BranchId");
        
        return database.withConnection(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
                if (branchId != null) {
                    stmt.setLong(1, branchId);
                }
                
                List<StockByBranchAggregation> results = new ArrayList<>();
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new StockByBranchAggregation(
                            rs.getLong("BranchId"),
                            rs.getBigDecimal("currentStockBase")
                        ));
                    }
                }
                return results;
            }
        });
    }
}
