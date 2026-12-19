package services;

import models.reports.BranchAggregation;
import models.reports.DrugAggregation;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * CatalogReportService - Provides aggregated catalog data for reporting.
 * 
 * This service exposes internal APIs for Report Service to consume,
 * eliminating the need for Report Service to query catalog schema directly.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class CatalogReportService {
    
    private final Database database;
    
    @Inject
    public CatalogReportService(Database database) {
        this.database = database;
    }
    
    /**
     * Get branch aggregation.
     * 
     * @param branchId Optional branch filter (null = all branches)
     * @return List of branch aggregations
     */
    public List<BranchAggregation> getBranchAggregation(Long branchId) {
        StringBuilder sql = new StringBuilder()
            .append("SELECT BranchId, BranchName ")
            .append("FROM catalog.Branches ")
            .append("WHERE IsActive = 1 ");
        
        if (branchId != null) {
            sql.append("AND BranchId = ? ");
        }
        
        sql.append("ORDER BY BranchName, BranchId");
        
        return database.withConnection(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
                if (branchId != null) {
                    stmt.setLong(1, branchId);
                }
                
                List<BranchAggregation> results = new ArrayList<>();
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new BranchAggregation(
                            rs.getLong("BranchId"),
                            rs.getString("BranchName")
                        ));
                    }
                }
                return results;
            }
        });
    }
    
    /**
     * Get drug aggregation.
     * 
     * @param drugIds Optional list of drug IDs to filter (null = all active drugs)
     * @return List of drug aggregations
     */
    public List<DrugAggregation> getDrugAggregation(List<Long> drugIds) {
        StringBuilder sql = new StringBuilder()
            .append("SELECT d.DrugId, d.DrugCode, d.DrugName, ")
            .append("d.DrugGroupId, g.GroupName, ")
            .append("d.ControlledDrug, d.PrescriptionRequired ")
            .append("FROM catalog.Drugs d ")
            .append("LEFT JOIN catalog.DrugGroups g ON g.DrugGroupId = d.DrugGroupId ")
            .append("WHERE d.IsActive = 1 ");
        
        if (drugIds != null && !drugIds.isEmpty()) {
            String placeholders = drugIds.stream()
                .map(id -> "?")
                .collect(Collectors.joining(","));
            sql.append("AND d.DrugId IN (").append(placeholders).append(") ");
        }
        
        sql.append("ORDER BY d.DrugName");
        
        return database.withConnection(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
                if (drugIds != null && !drugIds.isEmpty()) {
                    for (int i = 0; i < drugIds.size(); i++) {
                        stmt.setLong(i + 1, drugIds.get(i));
                    }
                }
                
                List<DrugAggregation> results = new ArrayList<>();
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new DrugAggregation(
                            rs.getLong("DrugId"),
                            rs.getString("DrugCode"),
                            rs.getString("DrugName"),
                            rs.getObject("DrugGroupId") != null ? rs.getLong("DrugGroupId") : null,
                            rs.getString("GroupName"),
                            rs.getBoolean("ControlledDrug"),
                            rs.getBoolean("PrescriptionRequired")
                        ));
                    }
                }
                return results;
            }
        });
    }
}
