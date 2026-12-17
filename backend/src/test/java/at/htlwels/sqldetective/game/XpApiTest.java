package at.htlwels.sqldetective.game;

import at.htlwels.sqldetective.ApiTestBase;
import at.htlwels.sqldetective.TestUsers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests zu SCRUM-61 (Punkte fuer geloeste Missionen) und SCRUM-62 (Hint Penalty)
 * am Testfall case-900: zwei Missionen, Mission 1 hat eine Hinweisstufe,
 * richtig ist Clara mit Beweis e2.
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

    // ------------------------------------------------------------ SCRUM-62

    void requestHint(Player p) throws Exception {
        mvc.perform(post("/api/cases/" + CASE + "/hints").with(csrf()).session(p.session()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("SCRUM-62: Ein Denkanstoss senkt die XP der Mission auf 90")
    void hintReducesXp() throws Exception {
        Player p = newPlayer();
        mvc.perform(get("/api/cases/" + CASE + "/hints").session(p.session()))
                .andExpect(jsonPath("$.xpNow").value(100))
                .andExpect(jsonPath("$.xpAfterNext").value(90))
                .andExpect(jsonPath("$.xpWithSolution").value(20));

        requestHint(p);
        mvc.perform(get("/api/cases/" + CASE + "/hints").session(p.session()))
                .andExpect(jsonPath("$.xpNow").value(90))
                .andExpect(jsonPath("$.xpAfterNext").value(nullValue()));

        query(p, M1).andExpect(jsonPath("$.mission.xpEarned").value(90));
        assertThat(xpOf(p)).isEqualTo(90);
    }

    @Test
    @DisplayName("SCRUM-62: Nach der Komplettloesung bringt die Mission noch 20 XP")
    void solutionLeaves20Xp() throws Exception {
        Player p = newPlayer();
        requestHint(p);
        for (int i = 0; i < HintService.REQUIRED_FAILED_ATTEMPTS; i++) {
            query(p, "SELECT 1 AS name").andExpect(jsonPath("$.mission.solved").value(false));
        }
        mvc.perform(post("/api/cases/" + CASE + "/hints/solution").with(csrf()).session(p.session())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"confirmed\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.xpNow").value(20));

        query(p, M1).andExpect(jsonPath("$.mission.xpEarned").value(20));
    }

    @Test
    @DisplayName("SCRUM-62: Migration V6 traegt XP fuer frueher geloeste Missionen nach")
    void migrationBackfillsXp() throws Exception {
        Player p = newPlayer();
        long id = idOf(p);
        mvc.perform(post("/api/cases/" + CASE + "/start").with(csrf()).session(p.session()))
                .andExpect(status().isOk());
        // Stand wie vor Sprint 4: geloest, aber ohne XP
        appDb.update("""
                INSERT INTO mission_progress (user_id, case_id, mission_id, solved, attempts, max_hint_level)
                VALUES (?, ?, 'm1', TRUE, 2, 2), (?, ?, 'm2', TRUE, 1, 0)
                """, id, CASE, id, CASE);
        appDb.update("UPDATE case_progress SET status = 'SOLVED' WHERE user_id = ? AND case_id = ?", id, CASE);
        assertThat(xpOf(p)).isZero();

        runMigrationV6();
        assertThat(caseXpOf(p)).isEqualTo(75 + 100 + 50);
        assertThat(xpOf(p)).isEqualTo(225);
        assertThat(appDb.queryForObject("SELECT level FROM users WHERE id = ?", Integer.class, id)).isEqualTo(2);

        // ein zweiter Lauf aendert nichts
        runMigrationV6();
        assertThat(xpOf(p)).isEqualTo(225);
    }

    @Autowired
    @Qualifier("appDataSource")
    DataSource appDataSource;

    void runMigrationV6() throws Exception {
        try (Connection c = appDataSource.getConnection()) {
            ScriptUtils.executeSqlScript(c, new ClassPathResource("db/migration/V6__xp_nachtragen.sql"));
        }
    }

    // ------------------------------------------------------------ SCRUM-75

    int levelOf(Player p) {
        return appDb.queryForObject("SELECT level FROM users WHERE username = ?", Integer.class, p.name());
    }

    @Test
    @DisplayName("SCRUM-75: Bei 150 XP steigt der Spieler auf Level 2, die Rueckmeldung meldet es einmal")
    void levelUpIsReported() throws Exception {
        Player p = newPlayer();
        query(p, M1)
                .andExpect(jsonPath("$.mission.xpEarned").value(100))
                .andExpect(jsonPath("$.mission.newLevel").value(nullValue()));
        assertThat(levelOf(p)).isEqualTo(1);

        query(p, M2)
                .andExpect(jsonPath("$.mission.xpEarned").value(100))
                .andExpect(jsonPath("$.mission.newLevel").value(2));
        assertThat(levelOf(p)).isEqualTo(2);
    }

    @Test
    @DisplayName("SCRUM-75: /api/me/summary liefert XP, Level, Grenzen und geloeste Faelle")
    void summaryOfAPlayer() throws Exception {
        Player p = newPlayer();
        query(p, M1);
        query(p, M2);
        mvc.perform(post("/api/cases/" + CASE + "/evidence/e2").with(csrf()).session(p.session()))
                .andExpect(status().isOk());
        conclude(p, "Clara").andExpect(jsonPath("$.solved").value(true));

        mvc.perform(get("/api/me/summary").session(p.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(p.name()))
                .andExpect(jsonPath("$.memberSince").exists())
                .andExpect(jsonPath("$.xp").value(250))
                .andExpect(jsonPath("$.level").value(2))
                .andExpect(jsonPath("$.levelStartXp").value(150))
                .andExpect(jsonPath("$.nextLevelXp").value(300))
                .andExpect(jsonPath("$.solvedCases[0].caseId").value(CASE))
                .andExpect(jsonPath("$.solvedCases[0].number").value("900"))
                .andExpect(jsonPath("$.solvedCases[0].xp").value(250))
                .andExpect(jsonPath("$.solvedCases[0].solvedAt").exists())
                .andExpect(jsonPath("$.casesTotal").isNumber());
    }

    @Test
    @DisplayName("SCRUM-75: Ein neuer Spieler steht auf Level 1 ohne geloeste Faelle; ohne Anmeldung 401")
    void summaryOfANewPlayer() throws Exception {
        Player p = newPlayer();
        mvc.perform(get("/api/me/summary").session(p.session()))
                .andExpect(jsonPath("$.xp").value(0))
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.nextLevelXp").value(150))
                .andExpect(jsonPath("$.solvedCases.length()").value(0));
        mvc.perform(get("/api/me/summary")).andExpect(status().isUnauthorized());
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
