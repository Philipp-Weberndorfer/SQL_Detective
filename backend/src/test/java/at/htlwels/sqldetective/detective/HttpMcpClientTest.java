package at.htlwels.sqldetective.detective;

import at.htlwels.sqldetective.detective.DetectiveTools.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** SCRUM-66: Der MCP-Client des Backends gegen einen nachgebauten MCP-Server. */
class HttpMcpClientTest {

    private static final String URL = "http://mcp.test/mcp";

    private final ObjectMapper json = new ObjectMapper();
    private MockRestServiceServer server;
    private HttpMcpClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = HttpMcpClient.withBuilder(builder, json, URL, "s3cret");
    }

    private void expectHandshake() {
        server.expect(requestTo(URL))
                .andExpect(header("Authorization", "Bearer s3cret"))
                .andExpect(jsonPath("$.method").value("initialize"))
                .andExpect(jsonPath("$.params.protocolVersion").value(HttpMcpClient.PROTOCOL_VERSION))
                .andRespond(withSuccess("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"protocolVersion\":\"2025-06-18\"}}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.method").value("notifications/initialized"))
                .andExpect(jsonPath("$.id").doesNotExist())
                .andRespond(withStatus(HttpStatus.ACCEPTED));
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.method").value("tools/list"))
                .andExpect(header("MCP-Protocol-Version", "2025-06-18"))
                .andRespond(withSuccess("""
                        {"jsonrpc":"2.0","id":2,"result":{"tools":[
                          {"name":"get_case","description":"Fall","inputSchema":{"type":"object","properties":{}}}]}}
                        """, MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("Erst initialize, dann tools/list - danach kommt die Liste aus dem Zwischenspeicher")
    void handshakeAndCache() {
        expectHandshake();

        List<ToolSpec> tools = client.list();
        assertThat(tools).extracting(ToolSpec::name).containsExactly("get_case");
        assertThat(client.list()).isSameAs(tools);
        server.verify();
    }

    @Test
    @DisplayName("tools/call schickt Spieler und Fall als Header und liefert den strukturierten Inhalt")
    void callSendsPlayerAndCase() {
        server.expect(requestTo(URL))
                .andExpect(header("X-SQLD-Player", "7"))
                .andExpect(header("X-SQLD-Case", "case-001"))
                .andExpect(header("Authorization", "Bearer s3cret"))
                .andExpect(jsonPath("$.method").value("tools/call"))
                .andExpect(jsonPath("$.params.name").value("get_case"))
                .andRespond(withSuccess("""
                        {"jsonrpc":"2.0","id":1,"result":{"content":[{"type":"text","text":"{}"}],
                         "structuredContent":{"title":"Der verschwundene Laptop"},"isError":false}}
                        """, MediaType.APPLICATION_JSON));

        JsonNode result = client.call("get_case", json.createObjectNode(), 7, "case-001");
        assertThat(result.path("title").asText()).isEqualTo("Der verschwundene Laptop");
    }

    @Test
    @DisplayName("Tool- und Protokollfehler kommen als {error} zurueck, damit die KI weiterarbeiten kann")
    void errorsBecomeErrorObjects() {
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"jsonrpc":"2.0","id":1,"result":{"content":[{"type":"text","text":"Den Fall gibt es nicht."}],"isError":true}}
                """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"jsonrpc":"2.0","id":2,"error":{"code":-32602,"message":"Unbekanntes Tool: x"}}
                """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThat(client.call("get_case", null, 7, "case-001").path("error").asText()).isEqualTo("Den Fall gibt es nicht.");
        assertThat(client.call("x", null, 7, "case-001").path("error").asText()).contains("Unbekanntes Tool");
        assertThat(client.call("get_case", null, 7, "case-001").has("error")).isTrue();
    }

    @Test
    @DisplayName("Ist der MCP-Server nicht erreichbar, ist der KI-Detektiv nicht verfuegbar")
    void serverDown() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> client.list()).isInstanceOf(KiUnavailableException.class);
    }
}
