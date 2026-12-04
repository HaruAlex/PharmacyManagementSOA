package repositories;

import models.Promotion;
import play.db.Database;

import javax.inject.Inject;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;

public class PromotionRepository {
    private final Database database;

    @Inject
    public PromotionRepository(Database database) {
        this.database = database;
    }

    public Optional<Promotion> findActiveByCode(String code, LocalDate date) {
        String sql = "SELECT PromotionCode, DiscountPercent, StartDate, EndDate, IsActive " +
                "FROM sales.Promotions " +
                "WHERE PromotionCode = ? AND IsActive = 1 AND StartDate <= ? AND EndDate >= ?";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, code);
            statement.setDate(2, java.sql.Date.valueOf(date));
            statement.setDate(3, java.sql.Date.valueOf(date));
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    Promotion promotion = new Promotion();
                    promotion.setCode(result.getString("PromotionCode"));
                    promotion.setDiscountPercent(result.getBigDecimal("DiscountPercent"));
                    promotion.setStartDate(result.getDate("StartDate").toLocalDate());
                    promotion.setEndDate(result.getDate("EndDate").toLocalDate());
                    promotion.setActive(result.getBoolean("IsActive"));
                    return Optional.of(promotion);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load promotion " + code, e);
        }
        return Optional.empty();
    }
}
