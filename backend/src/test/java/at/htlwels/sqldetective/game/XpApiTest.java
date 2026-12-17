package at.htlwels.sqldetective.game;

import at.htlwels.sqldetective.ApiTestBase;
import at.htlwels.sqldetective.TestUsers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests zu SCRUM-61 (Punkte fuer geloeste Missionen) am Testfall case-900:
 * zwei Missionen, richtig ist Clara mit Beweis e2.
 */
class XpApiTest extends ApiTestBase {

    static final String CASE = "case-900";
    static final String M1 = "SELECT name FROM suspects WHERE city = 'Wels'";
    static final String M2 = "SELECT seen_at, place FROM sightings WHERE suspect_id = 3 ORDER BY seen_at";

    @Autowired
    @Qualifier("appJdbcTemplate")
    JdbcTemplate appDb;

    @Autowired
    ProgressRepository progress;

    @Autowired
    ObjectMapper json;

    record Player(String name, MockHttpSession session) {
    }

    Player newPlayer() throws Exception {
        String name = TestUsers.uniqueName();
        TestUsers.register(mvc, name);
        return new Player(name, TestUsers.login(mvc, name));
    }

    long idOf(Player p) {
        return appDb.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, p.name());
    }

    int xpOf(Player p) {
        return appDb.queryForObject("SELECT xp FROM users WHERE username = ?", Integer.class, p.name());
    }

    int caseXpOf(Player p) {
        return appDb.queryForObject("SELECT xp_earned FROM case_progress WHERE user_id = ? AND case_id = ?",
                Integer.class, idOf(p), CASE);
    }

    ResultActions query(Player p, String sql) throws Exception {
        return mvc.perform(post("/api/queries").with(csrf()).session(p.session())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("caseId", CASE, "sql", sql))));
    }

    ResultActions conclude(Player p, String answer) throws Exception {
        return mvc.perform(post("/api/cases/" + CASE + "/conclusion").with(csrf()).session(p.session())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("answer", answer, "evidenceIds", List.of("e2")))));
    }

    @Test
    @DisplayName("Eine geloeste Mission bringt 100 XP, ein Fehlversuch nichts")
    void solvedMissionEarnsXp() throws Exception {
        Player p = newPlayer();
        query(p, "SELECT 1 AS name")
                .andExpect(jsonPath("$.mission.solved").value(false))
                .andExpect(jsonPath("$.mission.xpEarned").value(0));
        query(p, M1)
                .andExpect(jsonPath("$.mission.solved").value(true))
                .andExpect(jsonPath("$.mission.xpEarned").value(100));

        assertThat(xpOf(p)).isEqualTo(100);
        assertThat(caseXpOf(p)).isEqualTo(100);
    }

    @Test
    @DisplayName("Jede Mission bringt nur einmal XP")
    void xpOnlyOnce() throws Exception {
        Player p = newPlayer();
        query(p, M1).andExpect(jsonPath("$.mission.xpEarned").value(100));
        // jetzt ist Mission 2 offen - dieselbe Abfrage loest sie nicht und bringt nichts
        query(p, M1).andExpect(jsonPath("$.mission.xpEarned").value(0));
        assertThat(xpOf(p)).isEqualTo(100);

        // auch direkt auf der Datenbank: nur der erste Loesungsversuch zaehlt als "zum ersten Mal"
        assertThat(progress.recordAttempt(idOf(p), CASE, "m1", true)).isFalse();
    }

    @Test
    @DisplayName("Die richtige Schlussfolgerung bringt einmalig 50 XP, eine falsche nichts")
    void conclusionBonusOnlyOnce() throws Exception {
        Player p = newPlayer();
        query(p, M1);
        query(p, M2);
        mvc.perform(post("/api/cases/" + CASE + "/evidence/e2").with(csrf()).session(p.session()))
                .andExpect(status().isOk());

        conclude(p, "Bernd")
                .andExpect(jsonPath("$.solved").value(false))
                .andExpect(jsonPath("$.xpEarned").value(0));
        conclude(p, "Clara")
                .andExpect(jsonPath("$.solved").value(true))
                .andExpect(jsonPath("$.xpEarned").value(50));
        conclude(p, "Clara")
                .andExpect(jsonPath("$.solved").value(true))
                .andExpect(jsonPath("$.xpEarned").value(0));

        assertThat(xpOf(p)).isEqualTo(250);
        assertThat(caseXpOf(p)).isEqualTo(250);
    }

    @Test
    @DisplayName("Zwei Spieler sammeln ihre XP getrennt")
    void playersAreSeparated() throws Exception {
        Player anna = newPlayer();
        Player bernd = newPlayer();
        query(anna, M1);

        assertThat(xpOf(anna)).isEqualTo(100);
        assertThat(xpOf(bernd)).isZero();
    }
}
