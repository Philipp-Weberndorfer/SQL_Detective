package at.htlwels.sqldetective.mcp.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * Zwei Verbindungen, beide nur lesend:
 *
 * appDataSource  - Benutzer mcp_readonly: SELECT auf Fortschritt, Beweise,
 *                  Abfrageprotokoll, Hinweise und Skills. Keine Benutzerdaten.
 * gameDataSource - Benutzer game_readonly: nur fuer den Aufbau der Falltabellen.
 *
 * Beide starten "lazy" (initializationFailTimeout -1): Den Benutzer mcp_readonly
 * legt das Backend erst bei seinem Start an. Der MCP-Server faehrt trotzdem hoch
 * und verbindet sich beim ersten Tool-Aufruf.
 */
@Configuration
public class DataSourceConfig {

    @Bean
    public DataSource appDataSource(@Value("${mcp.app-db.url}") String url,
                                    @Value("${mcp.app-db.username}") String username,
                                    @Value("${mcp.app-db.password}") String password) {
        return readOnlyPool("mcp-app-db-pool", url, username, password);
    }

    @Bean
    public DataSource gameDataSource(@Value("${mcp.game-db.url}") String url,
                                     @Value("${mcp.game-db.username}") String username,
                                     @Value("${mcp.game-db.password}") String password) {
        return readOnlyPool("mcp-game-db-pool", url, username, password);
    }

    @Bean
    public JdbcTemplate appJdbcTemplate(@Qualifier("appDataSource") DataSource appDataSource) {
        return new JdbcTemplate(appDataSource);
    }

    @Bean
    public JdbcTemplate gameJdbcTemplate(@Qualifier("gameDataSource") DataSource gameDataSource) {
        return new JdbcTemplate(gameDataSource);
    }

    private static DataSource readOnlyPool(String name, String url, String username, String password) {
        HikariDataSource ds = new HikariDataSource();
        ds.setPoolName(name);
        ds.setJdbcUrl(url);
        ds.setUsername(username);
        ds.setPassword(password);
        ds.setMaximumPoolSize(4);
        ds.setReadOnly(true);
        ds.setInitializationFailTimeout(-1);
        return ds;
    }
}
