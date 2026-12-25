package repositories;

import models.DocumentChunk;
import models.KnowledgeDocument;
import models.KnowledgeFilter;
import models.PagedResult;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * JDBC repository quản lý tài liệu tri thức, phân quyền vai trò và chunks vector trong schema ai.
 */
@Singleton
public class KnowledgeRepository {
    private final Database database;

    @Inject
    public KnowledgeRepository(Database database) {
        this.database = database;
    }

    public PagedResult<KnowledgeDocument> list(KnowledgeFilter filter) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();

        if (filter.getKeyword() != null && !filter.getKeyword().isBlank()) {
            where.append(" AND (d.Title LIKE ? OR d.OriginalFileName LIKE ?)");
            String like = "%" + filter.getKeyword().trim() + "%";
            params.add(like);
            params.add(like);
        }
        if (filter.getCategory() != null && !filter.getCategory().isBlank()) {
            where.append(" AND d.Category = ?");
            params.add(filter.getCategory().trim().toUpperCase());
        }
        if (filter.getRoleCode() != null && !filter.getRoleCode().isBlank()) {
            where.append(" AND EXISTS (SELECT 1 FROM ai.KnowledgeDocumentRoles r WHERE r.DocumentId = d.DocumentId AND r.RoleCode = ?)");
            params.add(filter.getRoleCode().trim().toUpperCase());
        }
        if (filter.isGlobalBranchOnly()) {
            where.append(" AND d.BranchId IS NULL");
        } else if (filter.getBranchId() != null) {
            where.append(" AND d.BranchId = ?");
            params.add(filter.getBranchId());
        }
        if (filter.getActive() != null) {
            where.append(" AND d.IsActive = ?");
            params.add(filter.getActive());
        }
        if (filter.getIndexStatus() != null && !filter.getIndexStatus().isBlank()) {
            where.append(" AND d.IndexStatus = ?");
            params.add(filter.getIndexStatus().trim().toUpperCase());
        }

        String countSql = "SELECT COUNT(*) FROM ai.KnowledgeDocuments d" + where;
        String selectSql = "SELECT d.* FROM ai.KnowledgeDocuments d" + where
                + " ORDER BY COALESCE(d.UpdatedAt, d.CreatedAt) DESC, d.DocumentId DESC"
                + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        return database.withConnection(conn -> {
            long total = 0;
            try (PreparedStatement countStmt = conn.prepareStatement(countSql)) {
                bindParams(countStmt, params);
                try (ResultSet rs = countStmt.executeQuery()) {
                    if (rs.next()) {
                        total = rs.getLong(1);
                    }
                }
            }

            List<KnowledgeDocument> docs = new ArrayList<>();
            List<Integer> ids = new ArrayList<>();
            try (PreparedStatement stmt = conn.prepareStatement(selectSql)) {
                int idx = bindParams(stmt, params);
                stmt.setInt(idx++, filter.getPage() * filter.getSize());
                stmt.setInt(idx, filter.getSize());
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        KnowledgeDocument doc = mapDocument(rs);
                        docs.add(doc);
                        ids.add(doc.getDocumentId());
                    }
                }
            }

