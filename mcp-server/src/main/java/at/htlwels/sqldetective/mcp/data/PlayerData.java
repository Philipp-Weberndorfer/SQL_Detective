package at.htlwels.sqldetective.mcp.data;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Spielzustand eines Spielers aus der Anwendungsdatenbank - nur lesend, ueber
 * den Benutzer mcp_readonly.
 *
 * JEDE Methode bekommt die Spieler-ID und filtert danach. Die ID kommt aus dem
 * Header des Backends, nie von der KI (AE-07).
 */
@Repository
public class PlayerData {

    public record CaseRow(String caseId, String status, String currentMission) {
    }

    public record MissionRow(String missionId, boolean solved, int attempts) {
    }

    public record QueryRow(LocalDateTime executedAt, String missionId, String sql, boolean success,
                           String errorType, String errorMessage, Integer rowCount, List<String> columns) {
    }

    public record SkillRow(String skill, int successes, int attempts) {
    }

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public PlayerData(@Qualifier("appJdbcTemplate") JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public Optional<CaseRow> caseProgress(long userId, String caseId) {
        return jdbc.query("SELECT case_id, status, current_mission FROM case_progress WHERE user_id = ? AND case_id = ?",
                        (rs, i) -> new CaseRow(rs.getString(1), rs.getString(2), rs.getString(3)), userId, caseId)
                .stream().findFirst();
    }

    public List<CaseRow> allCases(long userId) {
        return jdbc.query("SELECT case_id, status, current_mission FROM case_progress WHERE user_id = ?",
                (rs, i) -> new CaseRow(rs.getString(1), rs.getString(2), rs.getString(3)), userId);
    }

    public List<MissionRow> missions(long userId, String caseId) {
        return jdbc.query("SELECT mission_id, solved, attempts FROM mission_progress WHERE user_id = ? AND case_id = ?",
                (rs, i) -> new MissionRow(rs.getString(1), rs.getBoolean(2), rs.getInt(3)), userId, caseId);
    }

    public Set<String> securedEvidence(long userId, String caseId) {
        return new HashSet<>(jdbc.queryForList(
                "SELECT evidence_id FROM discovered_evidence WHERE user_id = ? AND case_id = ?",
                String.class, userId, caseId));
    }

    /** Die letzten Abfragen im Fall, neueste zuerst. */
    public List<QueryRow> queries(long userId, String caseId, int limit) {
        return jdbc.query("""
                SELECT executed_at, mission_id, sql_text, success, error_type, error_message, row_count,
                       result_columns::text
                FROM query_log WHERE user_id = ? AND case_id = ?
                ORDER BY executed_at DESC, id DESC LIMIT ?
                """, (rs, i) -> new QueryRow(
                toLocal(rs.getTimestamp(1)), rs.getString(2), rs.getString(3), rs.getBoolean(4),
                rs.getString(5), rs.getString(6), (Integer) rs.getObject(7), columns(rs.getString(8))),
                userId, caseId, limit);
    }

    /** Erhaltene Hinweisstufen einer Mission, aufsteigend (Stufe 5 = Loesung wurde angezeigt). */
    public List<Integer> hintLevels(long userId, String caseId, String missionId) {
        return jdbc.queryForList("""
                SELECT hint_level FROM hint_log WHERE user_id = ? AND case_id = ? AND mission_id = ?
                ORDER BY hint_level
                """, Integer.class, userId, caseId, missionId);
    }

    public List<SkillRow> skills(long userId) {
        return jdbc.query("SELECT skill, successes, attempts FROM skill_progress WHERE user_id = ? ORDER BY skill",
                (rs, i) -> new SkillRow(rs.getString(1), rs.getInt(2), rs.getInt(3)), userId);
    }

    private List<String> columns(String jsonArray) {
        if (jsonArray == null) {
            return null;
        }
        try {
            return json.readValue(jsonArray, new TypeReference<>() {
            });
        } catch (Exception e) {
            return null;
        }
    }

    private static LocalDateTime toLocal(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
