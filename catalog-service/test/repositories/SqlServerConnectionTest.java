package repositories;

import org.junit.Test;
import play.db.Database;
import play.db.Databases;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.Assert.*;

/**
 * Test để xác nhận có thể kết nối và test với SQL Server thật.
 * Test này SẼ KẾT NỐI với SQL Server thật trên máy local.
 * 
 * Để chạy test này:
 * 1. Đảm bảo SQL Server đang chạy
 * 2. Database PharmacyManagementSOA đã tồn tại
 * 3. Set environment variables: DATABASE_URL, DATABASE_USER, DATABASE_PASSWORD
 * 4. Chạy: cd catalog-service && sbt "testOnly repositories.SqlServerConnectionTest"
 */
public class SqlServerConnectionTest {

    @Test
    public void canConnectToRealSqlServer() {
        // Lấy thông tin kết nối từ environment variables hoặc dùng mặc định
        String url = System.getenv("DATABASE_URL");
        String username = System.getenv("DATABASE_USER");
        String password = System.getenv("DATABASE_PASSWORD");

        // Fallback to defaults if not set
        if (url == null || url.isEmpty()) {
            url = "jdbc:sqlserver://127.0.0.1:1433;databaseName=PharmacyManagementSOA;encrypt=false;trustServerCertificate=true";
        }
        if (username == null || username.isEmpty()) {
            username = "sa";
        }
        if (password == null || password.isEmpty()) {
            password = "123456";
        }

        System.out.println("🔍 Testing SQL Server Connection...");
        System.out.println("URL: " + url);
        System.out.println("User: " + username);

        // Tạo database connection
        java.util.Map<String, Object> config = new java.util.HashMap<>();
        config.put("username", username);
        config.put("password", password);
        
        Database database = Databases.createFrom(
            "com.microsoft.sqlserver.jdbc.SQLServerDriver",
            url,
            config
        );

        try {
            // Test 1: Basic connection
            database.withConnection(connection -> {
                System.out.println("\n✓ Connection successful!");
                
                // Test 2: Get SQL Server version
                try (Statement stmt = connection.createStatement();
                     ResultSet rs = stmt.executeQuery("SELECT @@VERSION as Version")) {
                    if (rs.next()) {
                        String version = rs.getString("Version");
                        System.out.println("\n📊 SQL Server Version:");
                        System.out.println(version.substring(0, Math.min(version.length(), 200)));
                        assertNotNull("Version should not be null", version);
                        assertTrue("Should be SQL Server", version.contains("SQL Server"));
                    }
                }

                // Test 3: Count tables in catalog schema
                try (Statement stmt = connection.createStatement();
                     ResultSet rs = stmt.executeQuery(
                         "SELECT COUNT(*) as TableCount FROM sys.tables t " +
                         "JOIN sys.schemas s ON t.schema_id = s.schema_id " +
                         "WHERE s.name = 'catalog'")) {
                    if (rs.next()) {
                        int tableCount = rs.getInt("TableCount");
                        System.out.println("\n📊 Catalog schema tables: " + tableCount);
                        assertTrue("Catalog should have tables", tableCount > 0);
                    }
                }

                // Test 4: Check if Branches table exists and has data
                try (Statement stmt = connection.createStatement();
                     ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM catalog.Branches")) {
                    if (rs.next()) {
                        int rowCount = rs.getInt(1);  // Get first column instead of by name
                        System.out.println("📊 Branches count: " + rowCount);
                        assertTrue("Should be able to query Branches", rowCount >= 0);
                    }
                }

                // Test 5: Write test - insert and delete
                String testCode = "JUNIT_" + (System.currentTimeMillis() % 100000);  // Shorter code
                int insertedId = 0;
                
                try (Statement stmt = connection.createStatement()) {
                    String insertSql = String.format(
                        "INSERT INTO catalog.Branches (BranchCode, BranchName, BranchType, IsActive) " +
                        "OUTPUT INSERTED.BranchId " +
                        "VALUES ('%s', 'JUnit Test Branch', 'PHARMACY', 0)",
                        testCode
                    );
                    
                    ResultSet rs = stmt.executeQuery(insertSql);
                    if (rs.next()) {
                        insertedId = rs.getInt(1);
                        System.out.println("\n✓ Insert test successful! ID: " + insertedId);
                        assertTrue("Inserted ID should be positive", insertedId > 0);
                    }
                }

                // Clean up
                if (insertedId > 0) {
                    try (Statement stmt = connection.createStatement()) {
                        int deleted = stmt.executeUpdate(
                            "DELETE FROM catalog.Branches WHERE BranchId = " + insertedId
                        );
                        System.out.println("✓ Cleanup successful! Deleted " + deleted + " row(s)");
                        assertEquals("Should delete exactly 1 row", 1, deleted);
                    }
                }

                System.out.println("\n🎉 All SQL Server tests passed!");
                return null;
            });

        } finally {
            // Clean up database connection
            database.shutdown();
        }
    }

