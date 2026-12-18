package at.htlwels.sqldetective.notes;

import at.htlwels.sqldetective.notes.NotesController.LinkedResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Notizbuch des Spielers (F36-F38): Tabelle notes in der Anwendungsdatenbank.
 *
 * Jede Abfrage enthaelt user_id - ein Spieler sieht und loescht nur eigene
 * Notizen. Der MCP-Server (mcp_readonly) hat auf notes keine Rechte, der
 * KI-Detektiv sieht die Notizen also nicht.
 *
 * Eine verknuepfte Abfrage wird als Momentaufnahme gespeichert (linked_query,
 * linked_result) und danach nie mehr geaendert - es gibt kein UPDATE.
 */
@Repository
public class NotesRepository {

    public record StoredNote(long id, String text, String linkedQuery, LinkedResult linkedResult,
                             LocalDateTime createdAt) {
    }

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final RowMapper<StoredNote> mapper;

    public NotesRepository(@Qualifier("appJdbcTemplate") JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
        this.mapper = (rs, i) -> new StoredNote(
                rs.getLong("id"),
                rs.getString("text"),
                rs.getString("linked_query"),
                read(rs.getString("linked_result")),
                rs.getTimestamp("created_at").toLocalDateTime());
    }

    /** Neueste zuerst. */
    public List<StoredNote> findByCase(long userId, String caseId) {
        return jdbc.query("""
                SELECT id, text, linked_query, linked_result, created_at FROM notes
                WHERE user_id = ? AND case_id = ?
                ORDER BY created_at DESC, id DESC
                """, mapper, userId, caseId);
    }

    public StoredNote insert(long userId, String caseId, String text, String linkedQuery, LinkedResult linkedResult) {
        return jdbc.queryForObject("""
                INSERT INTO notes (user_id, case_id, text, linked_query, linked_result)
                VALUES (?, ?, ?, ?, CAST(? AS jsonb))
                RETURNING id, text, linked_query, linked_result, created_at
                """, mapper, userId, caseId, text, linkedQuery, write(linkedResult));
    }

    /** @return false, wenn es die Notiz nicht gibt oder sie einem anderen Spieler gehoert */
    public boolean delete(long userId, String caseId, long noteId) {
        return jdbc.update("DELETE FROM notes WHERE id = ? AND user_id = ? AND case_id = ?",
                noteId, userId, caseId) > 0;
    }

    private String write(LinkedResult result) {
        if (result == null) {
            return null;
        }
        try {
            return json.writeValueAsString(result);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }

    private LinkedResult read(String value) {
        if (value == null) {
            return null;
        }
        try {
            return json.readValue(value, LinkedResult.class);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }
}
