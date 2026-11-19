package at.htlwels.sqldetective.detective;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** Chatverlauf je Spieler und Fall (Tabelle chat_messages, SCRUM-66). */
@Repository
public class ChatRepository {

    public record StoredMessage(String role, String content, LocalDateTime createdAt) {
    }

    private final JdbcTemplate jdbc;

    public ChatRepository(@Qualifier("appJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Die letzten Nachrichten, aelteste zuerst. */
    public List<StoredMessage> recent(long userId, String caseId, int limit) {
        List<StoredMessage> newestFirst = jdbc.query("""
                SELECT role, content, created_at FROM chat_messages
                WHERE user_id = ? AND case_id = ?
                ORDER BY id DESC LIMIT ?
                """, (rs, i) -> new StoredMessage(rs.getString(1), rs.getString(2),
                rs.getTimestamp(3).toLocalDateTime()), userId, caseId, limit);
        return newestFirst.reversed();
    }

    public void add(long userId, String caseId, String role, String content) {
        jdbc.update("INSERT INTO chat_messages (user_id, case_id, role, content) VALUES (?, ?, ?, ?)",
                userId, caseId, role, content);
    }

    /**
     * Nachrichten des Spielers seit Tagesbeginn, ueber alle Faelle - fuer das
     * Tageslimit. "Heute" rechnet die Datenbank, damit Zeitzonen zusammenpassen.
     */
    public int countPlayerMessagesToday(long userId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM chat_messages WHERE user_id = ? AND role = 'user' AND created_at >= CURRENT_DATE",
                Integer.class, userId);
        return count == null ? 0 : count;
    }
}