    @Test
    public void canUseTransactions() {
        String url = System.getenv("DATABASE_URL");
        String username = System.getenv("DATABASE_USER");
        String password = System.getenv("DATABASE_PASSWORD");

        if (url == null) url = "jdbc:sqlserver://127.0.0.1:1433;databaseName=PharmacyManagementSOA;encrypt=false;trustServerCertificate=true";
        if (username == null) username = "sa";
        if (password == null) password = "123456";

        java.util.Map<String, Object> config = new java.util.HashMap<>();
        config.put("username", username);
        config.put("password", password);

        Database database = Databases.createFrom(
            "com.microsoft.sqlserver.jdbc.SQLServerDriver",
            url,
            config
        );

        try {
            System.out.println("\n🔄 Testing transactions...");
            
            database.withConnection(false, connection -> {  // autocommit = false
                String testCode = "TX_" + (System.currentTimeMillis() % 100000);  // Shorter
                int insertedId = 0;

                try (Statement stmt = connection.createStatement()) {
                    // Start transaction
                    connection.setAutoCommit(false);
                    System.out.println("  Transaction started");

                    // Insert test record
                    String insertSql = String.format(
                        "INSERT INTO catalog.Branches (BranchCode, BranchName, BranchType, IsActive) " +
                        "OUTPUT INSERTED.BranchId " +
                        "VALUES ('%s', 'Transaction Test', 'PHARMACY', 0)",
                        testCode
                    );
                    
                    ResultSet rs = stmt.executeQuery(insertSql);
                    if (rs.next()) {
                        insertedId = rs.getInt(1);
                        System.out.println("  Inserted record ID: " + insertedId);
                    }

                    // Check it exists
                    ResultSet checkRs = stmt.executeQuery(
                        "SELECT COUNT(*) FROM catalog.Branches WHERE BranchId = " + insertedId
                    );
                    checkRs.next();
                    int countBeforeRollback = checkRs.getInt(1);
                    System.out.println("  Count before rollback: " + countBeforeRollback);
                    assertEquals("Should exist in transaction", 1, countBeforeRollback);

                    // Rollback
                    connection.rollback();
                    System.out.println("  Transaction rolled back");

                    // Check it doesn't exist
                    ResultSet afterRs = stmt.executeQuery(
                        "SELECT COUNT(*) FROM catalog.Branches WHERE BranchId = " + insertedId
                    );
                    afterRs.next();
                    int countAfterRollback = afterRs.getInt(1);
                    System.out.println("  Count after rollback: " + countAfterRollback);
                    assertEquals("Should NOT exist after rollback", 0, countAfterRollback);

                    System.out.println("✓ Transaction rollback works correctly!");

                } catch (Exception e) {
                    connection.rollback();
                    throw e;
                }

                return null;
            });

        } catch (Exception e) {
            fail("Transaction test failed: " + e.getMessage());
        } finally {
            database.shutdown();
        }
    }
}
