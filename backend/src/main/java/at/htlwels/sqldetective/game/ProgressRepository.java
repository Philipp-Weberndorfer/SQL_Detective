package at.htlwels.sqldetective.game;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spielfortschritt in der Anwendungsdatenbank (F05, F135): Tabellen
 * case_progress und mission_progress.
 *
 * Gespeichert wird sofort bei jeder Aenderung - es gibt keinen Speichern-Knopf.
 */
@Repository
public class ProgressRepository {

    public record CaseProgress(String caseId, CaseStatus status, String currentMission) {
    }

    /** @param maxHintLevel hoechste angeforderte Hinweisstufe, 5 = Komplettloesung (SCRUM-62) */
    public record MissionProgress(String missionId, boolean solved, int attempts, int maxHintLevel) {
    }

    private static final RowMapper<CaseProgress> CASE_MAPPER = (rs, i) -> new CaseProgress(
            rs.getString("case_id"),
            CaseStatus.valueOf(rs.getString("status")),
            rs.getString("current_mission"));

    private static final RowMapper<MissionProgress> MISSION_MAPPER = (rs, i) -> new MissionProgress(
            rs.getString("mission_id"),
            rs.getBoolean("solved"),
            rs.getInt("attempts"),
            rs.getInt("max_hint_level"));

    private final JdbcTemplate jdbc;

    public ProgressRepository(@Qualifier("appJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<CaseProgress> findCase(long userId, String caseId) {
        return jdbc.query("SELECT * FROM case_progress WHERE user_id = ? AND case_id = ?",
                CASE_MAPPER, userId, caseId).stream().findFirst();
    }

    public List<CaseProgress> findCases(long userId) {
        return jdbc.query("SELECT * FROM case_progress WHERE user_id = ?", CASE_MAPPER, userId);
    }

    public List<MissionProgress> findMissions(long userId, String caseId) {
        return jdbc.query("SELECT * FROM mission_progress WHERE user_id = ? AND case_id = ?",
                MISSION_MAPPER, userId, caseId);
    }

    /**
     * Faelle in Arbeit, zuletzt benutzter zuerst (SCRUM-35). Aktivitaet ist die
     * letzte Abfrage im Fall oder die letzte Aenderung am Fortschritt.
     */
    public List<String> findCasesInProgressByActivity(long userId) {
        return jdbc.queryForList("""
                SELECT cp.case_id
                FROM case_progress cp
                LEFT JOIN (SELECT case_id, MAX(executed_at) AS last_query
                           FROM query_log WHERE user_id = ? GROUP BY case_id) q ON q.case_id = cp.case_id
                WHERE cp.user_id = ? AND cp.status = 'IN_PROGRESS'
                ORDER BY GREATEST(cp.updated_at, cp.started_at, q.last_query) DESC, cp.case_id
                """, String.class, userId, userId);
    }

    /** Erstes Oeffnen: IN_PROGRESS mit der ersten Mission. Ein zweiter Aufruf aendert nichts. */
    public void startCase(long userId, String caseId, String firstMission) {
        jdbc.update("""
                INSERT INTO case_progress (user_id, case_id, status, current_mission, started_at)
                VALUES (?, ?, 'IN_PROGRESS', ?, NOW())
                ON CONFLICT (user_id, case_id) DO NOTHING
                """, userId, caseId, firstMission);
    }

    /**
     * Zaehlt einen Versuch; eine einmal geloeste Mission bleibt geloest.
     *
     * @return true, wenn die Mission mit diesem Versuch zum ersten Mal geloest wurde
     */
    public boolean recordAttempt(long userId, String caseId, String missionId, boolean solved) {
        // prev sieht den Stand vor dem INSERT - so ist "zum ersten Mal geloest" eindeutig
        Boolean firstTime = jdbc.queryForObject("""
                WITH prev AS (
                    SELECT solved FROM mission_progress WHERE user_id = ? AND case_id = ? AND mission_id = ?
                )
                INSERT INTO mission_progress (user_id, case_id, mission_id, solved, attempts, solved_at)
                VALUES (?, ?, ?, ?, 1, CASE WHEN ? THEN NOW() END)
                ON CONFLICT (user_id, case_id, mission_id) DO UPDATE SET
                    attempts  = mission_progress.attempts + 1,
                    solved    = mission_progress.solved OR EXCLUDED.solved,
                    solved_at = COALESCE(mission_progress.solved_at, EXCLUDED.solved_at)
                RETURNING mission_progress.solved AND NOT COALESCE((SELECT solved FROM prev), FALSE)
                """, Boolean.class, userId, caseId, missionId, userId, caseId, missionId, solved, solved);
        return Boolean.TRUE.equals(firstTime);
    }

    /**
     * Schreibt XP gut - im Fall (case_progress.xp_earned) und beim Spieler (users.xp),
     * in einer Anweisung. users.level wird dabei aus den XP neu berechnet (SCRUM-75).
     *
     * @return die XP des Spielers danach
     */
    public int addXp(long userId, String caseId, int xp) {
        Integer total = jdbc.queryForObject("""
                WITH fall AS (
                    UPDATE case_progress SET xp_earned = xp_earned + ? WHERE user_id = ? AND case_id = ?
                )
                UPDATE users SET xp = xp + ?, level = LEAST(%d, 1 + (xp + ?) / %d)
                WHERE id = ? RETURNING xp
                """.formatted(XpRules.MAX_LEVEL, XpRules.XP_PER_LEVEL),
                Integer.class, xp, userId, caseId, xp, xp, userId);
        return total == null ? 0 : total;
    }

    /** null = alle Missionen geloest. */
    public void setCurrentMission(long userId, String caseId, String missionId) {
        jdbc.update("""
                UPDATE case_progress SET current_mission = ?, updated_at = NOW()
                WHERE user_id = ? AND case_id = ?
                """, missionId, userId, caseId);
    }

    /** @return true, wenn der Fall damit zum ersten Mal geloest wurde */
    public boolean markSolved(long userId, String caseId) {
        return jdbc.update("""
                UPDATE case_progress SET status = 'SOLVED', current_mission = NULL, solved_at = NOW(), updated_at = NOW()
                WHERE user_id = ? AND case_id = ? AND status <> 'SOLVED'
                """, userId, caseId) == 1;
    }
}
