package at.htlwels.sqldetective.detective;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * MCP-Client des Backends (AE-07): spricht mit dem eigenen MCP-Server ueber
 * JSON-RPC 2.0 (Streamable HTTP, Antworten als JSON).
 *
 * Beim ersten Gebrauch: initialize, notifications/initialized, tools/list. Die
 * Tool-Liste wird danach zwischengespeichert. Jeder tools/call traegt Spieler
 * und Fall als Header - die KI kann sie nicht beeinflussen.
 */
@Component
public class HttpMcpClient implements DetectiveTools {

    private static final Logger log = LoggerFactory.getLogger(HttpMcpClient.class);

    static final String PROTOCOL_VERSION = "2025-06-18";

    private final RestClient http;
    private final ObjectMapper json;
    private final AtomicLong ids = new AtomicLong();
    private volatile List<ToolSpec> tools;
    private volatile String negotiatedVersion = PROTOCOL_VERSION;

    @Autowired
    public HttpMcpClient(RestClient.Builder builder, ObjectMapper json,
                         @Value("${sqldetective.detective.mcp-url}") String url,
                         @Value("${sqldetective.detective.mcp-secret}") String secret) {
        this(configure(builder.clone().requestFactory(timeouts()), url, secret), json);
    }

    private HttpMcpClient(RestClient http, ObjectMapper json) {
        this.http = http;
        this.json = json;
    }

    /** Fuer Tests: der Builder wird so verwendet, wie er ist (z. B. an MockRestServiceServer gebunden). */
    static HttpMcpClient withBuilder(RestClient.Builder configured, ObjectMapper json, String url, String secret) {
        return new HttpMcpClient(configure(configured, url, secret), json);
    }

    private static RestClient configure(RestClient.Builder builder, String url, String secret) {
        return builder
                .baseUrl(url)
                .defaultHeader("Authorization", "Bearer " + secret)
                .defaultHeader("Accept", "application/json, text/event-stream")
                .build();
    }

    private static JdkClientHttpRequestFactory timeouts() {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(20));
        return factory;
    }

    @Override
    public List<ToolSpec> list() {
        List<ToolSpec> cached = tools;
        if (cached != null) {
            return cached;
        }
        synchronized (this) {
            if (tools == null) {
                tools = initializeAndList();
            }
            return tools;
        }
    }

    @Override
    public JsonNode call(String name, JsonNode arguments, long userId, String caseId) {
        ObjectNode params = json.createObjectNode();
        params.put("name", name);
        params.set("arguments", arguments == null || arguments.isNull() ? json.createObjectNode() : arguments);
        try {
            JsonNode response = http.post()
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("MCP-Protocol-Version", negotiatedVersion)
                    .header("X-SQLD-Player", String.valueOf(userId))
                    .header("X-SQLD-Case", caseId)
                    .body(request("tools/call", params))
                    .retrieve()
                    .body(JsonNode.class);
            return toolResult(response);
        } catch (RestClientException e) {
            log.warn("MCP-Tool {} nicht erreichbar: {}", name, e.getMessage());
            return error("Das Tool ist gerade nicht erreichbar.");
        }
    }

    private List<ToolSpec> initializeAndList() {
        try {
            ObjectNode init = json.createObjectNode();
            init.put("protocolVersion", PROTOCOL_VERSION);
            init.putObject("capabilities");
            init.putObject("clientInfo").put("name", "sql-detective-backend").put("version", "0.1.0");
            JsonNode initialized = post(request("initialize", init));
            negotiatedVersion = initialized.path("result").path("protocolVersion").asText(PROTOCOL_VERSION);

            ObjectNode notification = json.createObjectNode();
            notification.put("jsonrpc", "2.0");
            notification.put("method", "notifications/initialized");
            http.post().contentType(MediaType.APPLICATION_JSON).header("MCP-Protocol-Version", negotiatedVersion)
                    .body(notification).retrieve().toBodilessEntity();

            JsonNode listed = post(request("tools/list", json.createObjectNode()));
            List<ToolSpec> specs = new ArrayList<>();
            for (JsonNode tool : listed.path("result").path("tools")) {
                specs.add(new ToolSpec(tool.path("name").asText(), tool.path("description").asText(),
                        tool.path("inputSchema")));
            }
            if (specs.isEmpty()) {
                throw new KiUnavailableException(KiUnavailableException.DEFAULT_MESSAGE);
            }
            log.info("MCP-Server verbunden (Protokoll {}): {} Tools", negotiatedVersion, specs.size());
            return List.copyOf(specs);
        } catch (RestClientException e) {
            log.warn("MCP-Server nicht erreichbar: {}", e.getMessage());
            throw new KiUnavailableException(KiUnavailableException.DEFAULT_MESSAGE, e);
        }
    }

    private JsonNode post(ObjectNode message) {
        JsonNode response = http.post()
                .contentType(MediaType.APPLICATION_JSON)
                .header("MCP-Protocol-Version", negotiatedVersion)
                .body(message)
                .retrieve()
                .body(JsonNode.class);
        if (response == null || response.has("error")) {
            throw new KiUnavailableException(KiUnavailableException.DEFAULT_MESSAGE);
        }
        return response;
    }

    private JsonNode toolResult(JsonNode response) {
        if (response == null) {
            return error("Keine Antwort vom Tool.");
        }
        if (response.has("error")) {
            return error(response.path("error").path("message").asText("Fehler beim Tool."));
        }
        JsonNode result = response.path("result");
        if (result.path("isError").asBoolean(false)) {
            return error(result.path("content").path(0).path("text").asText("Fehler beim Tool."));
        }
        if (result.path("structuredContent").isObject()) {
            return result.get("structuredContent");
        }
        ObjectNode text = json.createObjectNode();
        text.put("text", result.path("content").path(0).path("text").asText(""));
        return text;
    }

    private ObjectNode request(String method, ObjectNode params) {
        ObjectNode message = json.createObjectNode();
        message.put("jsonrpc", "2.0");
        message.put("id", ids.incrementAndGet());
        message.put("method", method);
        message.set("params", params);
        return message;
    }

    private ObjectNode error(String message) {
        ObjectNode node = json.createObjectNode();
        node.put("error", message);
        return node;
    }
}
