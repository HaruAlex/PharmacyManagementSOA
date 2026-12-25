package controllers;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import play.db.Database;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Result;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.Connection;
import java.time.Instant;

/**
 * Endpoint kiểm tra sức khỏe cho Consul (GET /health).
 * Không yêu cầu GEMINI_API_KEY để tránh làm gián đoạn startup và cô lập lỗi.
 */
@Singleton
public class HealthController extends Controller {
    private final Database database;
    private final Config config;

    @Inject
    public HealthController(Database database, Config config) {
        this.database = database;
        this.config = config;
    }

    public Result health() {
        ObjectNode response = Json.newObject();
        String instanceId = config.hasPath("service.instance.id")
                ? config.getString("service.instance.id")
                : "ai-1";
        boolean geminiConfigured = config.hasPath("ai.gemini.api-key")
                && !config.getString("ai.gemini.api-key").isBlank()
                && !config.getString("ai.gemini.api-key").startsWith("replace-with-");

        boolean dbHealthy = checkDatabase();
        response.put("service", "ai-service");
        response.put("instance", instanceId);
        response.put("database", dbHealthy ? "connected" : "disconnected");
        response.put("geminiConfigured", geminiConfigured);
        response.put("timestamp", Instant.now().toString());

        if (dbHealthy) {
            response.put("status", "healthy");
            return ok(response);
        }
        response.put("status", "unhealthy");
        response.put("reason", "Database connection failed");
        return status(503, response);
    }

    private boolean checkDatabase() {
        try (Connection conn = database.getConnection()) {
            return conn.isValid(3);
        } catch (Exception e) {
            return false;
        }
    }
}
