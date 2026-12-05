package controllers;

import play.Logger;
import play.db.Database;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Result;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

@Singleton
public class InternalReferenceController extends Controller {
    private final Database database;

    @Inject
    public InternalReferenceController(Database database) {
        this.database = database;
    }

    public Result supplierExists(int id) {
        return exists("SELECT 1 FROM catalog.Suppliers WHERE SupplierId=? AND IsActive=1", id, "supplier");
    }

    public Result branchExists(int id) {
        return exists("SELECT 1 FROM catalog.Branches WHERE BranchId=? AND IsActive=1", id, "branch");
    }

    public Result drugExists(int id) {
        return exists("SELECT 1 FROM catalog.Drugs WHERE DrugId=? AND IsActive=1", id, "drug");
    }

    private Result exists(String sql, int id, String referenceType) {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return ok(Json.newObject().put("exists", result.next()));
            }
        } catch (SQLException e) {
            Logger.error("Failed to check " + referenceType + " reference " + id, e);
            return internalServerError(Json.newObject().put("error", "Unable to validate " + referenceType));
        }
    }
}
