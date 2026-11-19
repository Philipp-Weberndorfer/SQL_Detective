package at.htlwels.sqldetective.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Basis aller MCP-Tests: ein gemeinsamer Spring-Kontext gegen die Testcontainer,
 * dazu Hilfen fuer JSON-RPC-Aufrufe und Testdaten.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class McpTestBase {

    private static final AtomicInteger IDS = new AtomicInteger();

    @DynamicPropertySource
    static void databases(DynamicPropertyRegistry registry) {
        McpTestDatabases.register(registry);
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    /** JSON-RPC-Anfrage mit dem richtigen Schluessel, ohne Spieler. */
    protected MockHttpServletRequestBuilder rpc(String method, JsonNode params) throws Exception {
        ObjectNode message = json.createObjectNode();
        message.put("jsonrpc", "2.0");
        message.put("id", IDS.incrementAndGet());
        message.put("method", method);
        if (params != null) {
            message.set("params", params);
        }
        return post("/mcp")
                .header("Authorization", "Bearer " + McpTestDatabases.SECRET)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                .content(json.writeValueAsString(message));
    }

    /** tools/call fuer einen Spieler in einem Fall; liefert das ganze JSON-RPC-Ergebnis. */
    protected JsonNode call(long player, String caseId, String tool, JsonNode arguments) throws Exception {
        ObjectNode params = json.createObjectNode();
        params.put("name", tool);
        params.set("arguments", arguments == null ? json.createObjectNode() : arguments);
        String body = mvc.perform(rpc("tools/call", params)
                        .header("X-SQLD-Player", String.valueOf(player))
                        .header("X-SQLD-Case", caseId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    /** Nur der strukturierte Inhalt eines erfolgreichen Tool-Aufrufs. */
    protected JsonNode tool(long player, String caseId, String tool) throws Exception {
        return tool(player, caseId, tool, null);
    }

    protected JsonNode tool(long player, String caseId, String tool, JsonNode arguments) throws Exception {
        JsonNode response = call(player, caseId, tool, arguments);
        JsonNode result = response.path("result");
        if (result.path("isError").asBoolean(true)) {
            throw new AssertionError("Tool " + tool + " meldet einen Fehler: " + response);
        }
        return result.path("structuredContent");
    }

    // ------------------------------------------------------------ Testdaten

    /** Neuer Spieler direkt in der Anwendungsdatenbank. */
    protected static long newPlayer() throws Exception {
        String name = "p" + UUID.randomUUID().toString().substring(0, 8);
        try (Connection conn = McpTestDatabases.connectAppAsOwner();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO users (username, email, password_hash) VALUES (?, ?, 'x') RETURNING id")) {
            ps.setString(1, name);
            ps.setString(2, name + "@example.com");
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    protected static void sql(String statement, Object... values) throws Exception {
        try (Connection conn = McpTestDatabases.connectAppAsOwner();
             PreparedStatement ps = conn.prepareStatement(statement)) {
            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }
            ps.execute();
        }
    }

    protected static void startCase(long player, String caseId, String currentMission) throws Exception {
        sql("INSERT INTO case_progress (user_id, case_id, status, current_mission, started_at) "
                + "VALUES (?, ?, 'IN_PROGRESS', ?, NOW())", player, caseId, currentMission);
    }

    protected static void mission(long player, String caseId, String missionId, boolean solved, int attempts)
            throws Exception {
        sql("INSERT INTO mission_progress (user_id, case_id, mission_id, solved, attempts) VALUES (?, ?, ?, ?, ?)",
                player, caseId, missionId, solved, attempts);
    }

    protected static void hint(long player, String caseId, String missionId, int level) throws Exception {
        sql("INSERT INTO hint_log (user_id, case_id, mission_id, hint_level) VALUES (?, ?, ?, ?)",
                player, caseId, missionId, level);
    }
}
