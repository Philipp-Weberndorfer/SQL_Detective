package at.htlwels.sqldetective;

import at.htlwels.sqldetective.detective.FakeDetective;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Basis fuer alle API-Tests gegen die Testcontainer-Datenbanken.
 *
 * Alle Unterklassen teilen sich EINEN Spring-Kontext (gleiche Konfiguration =
 * gleicher Cache-Schluessel). Mit einem eigenen Kontext je Testklasse haette
 * jede Klasse zwei Verbindungspools offen gehalten - bei vielen Testklassen
 * reicht max_connections von PostgreSQL dann nicht mehr.
 *
 * LLM und MCP-Server sind durch {@link FakeDetective} ersetzt: Kein Test ruft
 * einen echten KI-Dienst auf, keiner braucht einen API-Schluessel.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(FakeDetective.class)
public abstract class ApiTestBase {

    @DynamicPropertySource
    static void databases(DynamicPropertyRegistry registry) {
        TestDatabases.register(registry);
    }

    @Autowired
    protected MockMvc mvc;
}
