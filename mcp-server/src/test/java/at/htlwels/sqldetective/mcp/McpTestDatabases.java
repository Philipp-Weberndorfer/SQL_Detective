package at.htlwels.sqldetective.mcp;

import org.flywaydb.core.Flyway;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Beide Datenbanken wie im Betrieb, als echte PostgreSQL-16-Container:
 *
 *   - Anwendungsdatenbank aus db/app plus den Flyway-Migrationen des Backends.
 *     Dabei entsteht auch mcp_readonly - der MCP-Server verbindet sich in den
 *     Tests mit genau diesem Benutzer.
 *   - Spieldatenbank aus db/game, die Faelle je in ihrem Schema mit
 *     Leserecht fuer game_readonly (so wie es der CaseLoader des Backends macht).
 *
 * Faelle: cases/ des Projekts plus case-900 aus den Testfaellen des Backends.
 */
public final class McpTestDatabases {

    public static final String SECRET = "test-secret";
    public static final String MCP_USER = "mcp_readonly";
    public static final String MCP_PASSWORD = "mcp_test";
    public static final String READONLY_USER = "game_readonly";
    public static final String READONLY_PASSWORD = "readonly_test";

    public static final PostgreSQLContainer<?> APP_DB = new PostgreSQLContainer<>("postgres:16")
            .withDatabaseName("sqldetective_app")
            .withUsername("sqld")
            .withPassword("test")
            .withCopyFileToContainer(MountableFile.forHostPath(projectDir("db", "app")), "/docker-entrypoint-initdb.d/");

    public static final PostgreSQLContainer<?> GAME_DB = new PostgreSQLContainer<>("postgres:16")
            .withDatabaseName("sqldetective_game")
            .withUsername("sqld")
            .withPassword("test")
            .withEnv("GAME_DB_READONLY_USER", READONLY_USER)
            .withEnv("GAME_DB_READONLY_PASSWORD", READONLY_PASSWORD)
            .withCopyFileToContainer(MountableFile.forHostPath(projectDir("db", "game")), "/docker-entrypoint-initdb.d/");

    public static final Path CASES_DIR = prepareCasesDir();

    static {
        APP_DB.start();
        GAME_DB.start();
        Flyway.configure()
                .dataSource(APP_DB.getJdbcUrl(), APP_DB.getUsername(), APP_DB.getPassword())
                .locations("filesystem:" + projectDir("backend", "src", "main", "resources", "db", "migration"))
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .placeholders(Map.of("mcpUser", MCP_USER, "mcpPassword", MCP_PASSWORD))
                .load()
                .migrate();
        loadCases();
    }

    private McpTestDatabases() {
    }

    public static void register(DynamicPropertyRegistry registry) {
        registry.add("mcp.shared-secret", () -> SECRET);
        registry.add("mcp.cases-dir", CASES_DIR::toString);
        registry.add("mcp.app-db.url", APP_DB::getJdbcUrl);
        registry.add("mcp.app-db.username", () -> MCP_USER);
        registry.add("mcp.app-db.password", () -> MCP_PASSWORD);
        registry.add("mcp.game-db.url", GAME_DB::getJdbcUrl);
        registry.add("mcp.game-db.username", () -> READONLY_USER);
        registry.add("mcp.game-db.password", () -> READONLY_PASSWORD);
    }

    /** Als Eigentuemer der Anwendungsdatenbank - nur um Testdaten anzulegen. */
    public static Connection connectAppAsOwner() throws SQLException {
        return DriverManager.getConnection(APP_DB.getJdbcUrl(), APP_DB.getUsername(), APP_DB.getPassword());
    }

    /** Die Fall-Schemas so anlegen wie der CaseLoader des Backends. */
    private static void loadCases() {
        try (Connection conn = DriverManager.getConnection(GAME_DB.getJdbcUrl(), GAME_DB.getUsername(), GAME_DB.getPassword());
             Stream<Path> folders = Files.list(CASES_DIR)) {
            for (Path folder : folders.filter(Files::isDirectory).sorted().toList()) {
                String schema = folder.getFileName().toString().replace('-', '_');
                conn.setAutoCommit(false);
                try (Statement s = conn.createStatement()) {
                    s.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
                    s.execute("CREATE SCHEMA " + schema);
                    s.execute("SET LOCAL search_path TO " + schema);
                    for (String script : new String[]{"schema.sql", "seed.sql"}) {
                        ScriptUtils.executeSqlScript(conn, new EncodedResource(
                                new FileSystemResource(folder.resolve(script)), StandardCharsets.UTF_8));
                    }
                    s.execute("GRANT USAGE ON SCHEMA " + schema + " TO " + READONLY_USER);
                    s.execute("GRANT SELECT ON ALL TABLES IN SCHEMA " + schema + " TO " + READONLY_USER);
                }
                conn.commit();
            }
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Faelle konnten nicht geladen werden", e);
        }
    }

    private static Path prepareCasesDir() {
        try {
            Path dir = Files.createTempDirectory("sqld-mcp-cases-");
            copyTree(projectDir("cases"), dir);
            copyTree(projectDir("backend", "src", "test", "resources", "test-cases"), dir);
            return dir;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void copyTree(Path from, Path to) throws IOException {
        try (Stream<Path> files = Files.walk(from)) {
            for (Path source : files.toList()) {
                Path target = to.resolve(from.relativize(source).toString());
                if (Files.isDirectory(source)) {
                    Files.createDirectories(target);
                } else {
                    Files.copy(source, target);
                }
            }
        }
    }

    /** Tests laufen im Ordner mcp-server/, aus der IDE manchmal in der Projektwurzel. */
    public static Path projectDir(String first, String... more) {
        Path relative = Path.of(first, more);
        Path fromModule = Path.of("..").resolve(relative);
        Path dir = Files.exists(fromModule) ? fromModule : relative;
        return dir.toAbsolutePath().normalize();
    }
}
