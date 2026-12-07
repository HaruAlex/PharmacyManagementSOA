package controllers;

import play.mvc.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import play.libs.Json;
import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.sql.Connection;
import play.db.Database;
import com.ecwid.consul.v1.ConsulClient;

/**
 * Bộ điều khiển xử lý kiểm tra tình trạng hoạt động cho Consul.
 * 
 * API: GET /health
 * Consul gọi API này mỗi 10 giây để kiểm tra dịch vụ.
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class HealthController extends Controller {
    
    private final Database database;
    private final ConsulClient consulClient;
    
    @Inject
    public HealthController(Database database, ConsulClient consulClient) {
        this.database = database;
        this.consulClient = consulClient;
    }
    
    /**
     * API kiểm tra tình trạng hoạt động cơ bản.
     * 
     * @return HTTP 200 nếu dịch vụ hoạt động bình thường;
     *         HTTP 503 nếu dịch vụ tạm thời không khả dụng.
     */
    public Result health() {
        ObjectNode response = Json.newObject();
        
        try {
            // Kiểm tra kết nối cơ sở dữ liệu.
            boolean dbHealthy = kiemTraDatabase();
            
            if (dbHealthy) {
                response.put("status", "healthy");
                response.put("service", "catalog-service");
                response.put("instance", System.getProperty("service.instance.id", "catalog-1"));
                response.put("timestamp", Instant.now().toString());
                return ok(response);
            } else {
                response.put("status", "unhealthy");
                response.put("reason", "Database connection failed");
                return status(503, response);
            }
            
        } catch (Exception e) {
            response.put("status", "unhealthy");
            response.put("error", e.getMessage());
            return status(503, response);
        }
    }
    
    /**
     * API kiểm tra chi tiết (không bắt buộc).
     * Trả về các thông số hoạt động chi tiết của hệ thống.
     */
    public Result detailedHealth() {
        ObjectNode response = Json.newObject();
        response.put("status", "healthy");
        
        // Kiểm tra cơ sở dữ liệu.
        ObjectNode database = Json.newObject();
        try {
            long startTime = System.currentTimeMillis();
            boolean dbOk = kiemTraDatabase();
            long responseTime = System.currentTimeMillis() - startTime;
            
            database.put("connected", dbOk);
            database.put("responseTime", responseTime + "ms");
        } catch (Exception e) {
            database.put("connected", false);
            database.put("error", e.getMessage());
        }
        response.set("database", database);
        
        // Thông số bộ nhớ.
        ObjectNode memory = Json.newObject();
        Runtime runtime = Runtime.getRuntime();
        memory.put("used", runtime.totalMemory() - runtime.freeMemory());
        memory.put("free", runtime.freeMemory());
        memory.put("total", runtime.totalMemory());
        memory.put("max", runtime.maxMemory());
        response.set("memory", memory);
        
        // Thông tin JVM.
        ObjectNode jvm = Json.newObject();
        jvm.put("version", System.getProperty("java.version"));
        jvm.put("vendor", System.getProperty("java.vendor"));
        response.set("jvm", jvm);
        
        return ok(response);
    }
    
    /**
     * Kiểm tra kết nối cơ sở dữ liệu.
     * 
     * @return true nếu cơ sở dữ liệu hoạt động bình thường; false nếu xảy ra lỗi.
     */
    private boolean kiemTraDatabase() {
        try (Connection conn = database.getConnection()) {
            return conn.isValid(3); // Timeout 3 giây
        } catch (Exception e) {
            return false;
        }
    }
}
