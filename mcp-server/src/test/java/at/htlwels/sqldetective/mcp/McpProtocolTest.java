package at.htlwels.sqldetective.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** SCRUM-72: Das MCP-Protokoll (JSON-RPC 2.0 ueber Streamable HTTP) und der Zugangsschutz. */
class McpProtocolTest extends McpTestBase {

    private ObjectNode initParams(String version) {
        ObjectNode params = json.createObjectNode();
        params.put("protocolVersion", version);
        params.putObject("capabilities");
        params.putObject("clientInfo").put("name", "test").put("version", "1");
        return params;
    }

    @Test
    @DisplayName("Ohne oder mit falschem Schluessel gibt es nur 401")
    void requiresSharedSecret() throws Exception {
        String body = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";
        mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/mcp").header("Authorization", "Bearer falsch").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("SCRUM-97: GET /health antwortet ohne Schluessel nur mit UP, alles andere bleibt geschuetzt")
    void healthWithoutSecret() throws Exception {
        mvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(post("/health")).andExpect(status().isUnauthorized());
        mvc.perform(get("/health/../mcp")).andExpect(status().isUnauthorized());
        mvc.perform(get("/mcp")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("initialize handelt die Protokollversion aus und meldet nur Tools")
    void initialize() throws Exception {
        mvc.perform(rpc("initialize", initParams("2025-06-18")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jsonrpc").value("2.0"))
                .andExpect(jsonPath("$.result.protocolVersion").value("2025-06-18"))
                .andExpect(jsonPath("$.result.capabilities.tools").exists())
                .andExpect(jsonPath("$.result.capabilities.resources").doesNotExist())
                .andExpect(jsonPath("$.result.serverInfo.name").value("sql-detective-mcp"));

        mvc.perform(rpc("initialize", initParams("1999-01-01")))
                .andExpect(jsonPath("$.result.protocolVersion").value("2025-11-25"));
    }

    @Test
    @DisplayName("Notifications werden mit 202 ohne Inhalt bestaetigt, ping antwortet leer")
    void notificationsAndPing() throws Exception {
        mvc.perform(post("/mcp").header("Authorization", "Bearer " + McpTestDatabases.SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"))
                .andExpect(status().isAccepted());
        mvc.perform(rpc("ping", null))
                .andExpect(jsonPath("$.result").isEmpty());
    }

    @Test
    @DisplayName("tools/list liefert die acht Lese-Tools - keines nimmt Spieler oder Fall als Parameter")
    void listsTools() throws Exception {
        String body = mvc.perform(rpc("tools/list", null)).andReturn().getResponse().getContentAsString();
        JsonNode tools = json.readTree(body).path("result").path("tools");

        List<String> names = new ArrayList<>();
        for (JsonNode tool : tools) {
            names.add(tool.path("name").asText());
            assertThat(tool.path("description").asText()).isNotBlank();
            assertThat(tool.path("inputSchema").path("type").asText()).isEqualTo("object");
            List<String> parameters = new ArrayList<>();
            tool.path("inputSchema").path("properties").fieldNames().forEachRemaining(parameters::add);
            assertThat(parameters).as(tool.path("name").asText())
                    .noneMatch(p -> p.toLowerCase().matches(".*(user|player|spieler|case|fall).*"));
        }
        assertThat(names).containsExactlyInAnyOrder("get_case", "get_current_mission", "get_case_schema",
                "get_discovered_evidence", "get_query_history", "get_previous_hints", "get_player_progress",
                "get_player_skills");
    }

    @Test
    @DisplayName("Unbekanntes Tool, fehlender Spieler oder unbekannter Fall ergeben einen JSON-RPC-Fehler")
    void rejectsBadToolCalls() throws Exception {
        long player = newPlayer();
        assertThat(call(player, "case-001", "drop_everything", null).path("error").path("code").asInt())
                .isEqualTo(-32602);
        assertThat(call(player, "case-999", "get_case", null).path("error").path("code").asInt())
                .isEqualTo(-32602);

        ObjectNode params = json.createObjectNode().put("name", "get_case");
        mvc.perform(rpc("tools/call", params))   // ohne X-SQLD-Player / X-SQLD-Case
                .andExpect(jsonPath("$.error.code").value(-32602));
        mvc.perform(rpc("tools/call", params).header("X-SQLD-Player", "abc").header("X-SQLD-Case", "case-001"))
                .andExpect(jsonPath("$.error.code").value(-32602));
    }

    @Test
    @DisplayName("Unbekannte Methoden, kaputtes JSON und GET werden abgewiesen")
    void rejectsInvalidRequests() throws Exception {
        mvc.perform(rpc("resources/list", null))
                .andExpect(jsonPath("$.error.code").value(-32601));
        mvc.perform(post("/mcp").header("Authorization", "Bearer " + McpTestDatabases.SECRET)
                        .contentType(MediaType.APPLICATION_JSON).content("{kaputt"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(-32700));
        mvc.perform(get("/mcp").header("Authorization", "Bearer " + McpTestDatabases.SECRET))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", "POST"));
    }
}
