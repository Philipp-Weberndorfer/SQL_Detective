package at.htlwels.sqldetective.game;

import at.htlwels.sqldetective.ApiTestBase;
import at.htlwels.sqldetective.TestUsers;
import at.htlwels.sqldetective.cases.CaseModel.Hint;
import at.htlwels.sqldetective.cases.CaseModel.Mission;
import at.htlwels.sqldetective.cases.CaseRegistry;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests zu SCRUM-67: Gestuftes Hinweissystem (F58-F62), an Fall 001 mit vier Stufen je Mission. */
class HintApiTest extends ApiTestBase {

    private static final String CASE = "case-001";

    @Autowired
    CaseRegistry cases;

    @Autowired
    ObjectMapper json;

    @Autowired
    @Qualifier("appJdbcTemplate")
    JdbcTemplate appDb;

    private Mission mission1() {
        return cases.get(CASE).definition().mission("m1").orElseThrow();
    }

    private List<Hint> hintsOfMission1() {
        return mission1().hints().stream().sorted(Comparator.comparingInt(Hint::level)).toList();
    }

    private JsonNode requestHint(MockHttpSession player) throws Exception {
        String body = mvc.perform(post("/api/cases/" + CASE + "/hints").with(csrf()).session(player))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    private void wrongQuery(MockHttpSession player) throws Exception {
        mvc.perform(post("/api/queries").with(csrf()).session(player).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("caseId", CASE, "sql", "SELECT 1 AS first_name"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mission.solved").value(false));
    }

    private String confirmed() throws Exception {
        return json.writeValueAsString(Map.of("confirmed", true));
    }

    @Test
    @DisplayName("Die Stufen kommen der Reihe nach aus case.json, danach gibt es keine weitere")
    void levelsInOrder() throws Exception {
        MockHttpSession player = TestUsers.loggedIn(mvc);
        List<Hint> expected = hintsOfMission1();
        assertThat(expected).hasSize(4);

        for (Hint hint : expected) {
            JsonNode received = requestHint(player);
            assertThat(received.path("level").asInt()).isEqualTo(hint.level());
            assertThat(received.path("text").asText()).isEqualTo(hint.text());
        }
        mvc.perform(post("/api/cases/" + CASE + "/hints").with(csrf()).session(player))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("RULE"));

        mvc.perform(get("/api/cases/" + CASE + "/hints").session(player))
                .andExpect(jsonPath("$.missionId").value("m1"))
                .andExpect(jsonPath("$.hints", hasSize(4)))
                .andExpect(jsonPath("$.nextLevel").value(nullValue()))
                .andExpect(jsonPath("$.totalLevels").value(4));
    }

    @Test
    @DisplayName("Ohne Anforderung gibt es keinen Hinweistext; der Fall beginnt mit dem ersten Hinweis")
    void freshPlayerSeesNoHints() throws Exception {
        MockHttpSession player = TestUsers.loggedIn(mvc);
        mvc.perform(get("/api/cases/" + CASE + "/hints").session(player))
                .andExpect(jsonPath("$.hints", hasSize(0)))
                .andExpect(jsonPath("$.solutionAvailable").value(false))
                .andExpect(jsonPath("$.revealedSolution").value(nullValue()));

        requestHint(player);
        mvc.perform(get("/api/cases/" + CASE).session(player))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    @DisplayName("Die Loesung gibt es erst nach allen Stufen und drei Fehlversuchen, nur bestaetigt")
    void solutionRules() throws Exception {
        MockHttpSession player = TestUsers.loggedIn(mvc);
        String url = "/api/cases/" + CASE + "/hints/solution";

        // vor allen Stufen
        mvc.perform(post(url).with(csrf()).session(player).contentType(MediaType.APPLICATION_JSON).content(confirmed()))
                .andExpect(status().isConflict());

        for (int i = 0; i < 4; i++) {
            requestHint(player);
        }
        // alle Stufen, aber erst zwei Fehlversuche
        wrongQuery(player);
        wrongQuery(player);
        mvc.perform(post(url).with(csrf()).session(player).contentType(MediaType.APPLICATION_JSON).content(confirmed()))
                .andExpect(status().isConflict());

        wrongQuery(player);
        mvc.perform(get("/api/cases/" + CASE + "/hints").session(player))
                .andExpect(jsonPath("$.failedAttempts").value(3))
                .andExpect(jsonPath("$.solutionAvailable").value(true));

        // ohne Bestaetigung
        mvc.perform(post(url).with(csrf()).session(player).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmed\": false}"))
                .andExpect(status().isBadRequest());

        mvc.perform(post(url).with(csrf()).session(player).contentType(MediaType.APPLICATION_JSON).content(confirmed()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revealedSolution").value(mission1().solution()))
                .andExpect(jsonPath("$.solutionAvailable").value(false));

        // bleibt nach dem Neuladen sichtbar
        mvc.perform(get("/api/cases/" + CASE + "/hints").session(player))
                .andExpect(jsonPath("$.revealedSolution").value(mission1().solution()));
    }

    @Test
    @DisplayName("Stufen werden in hint_log und mission_progress.max_hint_level gespeichert")
    void levelsAreStored() throws Exception {
        String name = TestUsers.uniqueName();
        TestUsers.register(mvc, name);
        MockHttpSession player = TestUsers.login(mvc, name);
        long id = appDb.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, name);

        requestHint(player);
        requestHint(player);

        assertThat(appDb.queryForList("SELECT hint_level FROM hint_log WHERE user_id = ? ORDER BY hint_level",
                Integer.class, id)).containsExactly(1, 2);
        assertThat(appDb.queryForObject("SELECT max_hint_level FROM mission_progress WHERE user_id = ? AND mission_id = 'm1'",
                Integer.class, id)).isEqualTo(2);
    }

    @Test
    @DisplayName("Zwei Spieler haben getrennte Hinweise")
    void playersAreSeparated() throws Exception {
        MockHttpSession anna = TestUsers.loggedIn(mvc);
        MockHttpSession bernd = TestUsers.loggedIn(mvc);
        requestHint(anna);
        requestHint(anna);

        mvc.perform(get("/api/cases/" + CASE + "/hints").session(bernd))
                .andExpect(jsonPath("$.hints", hasSize(0)))
                .andExpect(jsonPath("$.nextLevel").value(1));
        assertThat(requestHint(bernd).path("level").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("Nach dem Loesen gelten die Hinweise der naechsten Mission")
    void nextMissionStartsFresh() throws Exception {
        MockHttpSession player = TestUsers.loggedIn(mvc);
        requestHint(player);
        mvc.perform(post("/api/queries").with(csrf()).session(player).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("caseId", CASE, "sql", mission1().solution()))))
                .andExpect(jsonPath("$.mission.solved").value(true));

        mvc.perform(get("/api/cases/" + CASE + "/hints").session(player))
                .andExpect(jsonPath("$.missionId").value("m2"))
                .andExpect(jsonPath("$.missionNumber").value(2))
                .andExpect(jsonPath("$.hints", hasSize(0)));
    }
}
