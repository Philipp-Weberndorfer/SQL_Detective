package at.htlwels.sqldetective.config;

import at.htlwels.sqldetective.ApiTestBase;
import at.htlwels.sqldetective.TestDatabases;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Der Nur-Lese-Benutzer des MCP-Servers (SCRUM-72, AE-07), angelegt von
 * afterMigrate.sql beim Start des Backends - hier direkt gegen PostgreSQL geprueft.
 */
class McpReaderUserTest extends ApiTestBase {

    private static Connection connectAsMcpReader() throws SQLException {
        return DriverManager.getConnection(TestDatabases.APP_DB.getJdbcUrl(), "mcp_readonly", "mcp_dev");
    }

    @ParameterizedTest
    @ValueSource(strings = {"case_progress", "mission_progress", "discovered_evidence", "query_log", "hint_log",
            "skill_progress"})
    @DisplayName("Liest die Tabellen, die der KI-Detektiv braucht")
    void readsGameState(String table) {
        assertDoesNotThrow(() -> {
            try (Connection conn = connectAsMcpReader(); Statement s = conn.createStatement()) {
                s.executeQuery("SELECT count(*) FROM " + table).close();
            }
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"users", "notes", "classes", "class_members", "achievements"})
    @DisplayName("Sieht keine Benutzerdaten, Notizen oder Klassen")
    void cannotReadOtherTables(String table) {
        SQLException e = assertThrows(SQLException.class, () -> {
            try (Connection conn = connectAsMcpReader(); Statement s = conn.createStatement()) {
                s.executeQuery("SELECT * FROM " + table).close();
            }
        });
        assertThat(e.getSQLState()).isEqualTo("42501");   // insufficient_privilege
    }

    @Test
    @DisplayName("Kann nichts schreiben")
    void cannotWrite() {
        assertThrows(SQLException.class, () -> {
            try (Connection conn = connectAsMcpReader(); Statement s = conn.createStatement()) {
                s.executeUpdate("DELETE FROM query_log");
            }
        });
        assertThrows(SQLException.class, () -> {
            try (Connection conn = connectAsMcpReader(); Statement s = conn.createStatement()) {
                s.executeUpdate("CREATE TABLE mcp_test (id int)");
            }
        });
    }
}
