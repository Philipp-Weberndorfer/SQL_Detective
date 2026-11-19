package at.htlwels.sqldetective.mcp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

/**
 * Eigener MCP-Server des KI-Detektivs (SCRUM-72, AE-07).
 *
 * Bietet ausschliesslich Lese-Tools ueber den Spielzustand des anfragenden
 * Spielers an. Loesungen kennt dieser Server nicht: Er liest die Faelle mit
 * einem eigenen Modell, in dem Loesungsfelder gar nicht vorkommen
 * (siehe {@link at.htlwels.sqldetective.mcp.data.PublicCase}).
 *
 * Zwei Datenquellen (Anwendungs- und Spieldatenbank), deshalb ohne die
 * automatische DataSource-Konfiguration. Migrationen fuehrt nur das Backend
 * aus - nie der MCP-Server, auch wenn Flyway in den Tests verfuegbar ist.
 */
@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class, FlywayAutoConfiguration.class})
public class McpServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(McpServerApplication.class, args);
    }
}
