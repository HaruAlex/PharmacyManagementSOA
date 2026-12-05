package repository;

import org.mindrot.jbcrypt.BCrypt;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

@Singleton
public class AuthRepository {
    private final Database database;

    @Inject
    public AuthRepository(Database database) {
        this.database = database;
    }

    public User authenticate(String username, String password) throws Exception {
        int userId;
        String hash;
        boolean active;
        boolean locked;
        String fullName;
        String email;
        String role;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT u.UserId, u.PasswordHash, u.IsLocked, u.IsActive, u.FullName, u.Email, r.RoleCode " +
                             "FROM auth.Users u JOIN auth.Roles r ON r.RoleId = u.RoleId " +
                             "WHERE u.Username = ? AND r.IsActive = 1")) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                userId = result.getInt("UserId");
                hash = result.getString("PasswordHash");
                active = result.getBoolean("IsActive");
                locked = result.getBoolean("IsLocked");
                fullName = result.getString("FullName");
                email = result.getString("Email");
                role = result.getString("RoleCode");
            }
            if (!active || locked || !verifyPassword(password, hash)) {
                recordFailedAttempt(connection, userId);
                return null;
            }
            User user = new User(userId, username, fullName, email, role);
            user.branchIds.addAll(readIntegerList(connection,
                    "SELECT BranchId FROM auth.UserBranches WHERE UserId = ?", userId));
            user.permissions.addAll(readStringList(connection,
                    "SELECT p.PermissionCode FROM auth.RolePermissions rp " +
                            "JOIN auth.Permissions p ON p.PermissionId = rp.PermissionId " +
                            "WHERE rp.RoleId = (SELECT RoleId FROM auth.Users WHERE UserId = ?)",
                    userId));
            try (PreparedStatement reset = connection.prepareStatement(
                    "UPDATE auth.Users SET FailedLoginCount = 0, UpdatedAt = SYSDATETIME() WHERE UserId = ?")) {
                reset.setInt(1, userId);
                reset.executeUpdate();
            }
            return user;
        }
    }

    private boolean verifyPassword(String password, String hash) {
        if (hash == null || !hash.startsWith("$2")) return false;
        try {
            return BCrypt.checkpw(password, hash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private void recordFailedAttempt(Connection connection, int userId) throws Exception {
        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE auth.Users SET FailedLoginCount = FailedLoginCount + 1, UpdatedAt = SYSDATETIME() WHERE UserId = ?")) {
            update.setInt(1, userId);
            update.executeUpdate();
        }
    }

    private List<Integer> readIntegerList(Connection connection, String sql, int userId) throws Exception {
        List<Integer> values = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) values.add(result.getInt(1));
            }
        }
        return values;
    }

    private List<String> readStringList(Connection connection, String sql, int userId) throws Exception {
        List<String> values = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) values.add(result.getString(1));
            }
        }
        return values;
    }

    public static final class User {
        public final int userId;
        public final String username;
        public final String fullName;
        public final String email;
        public final String role;
        public final List<Integer> branchIds = new ArrayList<>();
        public final List<String> permissions = new ArrayList<>();

        private User(int userId, String username, String fullName, String email, String role) {
            this.userId = userId;
            this.username = username;
            this.fullName = fullName;
            this.email = email;
            this.role = role;
        }
    }
}
