package at.htlwels.sqldetective.notes;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Notizbuch des Spielers (F36, F37): Tabelle notes in der Anwendungsdatenbank.
 *
 * Jede Abfrage enthaelt user_id - ein Spieler sieht und loescht nur eigene
 * Notizen. Der MCP-Server (mcp_readonly) hat auf notes keine Rechte, der
 * KI-Detektiv sieht die Notizen also nicht.
 */
@Repository
public class NotesRepository {

    public record StoredNote(long id, String text, LocalDateTime createdAt) {
    }

    private static final RowMapper<StoredNote> MAPPER = (rs, i) -> new StoredNote(
            rs.getLong("id"),
            rs.getString("text"),
            rs.getTimestamp("created_at").toLocalDateTime());

    private final JdbcTemplate jdbc;

    public NotesRepository(@Qualifier("appJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Neueste zuerst. */
    public List<StoredNote> findByCase(long userId, String caseId) {
        return jdbc.query("""
                SELECT id, text, created_at FROM notes
                WHERE user_id = ? AND case_id = ?
                ORDER BY created_at DESC, id DESC
                """, MAPPER, userId, caseId);
    }

    public StoredNote insert(long userId, String caseId, String text) {
        return jdbc.queryForObject("""
                INSERT INTO notes (user_id, case_id, text) VALUES (?, ?, ?)
                RETURNING id, text, created_at
                """, MAPPER, userId, caseId, text);
    }

    /** @return false, wenn es die Notiz nicht gibt oder sie einem anderen Spieler gehoert */
    public boolean delete(long userId, String caseId, long noteId) {
        return jdbc.update("DELETE FROM notes WHERE id = ? AND user_id = ? AND case_id = ?",
                noteId, userId, caseId) > 0;
    }
}