            Map<Integer, List<String>> roleMap = loadRoles(conn, ids);
            for (KnowledgeDocument doc : docs) {
                doc.setRoles(roleMap.getOrDefault(doc.getDocumentId(), List.of()));
            }
            return new PagedResult<>(docs, filter.getPage(), filter.getSize(), total);
        });
    }

    public Optional<KnowledgeDocument> findById(int documentId) {
        return database.withConnection(conn -> {
            String sql = "SELECT * FROM ai.KnowledgeDocuments WHERE DocumentId = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, documentId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    KnowledgeDocument doc = mapDocument(rs);
                    doc.setRoles(loadRoles(conn, List.of(documentId)).getOrDefault(documentId, List.of()));
                    return Optional.of(doc);
                }
            }
        });
    }

    public Optional<KnowledgeDocument> findByDocCode(String docCode) {
        return database.withConnection(conn -> {
            String sql = "SELECT * FROM ai.KnowledgeDocuments WHERE DocCode = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, docCode);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    KnowledgeDocument doc = mapDocument(rs);
                    doc.setRoles(loadRoles(conn, List.of(doc.getDocumentId())).getOrDefault(doc.getDocumentId(), List.of()));
                    return Optional.of(doc);
                }
            }
        });
    }

    public KnowledgeDocument create(KnowledgeDocument doc, List<String> roles) {
        return database.withConnection(conn -> {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                String sql = "INSERT INTO ai.KnowledgeDocuments "
                        + "(DocCode, Title, Category, SourceType, FileType, OriginalFileName, StoredFilePath, "
                        + "FileSizeBytes, ContentHash, BranchId, IsActive, IndexStatus, ChunkCount, LastError, CreatedBy) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, NULL, ?)";
                int newId;
                try (PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    setNullableString(stmt, 1, doc.getDocCode());
                    stmt.setNString(2, doc.getTitle());
                    stmt.setString(3, doc.getCategory());
                    stmt.setString(4, doc.getSourceType());
                    stmt.setString(5, doc.getFileType());
                    stmt.setNString(6, doc.getOriginalFileName());
                    stmt.setNString(7, doc.getStoredFilePath());
                    stmt.setLong(8, doc.getFileSizeBytes());
                    setNullableString(stmt, 9, doc.getContentHash());
                    setNullableInt(stmt, 10, doc.getBranchId());
                    stmt.setBoolean(11, doc.isActive());
                    stmt.setString(12, doc.getIndexStatus() == null ? "PENDING" : doc.getIndexStatus());
                    stmt.setInt(13, doc.getCreatedBy());
                    stmt.executeUpdate();
                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Failed to retrieve generated DocumentId");
                        }
                        newId = keys.getInt(1);
                    }
                }
                replaceRolesInternal(conn, newId, roles);
                conn.commit();
                doc.setDocumentId(newId);
                doc.setRoles(roles);
                return doc;
            } catch (SQLException e) {
                conn.rollback();
                throw new RuntimeException("Lỗi lưu tài liệu tri thức", e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        });
    }

    public void updateMetadata(int documentId, String title, String category, Integer branchId,
                               Boolean active, List<String> roles, int updatedBy) {
        database.withConnection(conn -> {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                String sql = "UPDATE ai.KnowledgeDocuments SET Title = ?, Category = ?, BranchId = ?, "
                        + "IsActive = COALESCE(?, IsActive), UpdatedBy = ?, UpdatedAt = SYSDATETIME() "
                        + "WHERE DocumentId = ?";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setNString(1, title);
                    stmt.setString(2, category);
                    setNullableInt(stmt, 3, branchId);
                    if (active == null) {
                        stmt.setNull(4, Types.BIT);
                    } else {
                        stmt.setBoolean(4, active);
                    }
                    stmt.setInt(5, updatedBy);
                    stmt.setInt(6, documentId);
                    stmt.executeUpdate();
                }
                replaceRolesInternal(conn, documentId, roles);
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw new RuntimeException("Lỗi cập nhật metadata tài liệu", e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        });
    }

    public void updateFileInfo(int documentId, String fileType, String originalFileName,
                               String storedFilePath, long fileSizeBytes, String contentHash, int updatedBy) {
        database.withConnection(conn -> {
            String sql = "UPDATE ai.KnowledgeDocuments SET FileType = ?, OriginalFileName = ?, StoredFilePath = ?, "
                    + "FileSizeBytes = ?, ContentHash = ?, UpdatedBy = ?, UpdatedAt = SYSDATETIME() "
                    + "WHERE DocumentId = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, fileType);
                stmt.setNString(2, originalFileName);
                stmt.setNString(3, storedFilePath);
                stmt.setLong(4, fileSizeBytes);
                setNullableString(stmt, 5, contentHash);
                stmt.setInt(6, updatedBy);
                stmt.setInt(7, documentId);
                stmt.executeUpdate();
            }
        });
    }

    public boolean updateActive(int documentId, boolean active, int updatedBy) {
        return database.withConnection(conn -> {
            String sql = "UPDATE ai.KnowledgeDocuments SET IsActive = ?, UpdatedBy = ?, UpdatedAt = SYSDATETIME() "
                    + "WHERE DocumentId = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setBoolean(1, active);
                stmt.setInt(2, updatedBy);
                stmt.setInt(3, documentId);
                return stmt.executeUpdate() > 0;
            }
        });
    }

    public void updateIndexStatus(int documentId, String status, Integer chunkCount, String lastError, Instant lastIndexedAt) {
        database.withConnection(conn -> {
            String sql = "UPDATE ai.KnowledgeDocuments SET IndexStatus = ?, "
                    + "ChunkCount = COALESCE(?, ChunkCount), LastError = ?, "
                    + "LastIndexedAt = COALESCE(?, LastIndexedAt), UpdatedAt = SYSDATETIME() "
                    + "WHERE DocumentId = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, status);
                setNullableInt(stmt, 2, chunkCount);
                if (lastError == null) {
                    stmt.setNull(3, Types.NVARCHAR);
                } else {
                    String trimmed = lastError.length() > 500 ? lastError.substring(0, 500) : lastError;
                    stmt.setNString(3, trimmed);
                }
                if (lastIndexedAt == null) {
                    stmt.setNull(4, Types.TIMESTAMP);
                } else {
                    stmt.setTimestamp(4, Timestamp.from(lastIndexedAt));
                }
                stmt.setInt(5, documentId);
                stmt.executeUpdate();
            }
        });
    }

    /**
     * Thay thế toàn bộ chunks của tài liệu một cách nguyên tử (atomic swap trong 1 transaction).
     */
    public void replaceChunksAtomically(int documentId, List<DocumentChunk> chunks) {
        database.withConnection(conn -> {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement del = conn.prepareStatement("DELETE FROM ai.DocumentChunks WHERE DocumentId = ?")) {
                    del.setInt(1, documentId);
                    del.executeUpdate();
                }

                String insertSql = "INSERT INTO ai.DocumentChunks "
                        + "(DocumentId, ChunkOrder, SectionTitle, Content, NormalizedKeywords, "
                        + "TokenEstimate, EmbeddingModel, EmbeddingDim, EmbeddingVector) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                    for (DocumentChunk chunk : chunks) {
                        ins.setInt(1, documentId);
                        ins.setInt(2, chunk.getChunkOrder());
                        if (chunk.getSectionTitle() == null) {
                            ins.setNull(3, Types.NVARCHAR);
                        } else {
                            ins.setNString(3, chunk.getSectionTitle());
                        }
                        ins.setNString(4, chunk.getContent());
                        if (chunk.getNormalizedKeywords() == null) {
                            ins.setNull(5, Types.NVARCHAR);
                        } else {
                            ins.setNString(5, chunk.getNormalizedKeywords());
                        }
                        ins.setInt(6, chunk.getTokenEstimate());
                        ins.setString(7, chunk.getEmbeddingModel());
                        ins.setInt(8, chunk.getEmbeddingDim());
                        ins.setBytes(9, chunk.getEmbeddingVector());
                        ins.addBatch();
                    }
                    ins.executeBatch();
                }

                String updSql = "UPDATE ai.KnowledgeDocuments SET IndexStatus = 'INDEXED', ChunkCount = ?, "
                        + "LastError = NULL, LastIndexedAt = SYSDATETIME(), UpdatedAt = SYSDATETIME() "
                        + "WHERE DocumentId = ?";
                try (PreparedStatement upd = conn.prepareStatement(updSql)) {
                    upd.setInt(1, chunks.size());
                    upd.setInt(2, documentId);
                    upd.executeUpdate();
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw new RuntimeException("Lỗi thay thế chunks nguyên tử cho tài liệu " + documentId, e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        });
    }

    public boolean delete(int documentId) {
        return database.withConnection(conn -> {
            try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM ai.KnowledgeDocuments WHERE DocumentId = ?")) {
                stmt.setInt(1, documentId);
                return stmt.executeUpdate() > 0;
            }
        });
    }

    /**
     * Pre-filter cứng RBAC & phạm vi chi nhánh ở tầng SQL trước khi tính Hybrid Score.
     */
    public List<DocumentChunk> findCandidateChunks(String roleCode, Integer branchId) {
        String sql = "SELECT c.ChunkId, c.DocumentId, c.ChunkOrder, c.SectionTitle, c.Content, "
                + "c.NormalizedKeywords, c.TokenEstimate, c.EmbeddingModel, c.EmbeddingDim, c.EmbeddingVector, c.CreatedAt, "
                + "d.Title AS DocumentTitle, d.Category, d.BranchId "
                + "FROM ai.DocumentChunks c "
                + "INNER JOIN ai.KnowledgeDocuments d ON d.DocumentId = c.DocumentId "
                + "INNER JOIN ai.KnowledgeDocumentRoles r ON r.DocumentId = d.DocumentId "
                + "WHERE d.IsActive = 1 AND d.IndexStatus = 'INDEXED' "
                + "AND r.RoleCode = ? "
                + "AND (? IS NULL OR d.BranchId IS NULL OR d.BranchId = ?)";

        return database.withConnection(conn -> {
            List<DocumentChunk> chunks = new ArrayList<>();
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, roleCode);
                setNullableInt(stmt, 2, branchId);
                setNullableInt(stmt, 3, branchId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        DocumentChunk chunk = new DocumentChunk();
                        chunk.setChunkId(rs.getInt("ChunkId"));
                        chunk.setDocumentId(rs.getInt("DocumentId"));
                        chunk.setDocumentTitle(rs.getNString("DocumentTitle"));
                        chunk.setCategory(rs.getString("Category"));
                        chunk.setBranchId(getNullableInt(rs, "BranchId"));
                        chunk.setChunkOrder(rs.getInt("ChunkOrder"));
                        chunk.setSectionTitle(rs.getNString("SectionTitle"));
                        chunk.setContent(rs.getNString("Content"));
                        chunk.setNormalizedKeywords(rs.getNString("NormalizedKeywords"));
                        chunk.setTokenEstimate(rs.getInt("TokenEstimate"));
                        chunk.setEmbeddingModel(rs.getString("EmbeddingModel"));
                        chunk.setEmbeddingDim(rs.getInt("EmbeddingDim"));
                        chunk.setEmbeddingVector(rs.getBytes("EmbeddingVector"));
                        Timestamp ts = rs.getTimestamp("CreatedAt");
                        chunk.setCreatedAt(ts == null ? null : ts.toInstant());
                        chunks.add(chunk);
                    }
                }
            }
            return chunks;
        });
    }

    private void replaceRolesInternal(Connection conn, int documentId, List<String> roles) throws SQLException {
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM ai.KnowledgeDocumentRoles WHERE DocumentId = ?")) {
            del.setInt(1, documentId);
            del.executeUpdate();
        }
        try (PreparedStatement ins = conn.prepareStatement(
                "INSERT INTO ai.KnowledgeDocumentRoles (DocumentId, RoleCode) VALUES (?, ?)")) {
            for (String role : roles) {
                ins.setInt(1, documentId);
                ins.setString(2, role);
                ins.addBatch();
            }
            ins.executeBatch();
        }
    }

    private Map<Integer, List<String>> loadRoles(Connection conn, List<Integer> docIds) throws SQLException {
        Map<Integer, List<String>> map = new LinkedHashMap<>();
        if (docIds.isEmpty()) {
            return map;
        }
        String placeholders = String.join(",", docIds.stream().map(id -> "?").toList());
        String sql = "SELECT DocumentId, RoleCode FROM ai.KnowledgeDocumentRoles WHERE DocumentId IN (" + placeholders + ") ORDER BY RoleCode";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < docIds.size(); i++) {
                stmt.setInt(i + 1, docIds.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    map.computeIfAbsent(rs.getInt("DocumentId"), k -> new ArrayList<>())
                            .add(rs.getString("RoleCode"));
                }
            }
        }
        return map;
    }

    private KnowledgeDocument mapDocument(ResultSet rs) throws SQLException {
        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setDocumentId(rs.getInt("DocumentId"));
        doc.setDocCode(rs.getString("DocCode"));
        doc.setTitle(rs.getNString("Title"));
        doc.setCategory(rs.getString("Category"));
        doc.setSourceType(rs.getString("SourceType"));
        doc.setFileType(rs.getString("FileType"));
        doc.setOriginalFileName(rs.getNString("OriginalFileName"));
        doc.setStoredFilePath(rs.getNString("StoredFilePath"));
        doc.setFileSizeBytes(rs.getLong("FileSizeBytes"));
        doc.setContentHash(rs.getString("ContentHash"));
        doc.setBranchId(getNullableInt(rs, "BranchId"));
        doc.setActive(rs.getBoolean("IsActive"));
        doc.setIndexStatus(rs.getString("IndexStatus"));
        doc.setChunkCount(rs.getInt("ChunkCount"));
        doc.setLastError(rs.getNString("LastError"));
        Timestamp lastIndexed = rs.getTimestamp("LastIndexedAt");
        doc.setLastIndexedAt(lastIndexed == null ? null : lastIndexed.toInstant());
        doc.setCreatedBy(rs.getInt("CreatedBy"));
        doc.setUpdatedBy(getNullableInt(rs, "UpdatedBy"));
        Timestamp created = rs.getTimestamp("CreatedAt");
        doc.setCreatedAt(created == null ? null : created.toInstant());
        Timestamp updated = rs.getTimestamp("UpdatedAt");
        doc.setUpdatedAt(updated == null ? null : updated.toInstant());
        return doc;
    }

    private static int bindParams(PreparedStatement stmt, List<Object> params) throws SQLException {
        int idx = 1;
        for (Object p : params) {
            if (p instanceof String s) {
                stmt.setNString(idx++, s);
            } else if (p instanceof Integer i) {
                stmt.setInt(idx++, i);
            } else if (p instanceof Boolean b) {
                stmt.setBoolean(idx++, b);
            } else {
                stmt.setObject(idx++, p);
            }
        }
        return idx;
    }

    private static void setNullableString(PreparedStatement stmt, int idx, String value) throws SQLException {
        if (value == null || value.isBlank()) {
            stmt.setNull(idx, Types.VARCHAR);
        } else {
            stmt.setString(idx, value.trim());
        }
    }

    private static void setNullableInt(PreparedStatement stmt, int idx, Integer value) throws SQLException {
        if (value == null) {
            stmt.setNull(idx, Types.INTEGER);
        } else {
            stmt.setInt(idx, value);
        }
    }

    private static Integer getNullableInt(ResultSet rs, String col) throws SQLException {
        int val = rs.getInt(col);
        return rs.wasNull() ? null : val;
    }
}
