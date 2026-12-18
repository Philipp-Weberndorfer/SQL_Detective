package at.htlwels.sqldetective.health;

import at.htlwels.sqldetective.ApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests zu SCRUM-97: Health-Endpunkt und Startmeldung.
 */
class HealthApiTest extends ApiTestBase {

    @Autowired
    StartupReport report;

    @Test
    @DisplayName("Health ist offen, meldet beide Datenbanken, MCP-Server und KI - ohne KI trotzdem UP")
    void healthReportsAllParts() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.appDatabase").value("UP"))
                .andExpect(jsonPath("$.gameDatabase").value("UP"))
                // im Test laeuft kein MCP-Server - je nach Rechner kann aber einer auf :8090 laufen
                .andExpect(jsonPath("$.mcpServer", anyOf(is("UP"), is("DOWN"))))
                .andExpect(jsonPath("$.ai", anyOf(is("CONFIGURED"), is("NOT_CONFIGURED"))))
                .andExpect(content().string(not(containsString("secret"))))
                .andExpect(content().string(not(containsString("jdbc:"))));
    }

    @Test
    @DisplayName("Ein KI-Schluessel gilt nur als eingerichtet, wenn er nicht leer ist")
    void aiConfiguredOnlyWithKey() {
        assertFalse(SystemStatus.isConfigured(null));
        assertFalse(SystemStatus.isConfigured("   "));
        assertTrue(SystemStatus.isConfigured("abc"));
    }

    @Test
    @DisplayName("Die Startmeldung nennt Faelle, Datenbanken, MCP-Server und KI")
    void startupSummary() {
        String summary = report.summary();
        assertTrue(summary.contains("case-001"), summary);
        assertTrue(summary.contains("case-900"), summary);
        assertTrue(summary.contains("Anwendungsdatenbank: UP"), summary);
        assertTrue(summary.contains("Spieldatenbank: UP"), summary);
        assertTrue(summary.contains("MCP-Server: "), summary);
        assertTrue(summary.contains("KI-Detektiv: "), summary);
    }
}
