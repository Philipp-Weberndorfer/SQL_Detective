package at.htlwels.sqldetective;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

/**
 * Einstiegspunkt des Backends.
 *
 * Die automatische DataSource- und Flyway-Konfiguration ist abgeschaltet, weil
 * wir zwei getrennte Datenquellen brauchen und sie selbst definieren
 * (siehe {@link at.htlwels.sqldetective.config.DataSourceConfig} und
 * {@link at.htlwels.sqldetective.config.MigrationConfig}).
 */
@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class, FlywayAutoConfiguration.class})
public class SqlDetectiveApplication {

    public static void main(String[] args) {
        SpringApplication.run(SqlDetectiveApplication.class, args);
    }
}
