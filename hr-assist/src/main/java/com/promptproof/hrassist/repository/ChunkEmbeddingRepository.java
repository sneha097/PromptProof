package com.promptproof.hrassist.repository;

import com.promptproof.hrassist.dto.RetrievedChunk;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

/** Vector operations via plain JDBC: pgvector types are not mapped in the JPA entities. */
@Repository
public class ChunkEmbeddingRepository {

    private final JdbcTemplate jdbc;

    public ChunkEmbeddingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record PendingChunk(UUID chunkId, String documentTitle, String content) {}

    public List<PendingChunk> findChunksNeedingEmbedding(String model) {
        return jdbc.query("""
                        SELECT c.id, d.title, c.content
                        FROM hr_assist.document_chunks c
                        JOIN hr_assist.documents d ON d.id = c.document_id
                        WHERE c.embedding IS NULL OR c.embedding_model IS DISTINCT FROM ?
                        ORDER BY d.title, c.chunk_index
                        """,
                (rs, rowNum) -> new PendingChunk(
                        rs.getObject("id", UUID.class),
                        rs.getString("title"),
                        rs.getString("content")),
                model);
    }

    public void saveEmbeddings(List<UUID> chunkIds, List<float[]> vectors, String model) {
        jdbc.batchUpdate("""
                        UPDATE hr_assist.document_chunks
                        SET embedding = ?::vector, embedding_model = ?, embedded_at = now()
                        WHERE id = ?
                        """,
                new BatchPreparedStatementSetter() {
                    @Override
                    public void setValues(PreparedStatement ps, int i) throws SQLException {
                        ps.setString(1, toVectorLiteral(vectors.get(i)));
                        ps.setString(2, model);
                        ps.setObject(3, chunkIds.get(i));
                    }

                    @Override
                    public int getBatchSize() {
                        return chunkIds.size();
                    }
                });
    }

    public int markFullyEmbeddedDocuments(String model) {
        return jdbc.update("""
                UPDATE hr_assist.documents d
                SET status = 'EMBEDDED', updated_at = now()
                WHERE d.status = 'CHUNKED'
                  AND EXISTS (SELECT 1 FROM hr_assist.document_chunks c WHERE c.document_id = d.id)
                  AND NOT EXISTS (
                      SELECT 1 FROM hr_assist.document_chunks c
                      WHERE c.document_id = d.id
                        AND (c.embedding IS NULL OR c.embedding_model IS DISTINCT FROM ?))
                """, model);
    }

    public List<RetrievedChunk> findMostSimilar(float[] queryVector, String model, int limit) {
        String vector = toVectorLiteral(queryVector);
        return jdbc.query("""
                        SELECT c.id, c.document_id, d.title, c.chunk_index, c.content,
                               1 - (c.embedding <=> ?::vector) AS similarity
                        FROM hr_assist.document_chunks c
                        JOIN hr_assist.documents d ON d.id = c.document_id
                        WHERE c.embedding IS NOT NULL AND c.embedding_model = ?
                        ORDER BY c.embedding <=> ?::vector
                        LIMIT ?
                        """,
                (rs, rowNum) -> new RetrievedChunk(
                        rs.getObject("id", UUID.class),
                        rs.getObject("document_id", UUID.class),
                        rs.getString("title"),
                        rs.getInt("chunk_index"),
                        rs.getDouble("similarity"),
                        rs.getString("content")),
                vector, model, vector, limit);
    }

    static String toVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder(vector.length * 12).append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        return sb.append(']').toString();
    }
}