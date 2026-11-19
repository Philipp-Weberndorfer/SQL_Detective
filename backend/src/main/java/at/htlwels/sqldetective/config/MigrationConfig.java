package at.htlwels.sqldetective.config;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Schemaaenderungen der Anwendungsdatenbank mit Flyway (AE-11).
 *
 * Das Grundschema legt weiterhin db/app/01_schema.sql beim ersten Start des
 * Containers an - das ist Version 1. Alles, was danach dazukommt, steht als
 * Migration unter src/main/resources/db/migration und laeuft beim Start des
 * Backends automatisch, auch auf einer Datenbank, die schon Konten enthaelt.
 * "docker compose down -v" ist fuer Schemaaenderungen damit nicht mehr noetig.
 *
 * Nach jedem Lauf legt afterMigrate.sql den Nur-Lese-Benutzer des MCP-Servers
 * an bzw. aktualisiert ihn (AE-07).
 *
 * Flyway wird hier von Hand an die appDataSource gehaengt, weil das Backend zwei
 * Datenquellen hat und die automatische Konfiguration nicht wuesste, welche.
 * Die Spieldatenbank bekommt nie Migrationen - dort legt der CaseLoader alles an.
 */
@Configuration
public class MigrationConfig {

    private static final Pattern ROLE_NAME = Pattern.compile("[a-z_][a-z0-9_]*");

    @Bean(initMethod = "migrate")
    public Flyway appDbFlyway(@Qualifier("appDataSource") DataSource appDataSource,
                              @Value("${sqldetective.mcp.db-username}") String mcpUser,
                              @Value("${sqldetective.mcp.db-password}") String mcpPassword) {
        if (!ROLE_NAME.matcher(mcpUser).matches()) {
            throw new IllegalArgumentException("Ungueltiger Name fuer den MCP-Datenbankbenutzer: " + mcpUser);
        }
        if (mcpPassword.isBlank() || mcpPassword.contains("'")) {
            throw new IllegalArgumentException("MCP_DB_PASSWORD darf nicht leer sein und kein Hochkomma enthalten");
        }
        return Flyway.configure()
                .dataSource(appDataSource)
                .locations("classpath:db/migration")
                // vorhandene Datenbank aus 01_schema.sql = Version 1
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .baselineDescription("Grundschema aus db/app/01_schema.sql")
                .placeholders(Map.of("mcpUser", mcpUser, "mcpPassword", mcpPassword))
                .load();
    }
}
