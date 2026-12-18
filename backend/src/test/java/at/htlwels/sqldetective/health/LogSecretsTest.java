package at.htlwels.sqldetective.health;

import at.htlwels.sqldetective.ApiTestBase;
import at.htlwels.sqldetective.TestUsers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * SCRUM-97: In keinem Log stehen Passwoerter, Schluessel, Sitzungs-IDs oder
 * Ergebniszeilen - auch nicht bei Login, Abfrage, Fehler und Startmeldung.
 */
@ExtendWith(OutputCaptureExtension.class)
class LogSecretsTest extends ApiTestBase {

    @Autowired
    StartupReport report;

    @Value("${sqldetective.detective.mcp-secret}")
    String mcpSecret;

    @Test
    @DisplayName("Login, Abfrage, Fehlversuch und Startmeldung schreiben keine Geheimnisse ins Log")
    void noSecretsInLogs(CapturedOutput output) throws Exception {
        String name = TestUsers.uniqueName();
        TestUsers.register(mvc, name);
        MockHttpSession session = TestUsers.login(mvc, name);
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"%s\", \"password\": \"falsch-geheim-987\"}".formatted(name)))
                .andExpect(status().isUnauthorized());

        // Das Ergebnis steht so nicht im SQL-Text - taucht es im Log auf, kam es aus den Ergebniszeilen.
        mvc.perform(post("/api/queries").with(csrf()).session(session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caseId\": \"case-001\", \"sql\": \"SELECT upper('spur') || '-' || (4700 + 11) AS x\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0][0]").value("SPUR-4711"));
        mvc.perform(post("/api/queries").with(csrf()).session(session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caseId\": \"case-001\", \"sql\": \"SELECT gibts_nicht FROM persons\"}"))
                .andExpect(status().isBadRequest());
        report.onReady();

        String log = output.getAll();
        assertTrue(log.contains("SQL Detective bereit"), "Startmeldung fehlt");
        assertFalse(log.contains(TestUsers.PASSWORD), "Passwort im Log");
        assertFalse(log.contains("falsch-geheim-987"), "falsches Passwort im Log");
        // MockMvc vergibt nur kurze Zahlen als Sitzungs-ID - geprueft wird deshalb der Cookie-Name
        assertFalse(log.contains("JSESSIONID"), "Sitzungs-Cookie im Log");
        assertFalse(log.contains("SPUR-4711"), "Ergebniszeile im Log");
        assertFalse(log.contains(mcpSecret), "MCP-Schluessel im Log");
    }
}
