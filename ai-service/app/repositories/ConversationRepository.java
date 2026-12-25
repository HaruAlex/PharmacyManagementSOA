package repositories;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import models.Citation;
import models.Conversation;
import models.Message;
import models.PagedResult;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * JDBC repository cho phiên hội thoại và tin nhắn trong schema ai.
 * Mọi thao tác đọc/sửa/xóa phiên đều cô lập theo UserId sở hữu.
 */
@Singleton
public class ConversationRepository {
    public static final String DEFAULT_TITLE = "Cuộc hội thoại mới";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Database database;

    @Inject
    public ConversationRepository(Database database) {
        this.database = database;
    }

    public PagedResult<Conversation> listByUser(int userId, String keyword, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        boolean hasKeyword = keyword != null && !keyword.isBlank();

        String where = " WHERE UserId = ?" + (hasKeyword ? " AND Title LIKE ?" : "");
        String countSql = "SELECT COUNT(*) FROM ai.Conversations" + where;
        String selectSql = "SELECT * FROM ai.Conversations" + where
                + " ORDER BY UpdatedAt DESC, ConversationId DESC"
                + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        return database.withConnection(conn -> {
            long total = 0;
            try (PreparedStatement countStmt = conn.prepareStatement(countSql)) {
                countStmt.setInt(1, userId);
                if (hasKeyword) {
                    countStmt.setNString(2, "%" + keyword.trim() + "%");
                }
                try (ResultSet rs = countStmt.executeQuery()) {
                    if (rs.next()) {
                        total = rs.getLong(1);
                    }
                }
            }

            List<Conversation> items = new ArrayList<>();
            try (PreparedStatement stmt = conn.prepareStatement(selectSql)) {
                int idx = 1;
                stmt.setInt(idx++, userId);
                if (hasKeyword) {
                    stmt.setNString(idx++, "%" + keyword.trim() + "%");
                }
                stmt.setInt(idx++, safePage * safeSize);
                stmt.setInt(idx, safeSize);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        items.add(mapConversation(rs));
                    }
                }
            }
            return new PagedResult<>(items, safePage, safeSize, total);
        });
    }

    public Conversation create(int userId, String roleCode, Integer branchId, String title, String pageContext) {
        String finalTitle = (title == null || title.isBlank()) ? DEFAULT_TITLE : truncate(title.trim(), 150);
        String finalPage = pageContext == null || pageContext.isBlank() ? null : truncate(pageContext.trim(), 150);

        return database.withConnection(conn -> {
            String sql = "INSERT INTO ai.Conversations (UserId, RoleCode, BranchId, Title, PageContext, MessageCount) "
                    + "VALUES (?, ?, ?, ?, ?, 0)";
            int newId;
            try (PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setInt(1, userId);
                stmt.setString(2, roleCode);
                if (branchId == null) stmt.setNull(3, Types.INTEGER); else stmt.setInt(3, branchId);
                stmt.setNString(4, finalTitle);
                if (finalPage == null) stmt.setNull(5, Types.VARCHAR); else stmt.setString(5, finalPage);
                stmt.executeUpdate();
                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Failed to retrieve generated ConversationId");
                    }
                    newId = keys.getInt(1);
                }
            }
            Conversation conv = new Conversation();
            conv.setConversationId(newId);
            conv.setUserId(userId);
            conv.setRoleCode(roleCode);
            conv.setBranchId(branchId);
            conv.setTitle(finalTitle);
            conv.setPageContext(finalPage);
            conv.setMessageCount(0);
            Instant now = Instant.now();
            conv.setCreatedAt(now);
            conv.setUpdatedAt(now);
            return conv;
        });
    }

    public Optional<Conversation> findOwned(int conversationId, int userId) {
        return database.withConnection(conn -> {
            String sql = "SELECT * FROM ai.Conversations WHERE ConversationId = ? AND UserId = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, conversationId);
                stmt.setInt(2, userId);
                try (ResultSet rs = stmt.executeQuery()) {
                    return rs.next() ? Optional.of(mapConversation(rs)) : Optional.empty();
                }
            }
        });
    }

    public PagedResult<Message> listMessages(int conversationId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(200, Math.max(1, size));
        return database.withConnection(conn -> {
            long total = 0;
            try (PreparedStatement countStmt = conn.prepareStatement(
                    "SELECT COUNT(*) FROM ai.Messages WHERE ConversationId = ?")) {
                countStmt.setInt(1, conversationId);
                try (ResultSet rs = countStmt.executeQuery()) {
                    if (rs.next()) total = rs.getLong(1);
                }
            }
            List<Message> items = new ArrayList<>();
            String sql = "SELECT * FROM ai.Messages WHERE ConversationId = ? "
                    + "ORDER BY CreatedAt ASC, MessageId ASC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, conversationId);
                stmt.setInt(2, safePage * safeSize);
                stmt.setInt(3, safeSize);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) items.add(mapMessage(rs));
                }
            }
            return new PagedResult<>(items, safePage, safeSize, total);
        });
    }

    public List<Message> findRecentMessages(int conversationId, int maxMessages) {
        int limit = Math.max(0, maxMessages);
        if (limit == 0) {
            return List.of();
        }
        return database.withConnection(conn -> {
            String sql = "SELECT TOP (?) * FROM ai.Messages WHERE ConversationId = ? "
                    + "ORDER BY CreatedAt DESC, MessageId DESC";
            List<Message> items = new ArrayList<>();
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, limit);
                stmt.setInt(2, conversationId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) items.add(mapMessage(rs));
                }
            }
            Collections.reverse(items);
            return items;
        });
    }

    public boolean updateTitle(int conversationId, int userId, String title) {
        String clean = truncate(title.trim(), 150);
        return database.withConnection(conn -> {
            String sql = "UPDATE ai.Conversations SET Title = ?, UpdatedAt = SYSDATETIME() "
                    + "WHERE ConversationId = ? AND UserId = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setNString(1, clean);
                stmt.setInt(2, conversationId);
                stmt.setInt(3, userId);
                return stmt.executeUpdate() > 0;
            }
        });
    }

    public boolean deleteOwned(int conversationId, int userId) {
        return database.withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement(
                    "DELETE FROM ai.Conversations WHERE ConversationId = ? AND UserId = ?")) {
                stmt.setInt(1, conversationId);
                stmt.setInt(2, userId);
                return stmt.executeUpdate() > 0;
            }
        });
    }

    public String saveTurn(int conversationId, Message userMsg, Message assistantMsg, String autoTitleCandidate) {
        return database.withConnection(conn -> {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                int userMsgId = insertMessage(conn, conversationId, userMsg);
                int assistantMsgId = insertMessage(conn, conversationId, assistantMsg);
                userMsg.setMessageId(userMsgId);
                assistantMsg.setMessageId(assistantMsgId);
                Instant now = Instant.now();
                userMsg.setCreatedAt(now);
                assistantMsg.setCreatedAt(now);

                String currentTitle = DEFAULT_TITLE;
                try (PreparedStatement sel = conn.prepareStatement(
                        "SELECT Title FROM ai.Conversations WHERE ConversationId = ?")) {
                    sel.setInt(1, conversationId);
                    try (ResultSet rs = sel.executeQuery()) {
                        if (rs.next()) currentTitle = rs.getNString(1);
                    }
                }

                String newTitle = currentTitle;
                if ((currentTitle == null || currentTitle.isBlank() || DEFAULT_TITLE.equals(currentTitle))
                        && autoTitleCandidate != null && !autoTitleCandidate.isBlank()) {
                    newTitle = truncate(autoTitleCandidate.trim().replaceAll("\\s+", " "), 80);
                }

                String upd = "UPDATE ai.Conversations SET Title = ?, MessageCount = MessageCount + 2, "
                        + "UpdatedAt = SYSDATETIME() WHERE ConversationId = ?";
                try (PreparedStatement stmt = conn.prepareStatement(upd)) {
                    stmt.setNString(1, newTitle);
                    stmt.setInt(2, conversationId);
                    stmt.executeUpdate();
                }
                conn.commit();
                return newTitle;
            } catch (SQLException e) {
                conn.rollback();
                throw new RuntimeException("Lỗi lưu lượt hội thoại AI", e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        });
    }

    private int insertMessage(java.sql.Connection conn, int conversationId, Message msg) throws SQLException {
        String sql = "INSERT INTO ai.Messages "
                + "(ConversationId, SenderRole, Content, AnswerType, CitationsJson, PageContext, BranchId, "
                + "LatencyMs, PromptTokens, CompletionTokens) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, conversationId);
            stmt.setString(2, msg.getSenderRole());
            stmt.setNString(3, msg.getContent());
            if (msg.getAnswerType() == null) stmt.setNull(4, Types.VARCHAR); else stmt.setString(4, msg.getAnswerType());
            String citationsJson = serializeCitations(msg.getCitations());
            if (citationsJson == null) stmt.setNull(5, Types.NVARCHAR); else stmt.setNString(5, citationsJson);
            if (msg.getPageContext() == null) stmt.setNull(6, Types.VARCHAR);
            else stmt.setString(6, truncate(msg.getPageContext(), 150));
            if (msg.getBranchId() == null) stmt.setNull(7, Types.INTEGER); else stmt.setInt(7, msg.getBranchId());
            if (msg.getLatencyMs() == null) stmt.setNull(8, Types.INTEGER); else stmt.setInt(8, msg.getLatencyMs());
            if (msg.getPromptTokens() == null) stmt.setNull(9, Types.INTEGER); else stmt.setInt(9, msg.getPromptTokens());
            if (msg.getCompletionTokens() == null) stmt.setNull(10, Types.INTEGER);
            else stmt.setInt(10, msg.getCompletionTokens());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Failed to retrieve MessageId");
                return keys.getInt(1);
            }
        }
    }

    private Conversation mapConversation(ResultSet rs) throws SQLException {
        Conversation conv = new Conversation();
        conv.setConversationId(rs.getInt("ConversationId"));
        conv.setUserId(rs.getInt("UserId"));
        conv.setRoleCode(rs.getString("RoleCode"));
        int branch = rs.getInt("BranchId");
        conv.setBranchId(rs.wasNull() ? null : branch);
        conv.setTitle(rs.getNString("Title"));
        conv.setPageContext(rs.getString("PageContext"));
        conv.setMessageCount(rs.getInt("MessageCount"));
        Timestamp created = rs.getTimestamp("CreatedAt");
        conv.setCreatedAt(created == null ? null : created.toInstant());
        Timestamp updated = rs.getTimestamp("UpdatedAt");
        conv.setUpdatedAt(updated == null ? null : updated.toInstant());
        return conv;
    }

    private Message mapMessage(ResultSet rs) throws SQLException {
        Message msg = new Message();
        msg.setMessageId(rs.getInt("MessageId"));
        msg.setConversationId(rs.getInt("ConversationId"));
        msg.setSenderRole(rs.getString("SenderRole"));
        msg.setContent(rs.getNString("Content"));
        msg.setAnswerType(rs.getString("AnswerType"));
        msg.setCitations(deserializeCitations(rs.getNString("CitationsJson")));
        msg.setPageContext(rs.getString("PageContext"));
        int branch = rs.getInt("BranchId");
        msg.setBranchId(rs.wasNull() ? null : branch);
        int lat = rs.getInt("LatencyMs");
        msg.setLatencyMs(rs.wasNull() ? null : lat);
        int pt = rs.getInt("PromptTokens");
        msg.setPromptTokens(rs.wasNull() ? null : pt);
        int ct = rs.getInt("CompletionTokens");
        msg.setCompletionTokens(rs.wasNull() ? null : ct);
        Timestamp created = rs.getTimestamp("CreatedAt");
        msg.setCreatedAt(created == null ? null : created.toInstant());
        return msg;
    }

    private String serializeCitations(List<Citation> citations) {
        if (citations == null || citations.isEmpty()) return null;
        try {
            return MAPPER.writeValueAsString(citations);
        } catch (Exception e) {
            return null;
        }
    }

    private List<Citation> deserializeCitations(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            JsonNode arr = MAPPER.readTree(json);
            if (!arr.isArray()) return List.of();
            List<Citation> list = new ArrayList<>();
            for (JsonNode n : arr) {
                list.add(new Citation(
                        n.path("documentId").asInt(),
                        n.path("documentTitle").asText(""),
                        n.path("sectionTitle").asText(""),
                        n.path("chunkId").asInt()));
            }
            return list;
        } catch (Exception e) {
            return List.of();
        }
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
