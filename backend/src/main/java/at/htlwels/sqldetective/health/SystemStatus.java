package at.htlwels.sqldetective.health;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import javax.sql.DataSource;
import java.net.http.HttpClient;
import java.sql.Connection;
import java.time.Duration;
import java.util.Map;

/**
 * Zustand der Teile, von denen das Spiel abhaengt (SCRUM-97): beide
 * Datenbanken, der MCP-Server und ob ein KI-Schluessel eingerichtet ist.
 *
 * Gibt nie Werte der Konfiguration heraus - nur UP/DOWN bzw. ja/nein.
 */
@Component
public class SystemStatus {

    public static final String UP = "UP";
    public static final String DOWN = "DOWN";

    private final DataSource appDataSource;
    private final DataSource gameDataSource;
    private final RestClient mcp;
    private final String mcpUrl;
    private final boolean aiConfigured;
    private final String model;

    public SystemStatus(@Qualifier("appDataSource") DataSource appDataSource,
                        @Qualifier("gameDataSource") DataSource gameDataSource,
                        RestClient.Builder builder,
                        @Value("${sqldetective.detective.mcp-url}") String mcpUrl,
                        @Value("${sqldetective.detective.mcp-secret}") String mcpSecret,
                        @Value("${sqldetective.detective.gemini.api-key:}") String apiKey,
                        @Value("${sqldetective.detective.gemini.model}") String model) {
        this.appDataSource = appDataSource;
        this.gameDataSource = gameDataSource;
        this.mcpUrl = mcpUrl;
        this.aiConfigured = isConfigured(apiKey);
        this.model = model;
        // kurze Zeitgrenzen: der Healthcheck fragt alle paar Sekunden
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(2));
        this.mcp = builder.clone()
                .requestFactory(factory)
                .baseUrl(mcpUrl)
                .defaultHeader("Authorization", "Bearer " + mcpSecret)
                .defaultHeader("Accept", "application/json, text/event-stream")
                .build();
    }

    static boolean isConfigured(String apiKey) {
        return apiKey != null && !apiKey.isBlank();
    }

    public String appDatabase() {
        return check(appDataSource);
    }

    public String gameDatabase() {
        return check(gameDataSource);
    }

    /** MCP-Ping mit dem gemeinsamen Schluessel - prueft also auch, ob der Schluessel stimmt. */
    public String mcpServer() {
        try {
            Map<?, ?> reply = mcp.post()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("jsonrpc", "2.0", "id", "health", "method", "ping"))
                    .retrieve()
                    .body(Map.class);
            return reply != null && reply.containsKey("result") ? UP : DOWN;
        } catch (Exception e) {
            return DOWN;
        }
    }

    public boolean aiConfigured() {
        return aiConfigured;
    }

    public String mcpUrl() {
        return mcpUrl;
    }

    public String model() {
        return model;
    }

    private static String check(DataSource ds) {
        try (Connection c = ds.getConnection()) {
            return c.isValid(2) ? UP : DOWN;
        } catch (Exception e) {
            return DOWN;
        }
    }
}
