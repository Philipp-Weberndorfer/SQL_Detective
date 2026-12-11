package at.htlwels.sqldetective.game;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Angeforderte Hinweisstufen eines Spielers (Tabelle hint_log, F58-F62).
 *
 * Die hoechste Stufe je Mission steht zusaetzlich in mission_progress.max_hint_level -
 * daraus berechnet SCRUM-62 spaeter den Abzug bei den XP.
 */
@Repository
public class HintRepository {

    private final JdbcTemplate jdbc;

    public HintRepository(@Qualifier("appJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Bereits erhaltene Stufen einer Mission, aufsteigend. */
    public List<Integer> levels(long userId, String caseId, String missionId) {
        return jdbc.queryForList("""
                SELECT hint_level FROM hint_log
                WHERE user_id = ? AND case_id = ? AND mission_id = ?
                ORDER BY hint_level
                """, Integer.class, userId, caseId, missionId);
    }

    /** Speichert eine Stufe; dieselbe Stufe ein zweites Mal aendert nichts. */
    public void record(long userId, String caseId, String missionId, int level) {
        jdbc.update("""
                INSERT INTO hint_log (user_id, case_id, mission_id, hint_level) VALUES (?, ?, ?, ?)
                ON CONFLICT (user_id, case_id, mission_id, hint_level) DO NOTHING
                """, userId, caseId, missionId, level);
        jdbc.update("""
                INSERT INTO mission_progress (user_id, case_id, mission_id, max_hint_level) VALUES (?, ?, ?, ?)
                ON CONFLICT (user_id, case_id, mission_id) DO UPDATE SET
                    max_hint_level = GREATEST(mission_progress.max_hint_level, EXCLUDED.max_hint_level)
                """, userId, caseId, missionId, level);
    }
}
