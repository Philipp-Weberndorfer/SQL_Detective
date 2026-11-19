package at.htlwels.sqldetective.mcp.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Ein MCP-Tool: Name, Beschreibung fuer die KI, JSON-Schema der Parameter und
 * die Funktion, die es ausfuehrt. Das Ergebnis ist ein beliebiges Objekt, das
 * als JSON zurueckgeht.
 */
public record ToolDefinition(String name, String description, ObjectNode inputSchema, Handler handler) {

    @FunctionalInterface
    public interface Handler {
        Object call(JsonNode arguments, PlayerContext context);
    }
}
