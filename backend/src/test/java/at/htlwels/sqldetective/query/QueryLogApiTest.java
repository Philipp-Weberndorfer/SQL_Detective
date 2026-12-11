package at.htlwels.sqldetective.query;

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
import org.springframework.test.web.servlet.ResultMatcher;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests zu SCRUM-80: Jede Abfrage im Fall landet im Protokoll (F120, F121, F122),
 * am Testfall case-900.
 */
class QueryLogApiTest extends ApiTestBase {

    @Autowired
    @Qualifier("appJdbcTemplate")
    JdbcTemplate appDb;

    @Autowired
    ObjectMapper json;

    private record Player(MockHttpSession session, long id) {
    }

    private Player newPlayer() throws Exception {
        String name = TestUsers.uniqueName();
        TestUsers.register(mvc, name);
        MockHttpSession session = TestUsers.login(mvc, name);
        Long id = appDb.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, name);
        return new Player(session, id);
    }

    private void query(Player p, String sql, ResultMatcher expected) throws Exception {
        String body = json.writeValueAsString(Map.of("caseId", "case-900", "sql", sql));
        mvc.perform(post("/api/queries").with(csrf()).session(p.session())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(expected);
    }

    private List<Map<String, Object>> log(Player p) {
        return appDb.queryForList("""
                SELECT case_id, mission_id, sql_text, success, error_type, error_message, sql_state,
                       duration_ms, row_count, result_columns::text AS result_columns
                FROM query_log WHERE user_id = ? ORDER BY id
                """, p.id());
    }

    @Test
    @DisplayName("Eine erfolgreiche Abfrage wird mit Mission, Spalten und Zeilenanzahl protokolliert - ohne Zeilen")
    void successfulQueryIsLogged() throws Exception {
        Player p = newPlayer();
        query(p, "SELECT name FROM suspects WHERE city = 'Wels'", status().isOk());

        List<Map<String, Object>> rows = log(p);
        assertThat(rows).hasSize(1);
        Map<String, Object> entry = rows.get(0);
        assertThat(entry.get("case_id")).isEqualTo("case-900");
        assertThat(entry.get("mission_id")).isEqualTo("m1");
        assertThat(entry.get("sql_text")).isEqualTo("SELECT name FROM suspects WHERE city = 'Wels'");
        assertThat(entry.get("success")).isEqualTo(true);
        assertThat(entry.get("error_type")).isNull();
        assertThat(entry.get("row_count")).isEqualTo(2);
        assertThat(entry.get("duration_ms")).isNotNull();
        assertThat(json.readValue((String) entry.get("result_columns"), List.class)).containsExactly("name");
        // die Namen aus dem Ergebnis stehen nirgends im Protokoll
        assertThat(entry.toString()).doesNotContain("Anna").doesNotContain("Clara");
    }

    @Test
    @DisplayName("Eine abgewiesene Abfrage wird als VALIDATION protokolliert")
    void rejectedQueryIsLogged() throws Exception {
        Player p = newPlayer();
        query(p, "DROP TABLE suspects", status().isBadRequest());

        Map<String, Object> entry = log(p).get(0);
        assertThat(entry.get("success")).isEqualTo(false);
        assertThat(entry.get("error_type")).isEqualTo("VALIDATION");
        assertThat((String) entry.get("error_message")).isNotBlank();
        assertThat(entry.get("mission_id")).as("vor dem ersten Start gilt die erste Mission").isEqualTo("m1");
        assertThat(entry.get("row_count")).isNull();
    }

    @Test
    @DisplayName("Ein SQL-Fehler wird mit dem SQL-State von PostgreSQL protokolliert")
    void sqlErrorIsLoggedWithState() throws Exception {
        Player p = newPlayer();
        query(p, "SELECT nope FROM suspects", status().isBadRequest());

        Map<String, Object> entry = log(p).get(0);
        assertThat(entry.get("error_type")).isEqualTo("SQL");
        assertThat(entry.get("sql_state")).isEqualTo("42703");   // undefined_column
        assertThat((String) entry.get("error_message")).contains("nope");
    }

    @Test
    @DisplayName("Eine abgebrochene Abfrage wird als TIMEOUT protokolliert")
    void timeoutIsLogged() throws Exception {
        Player p = newPlayer();
        query(p, "SELECT pg_sleep(5)", status().isRequestTimeout());

        assertThat(log(p).get(0).get("error_type")).isEqualTo("TIMEOUT");
    }

    @Test
    @DisplayName("Zwei Spieler haben getrennte Protokolle")
    void playersAreSeparated() throws Exception {
        Player anna = newPlayer();
        Player bernd = newPlayer();
        query(anna, "SELECT name FROM suspects", status().isOk());
        query(bernd, "SELECT city FROM suspects", status().isOk());
        query(bernd, "SELECT place FROM sightings", status().isOk());

        assertThat(log(anna)).extracting(r -> r.get("sql_text")).containsExactly("SELECT name FROM suspects");
        assertThat(log(bernd)).extracting(r -> r.get("sql_text"))
                .containsExactly("SELECT city FROM suspects", "SELECT place FROM sightings");
    }

    @Test
    @DisplayName("Die Mission im Protokoll ist die, gegen die geprueft wurde")
    void missionOfSolvingQuery() throws Exception {
        Player p = newPlayer();
        query(p, "SELECT name FROM suspects WHERE city = 'Wels'", status().isOk());   // loest m1
        query(p, "SELECT * FROM sightings", status().isOk());                          // jetzt m2

        assertThat(log(p)).extracting(r -> r.get("mission_id")).containsExactly("m1", "m2");
    }
}
