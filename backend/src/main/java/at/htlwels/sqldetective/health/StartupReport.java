package at.htlwels.sqldetective.health;

import at.htlwels.sqldetective.cases.CaseModel.LoadedCase;
import at.htlwels.sqldetective.cases.CaseRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Eine Zeile im Log nach dem Start (SCRUM-97): geladene Faelle, beide
 * Datenbanken, MCP-Verbindung und ob der KI-Detektiv aktiv ist.
 *
 * Bewusst ohne Passwoerter, Schluessel oder Verbindungs-URLs mit Zugangsdaten.
 */
@Component
public class StartupReport {

    private static final Logger log = LoggerFactory.getLogger(StartupReport.class);

    private final CaseRegistry cases;
    private final SystemStatus system;

    public StartupReport(CaseRegistry cases, SystemStatus system) {
        this.cases = cases;
        this.system = system;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        log.info(summary());
    }

    public String summary() {
        String mcp = system.mcpServer();
        return "SQL Detective bereit | Faelle: %d %s | Anwendungsdatenbank: %s | Spieldatenbank: %s | MCP-Server: %s%s | KI-Detektiv: %s"
                .formatted(
                        cases.all().size(),
                        cases.all().stream().map(LoadedCase::id).sorted().toList(),
                        system.appDatabase(),
                        system.gameDatabase(),
                        mcp,
                        SystemStatus.UP.equals(mcp) ? "" : " (" + system.mcpUrl() + " noch nicht erreichbar)",
                        system.aiConfigured()
                                ? "aktiv (Modell " + system.model() + ")"
                                : "aus (kein GEMINI_API_KEY - nur der Chat fehlt)");
    }
}
