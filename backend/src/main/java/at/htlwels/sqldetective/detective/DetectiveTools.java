package at.htlwels.sqldetective.detective;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Die Tools, mit denen der KI-Detektiv den Spielzustand liest - im Betrieb die
 * des eigenen MCP-Servers ({@link HttpMcpClient}).
 */
public interface DetectiveTools {

    /** Ein Tool, wie es der MCP-Server beschreibt. */
    record ToolSpec(String name, String description, JsonNode inputSchema) {
    }

    /** @throws KiUnavailableException wenn der MCP-Server nicht erreichbar ist */
    List<ToolSpec> list();

    /**
     * Fuehrt ein Tool fuer genau diesen Spieler und Fall aus. Die KI waehlt nur
     * Name und Argumente - Spieler und Fall setzt das Backend.
     *
     * @return das Ergebnis als JSON-Objekt; bei einem Fehler {"error": "..."}
     */
    JsonNode call(String name, JsonNode arguments, long userId, String caseId);
}
