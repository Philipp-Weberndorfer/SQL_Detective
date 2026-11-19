package at.htlwels.sqldetective.query;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Protokoll aller Spielerabfragen in der Anwendungsdatenbank (SCRUM-80, F120-F122).
 *
 * Gespeichert werden SQL-Text, Erfolg, Fehlerart, Dauer, Zeilenanzahl und die
 * Spalten des Ergebnisses - nie die Zeilen selbst. Das Protokoll liest der
 * KI-Detektiv ueber den MCP-Server (get_query_history).
 *
 * Protokollieren darf eine Abfrage nie scheitern lassen: Geht das Schreiben
 * schief, steht es im Log, und der Spieler bekommt sein Ergebnis trotzdem.
 */
@Repository
public class QueryLogRepository {

    private static final Logger log = LoggerFactory.getLogger(QueryLogRepository.class);

    /** Was schiefging; null bei einer erfolgreichen Abfrage. */
    public enum ErrorType { VALIDATION, SQL, TIMEOUT }

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public QueryLogRepository(@Qualifier("appJdbcTemplate") JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public void success(long userId, String caseId, String missionId, String sql,
                        List<String> columns, int rowCount, long durationMs) {
        insert(userId, caseId, missionId, sql, true, null, null, null, durationMs, rowCount, columns);
    }

    public void failure(long userId, String caseId, String missionId, String sql,
                        ErrorType type, String message, String sqlState, long durationMs) {
        insert(userId, caseId, missionId, sql, false, type, message, sqlState, durationMs, null, null);
    }

    /** Die letzte Abfrage eines Spielers in einem Fall - fuer den AI SQL Error Coach. */
    public record LoggedQuery(String sql, boolean success, String errorType, String errorMessage,
                              String errorCategory) {
    }

    public Optional<LoggedQuery> latest(long userId, String caseId) {
        return jdbc.query("""
                SELECT sql_text, success, error_type, error_message, error_category FROM query_log
                WHERE user_id = ? AND case_id = ?
                ORDER BY id DESC LIMIT 1
                """, (rs, i) -> new LoggedQuery(rs.getString(1), rs.getBoolean(2), rs.getString(3),
                rs.getString(4), rs.getString(5)), userId, caseId).stream().findFirst();
    }

    private void insert(long userId, String caseId, String missionId, String sql, boolean success,
                        ErrorType type, String message, String sqlState, long durationMs,
                        Integer rowCount, List<String> columns) {
        try {
            jdbc.update("""
                    INSERT INTO query_log (user_id, case_id, mission_id, sql_text, success, error_type,
                                           error_message, sql_state, error_category, duration_ms, row_count,
                                           result_columns)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb)
                    """,
                    userId, caseId, missionId, sql, success, type == null ? null : type.name(),
                    message, sqlState, SqlErrorClassifier.classify(type, sqlState, sql),
                    (int) Math.min(durationMs, Integer.MAX_VALUE), rowCount,
                    columns == null ? null : json.writeValueAsString(columns));
        } catch (JsonProcessingException | RuntimeException e) {
            log.warn("Abfrage konnte nicht protokolliert werden (Benutzer {}, Fall {}): {}",
                    userId, caseId, e.getMessage());
        }
    }
}
