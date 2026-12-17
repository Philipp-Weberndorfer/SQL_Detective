package at.htlwels.sqldetective.profile;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** Liest die Daten fuer das Spielerprofil aus der Anwendungsdatenbank (SCRUM-75). */
@Repository
public class ProfileRepository {

    public record PlayerRow(String username, String displayName, LocalDateTime createdAt, int xp) {
    }

    public record SolvedCaseRow(String caseId, LocalDateTime solvedAt, int xp) {
    }

    private final JdbcTemplate jdbc;

    public ProfileRepository(@Qualifier("appJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public PlayerRow player(long userId) {
        return jdbc.queryForObject("SELECT username, display_name, created_at, xp FROM users WHERE id = ?",
                (rs, i) -> new PlayerRow(rs.getString("username"), rs.getString("display_name"),
                        rs.getTimestamp("created_at").toLocalDateTime(), rs.getInt("xp")),
                userId);
    }

    /** Geloeste Faelle, zuerst geloeste zuerst. */
    public List<SolvedCaseRow> solvedCases(long userId) {
        return jdbc.query("""
                SELECT case_id, solved_at, xp_earned FROM case_progress
                WHERE user_id = ? AND status = 'SOLVED'
                ORDER BY solved_at NULLS LAST, case_id
                """, (rs, i) -> new SolvedCaseRow(rs.getString("case_id"),
                rs.getTimestamp("solved_at") == null ? null : rs.getTimestamp("solved_at").toLocalDateTime(),
                rs.getInt("xp_earned")), userId);
    }
}
