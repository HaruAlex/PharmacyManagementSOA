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

    public Result userExists(int id) {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT 1 FROM auth.Users WHERE UserId=? AND IsActive=1")) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return ok(Json.newObject().put("exists", result.next()));
            }
        } catch (SQLException e) {
            Logger.error("Failed to check user reference " + id, e);
            return internalServerError(Json.newObject().put("error", "Unable to validate user"));
        }
    }
}
