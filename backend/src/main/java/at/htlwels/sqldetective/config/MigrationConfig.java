package at.htlwels.sqldetective.config;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * Schemaaenderungen der Anwendungsdatenbank mit Flyway (AE-11).
 *
 * Das Grundschema legt weiterhin db/app/01_schema.sql beim ersten Start des
 * Containers an - das ist Version 1. Alles, was danach dazukommt, steht als
 * Migration unter src/main/resources/db/migration und laeuft beim Start des
 * Backends automatisch, auch auf einer Datenbank, die schon Konten enthaelt.
 * "docker compose down -v" ist fuer Schemaaenderungen damit nicht mehr noetig.
 *
 * Flyway wird hier von Hand an die appDataSource gehaengt, weil das Backend zwei
 * Datenquellen hat und die automatische Konfiguration nicht wuesste, welche.
 * Die Spieldatenbank bekommt nie Migrationen - dort legt der CaseLoader alles an.
 */
@Configuration
public class MigrationConfig {

    @Bean(initMethod = "migrate")
    public Flyway appDbFlyway(@Qualifier("appDataSource") DataSource appDataSource) {
        return Flyway.configure()
                .dataSource(appDataSource)
                .locations("classpath:db/migration")
                // vorhandene Datenbank aus 01_schema.sql = Version 1
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .baselineDescription("Grundschema aus db/app/01_schema.sql")
                .load();
    }
}
