package at.htlwels.sqldetective.detective;

import at.htlwels.sqldetective.ApiTestBase;
import at.htlwels.sqldetective.TestUsers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests zu SCRUM-68: AI SQL Error Coach - mit FakeDetective statt echtem LLM. */
class ErrorCoachApiTest extends ApiTestBase {

    private static final String CASE = "case-001";

    @Autowired
    FakeDetective.Model model;

    @Autowired
    FakeDetective.Tools tools;

    @Autowired
    ObjectMapper json;

    @Autowired
    @Qualifier("appJdbcTemplate")
    JdbcTemplate appDb;

    @BeforeEach
    @AfterEach
    void resetFakes() {
        model.reset();
        tools.reset();
    }

    private void query(MockHttpSession player, String sql, ResultMatcher expected) throws Exception {
        mvc.perform(post("/api/queries").with(csrf()).session(player).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("caseId", CASE, "sql", sql))))
                .andExpect(expected);
    }

    private ResultActions explain(MockHttpSession player) throws Exception {
        return mvc.perform(post("/api/cases/" + CASE + "/chat/explain-error").with(csrf()).session(player));
    }

    @Test
    @DisplayName("Erklaert die letzte fehlgeschlagene Abfrage mit dem Coach-Prompt und speichert sie im Chat")
    void explainsLastError() throws Exception {
        MockHttpSession player = TestUsers.loggedIn(mvc);
        query(player, "SELECT nope FROM persons", status().isBadRequest());

        explain(player)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply.role").value("assistant"))
                .andExpect(jsonPath("$.errorCategory").value("SPALTE_UNBEKANNT"))
                .andExpect(jsonPath("$.remainingToday").value(2));

        var request = model.requests().get(0);
        assertThat(request.systemPrompt()).contains("SQL-Fehler-Coach").contains("keine korrigierte Abfrage");
        assertThat(request.message()).contains("SELECT nope FROM persons").contains("nope").contains("SPALTE_UNBEKANNT");

        mvc.perform(get("/api/cases/" + CASE + "/chat").session(player))
                .andExpect(jsonPath("$.messages", hasSize(2)))
                .andExpect(jsonPath("$.messages[0].content", startsWith("Was ist an meiner Abfrage falsch?")));
    }

    @Test
    @DisplayName("Ein JOIN ohne ON wird als JOIN_OHNE_ON protokolliert und erklaert")
    void joinWithoutOn() throws Exception {
        String name = TestUsers.uniqueName();
        TestUsers.register(mvc, name);
        MockHttpSession player = TestUsers.login(mvc, name);
        query(player, "SELECT p.first_name FROM persons p JOIN devices d WHERE d.assigned_to = p.id",
                status().isBadRequest());

        explain(player).andExpect(jsonPath("$.errorCategory").value("JOIN_OHNE_ON"));
        String stored = appDb.queryForObject("""
                SELECT q.error_category FROM query_log q JOIN users u ON u.id = q.user_id
                WHERE u.username = ? ORDER BY q.id DESC LIMIT 1
                """, String.class, name);
        assertThat(stored).isEqualTo("JOIN_OHNE_ON");
    }

    @Test
    @DisplayName("Ohne fehlgeschlagene letzte Abfrage gibt es 409 RULE")
    void nothingToExplain() throws Exception {
        MockHttpSession player = TestUsers.loggedIn(mvc);
        explain(player).andExpect(status().isConflict()).andExpect(jsonPath("$.type").value("RULE"));

        query(player, "SELECT nope FROM persons", status().isBadRequest());
        query(player, "SELECT first_name FROM persons", status().isOk());
        explain(player).andExpect(status().isConflict());

        // der Fehler eines anderen Spielers zaehlt nicht
        MockHttpSession other = TestUsers.loggedIn(mvc);
        query(other, "SELECT nope FROM persons", status().isBadRequest());
        explain(player).andExpect(status().isConflict());
        assertThat(model.requests()).isEmpty();
    }

    @Test
    @DisplayName("Ohne KI-Dienst 503 - die Fehlermeldung der Abfrage bleibt, gespeichert wird nichts")
    void unavailable() throws Exception {
        MockHttpSession player = TestUsers.loggedIn(mvc);
        query(player, "SELECT nope FROM persons", status().isBadRequest());
        model.setAvailable(false);

        explain(player)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.type").value("KI_UNAVAILABLE"));
        mvc.perform(get("/api/cases/" + CASE + "/chat").session(player))
                .andExpect(jsonPath("$.messages", hasSize(0)));
    }

    @Test
    @DisplayName("Erklaerungen zaehlen zum Tageslimit")
    void countsTowardsLimit() throws Exception {
        MockHttpSession player = TestUsers.loggedIn(mvc);
        query(player, "SELECT nope FROM persons", status().isBadRequest());
        for (int i = 0; i < 3; i++) {
            explain(player).andExpect(status().isOk());
        }
        explain(player).andExpect(status().isTooManyRequests());
    }
}
