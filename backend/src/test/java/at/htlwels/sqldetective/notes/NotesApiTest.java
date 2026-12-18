package at.htlwels.sqldetective.notes;

import at.htlwels.sqldetective.ApiTestBase;
import at.htlwels.sqldetective.TestUsers;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests zu SCRUM-53: Detective Notebook (F36, F37).
 */
class NotesApiTest extends ApiTestBase {

    private ResultActions list(MockHttpSession session, String caseId) throws Exception {
        return mvc.perform(get("/api/cases/" + caseId + "/notes").session(session));
    }

    private ResultActions create(MockHttpSession session, String caseId, String json) throws Exception {
        return mvc.perform(post("/api/cases/" + caseId + "/notes").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long createNote(MockHttpSession session, String caseId, String text) throws Exception {
        String body = create(session, caseId, "{\"text\": \"%s\"}".formatted(text))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions remove(MockHttpSession session, String caseId, long noteId) throws Exception {
        return mvc.perform(delete("/api/cases/" + caseId + "/notes/" + noteId).with(csrf()).session(session));
    }

    @Test
    @DisplayName("Ohne Anmeldung gibt es 401")
    void requiresLogin() throws Exception {
        mvc.perform(get("/api/cases/case-001/notes")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Notizen anlegen und neueste zuerst wieder lesen, getrennt nach Fall")
    void createAndList() throws Exception {
        MockHttpSession session = TestUsers.loggedIn(mvc);
        list(session, "case-001").andExpect(status().isOk()).andExpect(jsonPath("$", empty()));

        create(session, "case-001", "{\"text\": \"  Max war Freitag im Labor.  \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.text").value("Max war Freitag im Labor."))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
        createNote(session, "case-001", "NB-042 gehoert Frau Berger.");
        createNote(session, "case-900", "anderer Fall");

        list(session, "case-001")
                .andExpect(jsonPath("$[*].text", contains("NB-042 gehoert Frau Berger.", "Max war Freitag im Labor.")));
        list(session, "case-900").andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    @DisplayName("Leere und zu lange Notizen ergeben 400 VALIDATION")
    void validation() throws Exception {
        MockHttpSession session = TestUsers.loggedIn(mvc);
        create(session, "case-001", "{\"text\": \"   \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("Die Notiz ist leer."));
        create(session, "case-001", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("VALIDATION"));
        create(session, "case-001", "{\"text\": \"%s\"}".formatted("x".repeat(2001)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("VALIDATION"));
        create(session, "case-001", "{\"text\": \"%s\"}".formatted("x".repeat(2000)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Ein zweiter Spieler sieht die Notizen nicht und kann sie nicht loeschen (404)")
    void notesArePrivate() throws Exception {
        MockHttpSession owner = TestUsers.loggedIn(mvc);
        MockHttpSession other = TestUsers.loggedIn(mvc);
        long noteId = createNote(owner, "case-001", "Nur fuer mich.");

        list(other, "case-001").andExpect(jsonPath("$", empty()));
        remove(other, "case-001", noteId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("NOT_FOUND"));
        list(owner, "case-001").andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    @DisplayName("Eigene Notiz loeschen ergibt 204, ein zweites Mal 404")
    void deleteOwnNote() throws Exception {
        MockHttpSession session = TestUsers.loggedIn(mvc);
        long keep = createNote(session, "case-001", "bleibt");
        long gone = createNote(session, "case-001", "weg damit");

        remove(session, "case-001", gone).andExpect(status().isNoContent());
        remove(session, "case-001", gone).andExpect(status().isNotFound());
        list(session, "case-001").andExpect(jsonPath("$[*].id", contains((int) keep)));
    }

    @Test
    @DisplayName("Notizen bleiben nach Logout und erneutem Login erhalten")
    void notesSurviveLogin() throws Exception {
        String name = TestUsers.uniqueName();
        TestUsers.register(mvc, name);
        MockHttpSession first = TestUsers.login(mvc, name);
        createNote(first, "case-001", "Merken!");
        mvc.perform(post("/api/auth/logout").with(csrf()).session(first)).andExpect(status().isNoContent());

        list(TestUsers.login(mvc, name), "case-001").andExpect(jsonPath("$[0].text").value("Merken!"));
    }

    @Test
    @DisplayName("SCRUM-54: Notiz mit Abfrage und Ergebnis anlegen und unveraendert wieder lesen")
    void noteWithResult() throws Exception {
        MockHttpSession session = TestUsers.loggedIn(mvc);
        create(session, "case-001", """
                {"text": "Besitzerin von NB-042",
                 "linkedQuery": "SELECT first_name, last_name FROM persons WHERE id = 7",
                 "linkedResult": {"columns": ["first_name", "last_name", "age"],
                                  "rows": [["Anna", null, 41]], "truncated": false}}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.linkedQuery").value("SELECT first_name, last_name FROM persons WHERE id = 7"));

        list(session, "case-001")
                .andExpect(jsonPath("$[0].text").value("Besitzerin von NB-042"))
                .andExpect(jsonPath("$[0].linkedResult.columns", contains("first_name", "last_name", "age")))
                .andExpect(jsonPath("$[0].linkedResult.rows[0][0]").value("Anna"))
                .andExpect(jsonPath("$[0].linkedResult.rows[0][1]").value(nullValue()))
                .andExpect(jsonPath("$[0].linkedResult.rows[0][2]").value(41))
                .andExpect(jsonPath("$[0].linkedResult.truncated").value(false));

        list(TestUsers.loggedIn(mvc), "case-001").andExpect(jsonPath("$", empty()));
    }

    @Test
    @DisplayName("SCRUM-54: Vom Ergebnis bleiben hoechstens 20 Zeilen, dann ist es als gekuerzt markiert")
    void resultIsCutTo20Rows() throws Exception {
        MockHttpSession session = TestUsers.loggedIn(mvc);
        String rows = IntStream.range(0, 25).mapToObj(i -> "[" + i + "]").collect(Collectors.joining(","));
        create(session, "case-001", """
                {"linkedQuery": "SELECT id FROM persons",
                 "linkedResult": {"columns": ["id"], "rows": [%s], "truncated": false}}
                """.formatted(rows))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value(""))
                .andExpect(jsonPath("$.linkedResult.rows", hasSize(20)))
                .andExpect(jsonPath("$.linkedResult.rows[19][0]").value(19))
                .andExpect(jsonPath("$.linkedResult.truncated").value(true));
    }

    @Test
    @DisplayName("SCRUM-54: Ein Ergebnis ohne Abfrage oder mit falscher Zeilenbreite wird abgewiesen")
    void invalidResults() throws Exception {
        MockHttpSession session = TestUsers.loggedIn(mvc);
        create(session, "case-001", """
                {"text": "x", "linkedResult": {"columns": ["id"], "rows": [[1]], "truncated": false}}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("VALIDATION"));
        create(session, "case-001", """
                {"linkedQuery": "SELECT 1", "linkedResult": {"columns": ["a", "b"], "rows": [[1]], "truncated": false}}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("VALIDATION"));
        list(session, "case-001").andExpect(jsonPath("$", empty()));
    }

    @Test
    @DisplayName("Unbekannter Fall ergibt 404")
    void unknownCase() throws Exception {
        list(TestUsers.loggedIn(mvc), "case-404").andExpect(status().isNotFound());
    }
}
