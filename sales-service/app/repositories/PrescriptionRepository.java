package repositories;

import models.Prescription;
import play.db.Database;

import javax.inject.Inject;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * PrescriptionRepository - JDBC Repository cho đơn thuốc
 * 
 * Database Table: sales.Prescriptions
 * - prescriptionId (PK)
 * - prescriptionCode (UNIQUE)
 * - customerId (FK, nullable)
 * - createdBy (FK)
 * - prescriptionDate
 * - prescriberName
 * - facilityName
 * - notes
 * - createdAt
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class PrescriptionRepository {
    
    private final Database database;
    
    @Inject
    public PrescriptionRepository(Database database) {
        this.database = database;
    }
    
    /**
     * Lấy đơn thuốc theo ID
     */
    public Optional<Prescription> findById(Long prescriptionId) {
        return findById(prescriptionId, null);
    }

    public Optional<Prescription> findById(Long prescriptionId, Long branchScope) {
        String sql = "SELECT * FROM sales.Prescriptions WHERE PrescriptionId = ?" + branchPredicate(branchScope);
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, prescriptionId);
            bindBranchScope(stmt, 2, branchScope);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToPrescription(rs));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access prescription records", e);
        }
        return Optional.empty();
    }
    
    /**
     * Lấy đơn thuốc theo mã đơn
     */
    public Optional<Prescription> findByCode(String prescriptionCode) {
        return findByCode(prescriptionCode, null);
    }

    public Optional<Prescription> findByCode(String prescriptionCode, Long branchScope) {
        String sql = "SELECT * FROM sales.Prescriptions WHERE PrescriptionCode = ?" + branchPredicate(branchScope);
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, prescriptionCode);
            bindBranchScope(stmt, 2, branchScope);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToPrescription(rs));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access prescription records", e);
        }
        return Optional.empty();
    }
    
    /**
     * Lấy tất cả đơn thuốc của một khách hàng
     */
    public List<Prescription> findByCustomerId(Long customerId) {
        return findByCustomerId(customerId, null);
    }

    public List<Prescription> findByCustomerId(Long customerId, Long branchScope) {
        String sql = "SELECT * FROM sales.Prescriptions WHERE CustomerId = ?" + branchPredicate(branchScope)
                + " ORDER BY PrescriptionDate DESC";
        List<Prescription> prescriptions = new ArrayList<>();
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, customerId);
            bindBranchScope(stmt, 2, branchScope);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    prescriptions.add(mapRowToPrescription(rs));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access prescription records", e);
        }
        return prescriptions;
    }
    
    /**
     * Lấy đơn thuốc theo ngày
     */
    public List<Prescription> findByPrescriptionDate(LocalDate date) {
        return findByPrescriptionDate(date, null);
    }

    public List<Prescription> findByPrescriptionDate(LocalDate date, Long branchScope) {
        String sql = "SELECT * FROM sales.Prescriptions WHERE PrescriptionDate = ?" + branchPredicate(branchScope)
                + " ORDER BY CreatedAt DESC";
        List<Prescription> prescriptions = new ArrayList<>();
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setDate(1, java.sql.Date.valueOf(date));
            bindBranchScope(stmt, 2, branchScope);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    prescriptions.add(mapRowToPrescription(rs));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access prescription records", e);
        }
        return prescriptions;
    }
    
    /**
     * Lấy đơn thuốc theo người lập
     */
    public List<Prescription> findByCreatedBy(Long userId) {
        return findByCreatedBy(userId, null);
    }

    public List<Prescription> findAll(Long branchScope) {
        String sql = "SELECT * FROM sales.Prescriptions WHERE 1=1" + branchPredicate(branchScope)
                + " ORDER BY CreatedAt DESC";
        List<Prescription> prescriptions = new ArrayList<>();
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            bindBranchScope(stmt, 1, branchScope);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) prescriptions.add(mapRowToPrescription(rs));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access prescription records", e);
        }
        return prescriptions;
    }

    public List<Prescription> findByCreatedBy(Long userId, Long branchScope) {
        String sql = "SELECT * FROM sales.Prescriptions WHERE CreatedBy = ?" + branchPredicate(branchScope)
                + " ORDER BY CreatedAt DESC";
        List<Prescription> prescriptions = new ArrayList<>();
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, userId);
            bindBranchScope(stmt, 2, branchScope);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    prescriptions.add(mapRowToPrescription(rs));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access prescription records", e);
        }
        return prescriptions;
    }
    
    /**
     * Thêm đơn thuốc mới
     */
    public Long create(Prescription prescription) {
        String sql = "INSERT INTO sales.Prescriptions " +
                "(PrescriptionCode, CustomerId, BranchId, PrescriberName, FacilityName, PrescriptionDate, Notes, CreatedBy, CreatedAt, Status) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            stmt.setString(1, prescription.getPrescriptionCode());
            if (prescription.getCustomerId() != null) {
                stmt.setLong(2, prescription.getCustomerId());
            } else {
                stmt.setNull(2, java.sql.Types.BIGINT);
            }
            if (prescription.getBranchId() != null) {
                stmt.setLong(3, prescription.getBranchId());
            } else {
                stmt.setNull(3, java.sql.Types.INTEGER);
            }
            stmt.setString(4, prescription.getPrescriberName());
            stmt.setString(5, prescription.getFacilityName());
            stmt.setDate(6, java.sql.Date.valueOf(prescription.getPrescriptionDate()));
            stmt.setString(7, prescription.getNotes());
            stmt.setLong(8, prescription.getCreatedBy());
            stmt.setTimestamp(9, Timestamp.valueOf(prescription.getCreatedAt()));
            stmt.setString(10, prescription.getStatus().name());
            
            stmt.executeUpdate();
            
            try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access prescription records", e);
        }
        return null;
    }
    
    /**
     * Cập nhật đơn thuốc
     */
    public boolean update(Prescription prescription) {
        return update(prescription, null);
    }

    public boolean update(Prescription prescription, Long branchScope) {
        String sql = "UPDATE sales.Prescriptions SET " +
                "Notes = ?, FacilityName = ?, CustomerId = ?, PrescriberName = ?, PrescriptionDate = ? " +
                "WHERE PrescriptionId = ?" + branchPredicate(branchScope);
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, prescription.getNotes());
            stmt.setString(2, prescription.getFacilityName());
            if (prescription.getCustomerId() == null) stmt.setNull(3, Types.BIGINT);
            else stmt.setLong(3, prescription.getCustomerId());
            stmt.setString(4, prescription.getPrescriberName());
            stmt.setDate(5, java.sql.Date.valueOf(prescription.getPrescriptionDate()));
            stmt.setLong(6, prescription.getPrescriptionId());
            bindBranchScope(stmt, 7, branchScope);
            
            int rowsAffected = stmt.executeUpdate();
            return rowsAffected > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access prescription records", e);
        }

    }

    public boolean transitionStatus(Long prescriptionId, Prescription.PrescriptionStatus status,
                                     Long branchScope) {
        String sql = "UPDATE sales.Prescriptions SET Status=? WHERE PrescriptionId=?"
                + branchPredicate(branchScope);
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, status.name());
            stmt.setLong(2, prescriptionId);
            bindBranchScope(stmt, 3, branchScope);
            return stmt.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access prescription records", e);
        }
    }
    
    /**
     * Xóa đơn thuốc
     */
    public boolean delete(Long prescriptionId) {
        return delete(prescriptionId, null);
    }

    public boolean delete(Long prescriptionId, Long branchScope) {
        String sql = "DELETE FROM sales.Prescriptions WHERE PrescriptionId = ?" + branchPredicate(branchScope);
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, prescriptionId);
            bindBranchScope(stmt, 2, branchScope);
            int rowsAffected = stmt.executeUpdate();
            return rowsAffected > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access prescription records", e);
        }
    }
    
    /**
     * Lấy số lượng đơn thuốc của một khách hàng
     */
    public int getCountByCustomerId(Long customerId) {
        return getCountByCustomerId(customerId, null);
    }

    public int getCountByCustomerId(Long customerId, Long branchScope) {
        String sql = "SELECT COUNT(*) as count FROM sales.Prescriptions WHERE CustomerId = ?"
                + branchPredicate(branchScope);
        
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setLong(1, customerId);
            bindBranchScope(stmt, 2, branchScope);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("count");
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to access prescription records", e);
        }
        return 0;
    }
    
    /**
     * Map dòng ResultSet thành object Prescription
     */
    private Prescription mapRowToPrescription(ResultSet rs) throws SQLException {
        Prescription prescription = new Prescription();
        prescription.setPrescriptionId(rs.getLong("PrescriptionId"));
        prescription.setPrescriptionCode(rs.getString("PrescriptionCode"));
        
        Long customerId = rs.getLong("CustomerId");
        if (customerId > 0) {
            prescription.setCustomerId(customerId);
        }

        long branchId = rs.getLong("BranchId");
        if (!rs.wasNull()) {
            prescription.setBranchId(branchId);
        }
        
        prescription.setPrescriberName(rs.getString("PrescriberName"));
        prescription.setFacilityName(rs.getString("FacilityName"));
        
        java.sql.Date prescriptionDate = rs.getDate("PrescriptionDate");
        if (prescriptionDate != null) {
            prescription.setPrescriptionDate(prescriptionDate.toLocalDate());
        }
        
        prescription.setNotes(rs.getString("Notes"));
        prescription.setCreatedBy(rs.getLong("CreatedBy"));
        prescription.setStatus(Prescription.PrescriptionStatus.valueOf(
                rs.getString("Status") == null ? "DRAFT" : rs.getString("Status")));
        
        Timestamp createdAt = rs.getTimestamp("CreatedAt");
        if (createdAt != null) {
            prescription.setCreatedAt(createdAt.toLocalDateTime());
        }
        
        return prescription;
    }

    private String branchPredicate(Long branchScope) {
        return branchScope == null ? " AND BranchId IS NOT NULL" : " AND BranchId = ?";
    }

    private void bindBranchScope(PreparedStatement statement, int parameterIndex, Long branchScope)
            throws SQLException {
        if (branchScope != null) {
            statement.setLong(parameterIndex, branchScope);
        }
    }
}
