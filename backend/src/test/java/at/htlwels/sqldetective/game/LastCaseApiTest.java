package at.htlwels.sqldetective.game;

import at.htlwels.sqldetective.ApiTestBase;
import at.htlwels.sqldetective.TestUsers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests zu SCRUM-35: zuletzt bearbeiteten Fall fortsetzen (F07, F106).
 */
class LastCaseApiTest extends ApiTestBase {

    @Autowired
    @Qualifier("appJdbcTemplate")
    JdbcTemplate appDb;

    private ResultActions last(MockHttpSession session) throws Exception {
        return mvc.perform(get("/api/cases/last").session(session));
    }

    private void start(MockHttpSession session, String caseId) throws Exception {
        mvc.perform(post("/api/cases/" + caseId + "/start").with(csrf()).session(session))
                .andExpect(status().isOk());
    }

    private void query(MockHttpSession session, String caseId) throws Exception {
        mvc.perform(post("/api/queries").with(csrf()).session(session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caseId\": \"%s\", \"sql\": \"SELECT 1 AS eins\"}".formatted(caseId)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Ohne Anmeldung gibt es 401")
    void requiresLogin() throws Exception {
        mvc.perform(get("/api/cases/last")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Ohne Fall in Arbeit kommt 204 ohne Inhalt")
    void noCaseInProgress() throws Exception {
        last(TestUsers.loggedIn(mvc))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
    }

    @Test
    @DisplayName("Von zwei Faellen in Arbeit kommt der, in dem zuletzt abgefragt wurde")
    void lastUsedCaseWins() throws Exception {
        MockHttpSession session = TestUsers.loggedIn(mvc);
        start(session, "case-001");
        start(session, "case-900");
        query(session, "case-001");
        query(session, "case-900");

        last(session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("case-900"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.title").isNotEmpty());

        query(session, "case-001");
        last(session).andExpect(jsonPath("$.id").value("case-001"));
    }

    @Test
    @DisplayName("Ein frisch begonnener Fall ohne Abfrage zaehlt ebenfalls als Aktivitaet")
    void startedCaseCounts() throws Exception {
        MockHttpSession session = TestUsers.loggedIn(mvc);
        start(session, "case-001");
        query(session, "case-001");
        start(session, "case-900");

        last(session).andExpect(jsonPath("$.id").value("case-900"));
    }

    @Test
    @DisplayName("Geloeste Faelle werden nicht angeboten, fremde Faelle auch nicht")
    void solvedAndForeignCasesAreSkipped() throws Exception {
        String name = TestUsers.uniqueName();
        TestUsers.register(mvc, name);
        MockHttpSession session = TestUsers.login(mvc, name);
        start(session, "case-001");
        start(session, "case-900");
        query(session, "case-900");
        appDb.update("""
                UPDATE case_progress SET status = 'SOLVED', solved_at = NOW()
                WHERE case_id = 'case-900' AND user_id = (SELECT id FROM users WHERE username = ?)
                """, name);

        last(session).andExpect(jsonPath("$.id").value("case-001"));

        MockHttpSession other = TestUsers.loggedIn(mvc);
        last(other).andExpect(status().isNoContent());
    }
}
