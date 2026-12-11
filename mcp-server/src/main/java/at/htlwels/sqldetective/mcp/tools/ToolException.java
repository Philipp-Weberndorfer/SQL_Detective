package at.htlwels.sqldetective.mcp.tools;

/**
 * Ein Tool kann die Anfrage nicht beantworten (z. B. unbekannter Fall). Die
 * Meldung geht als Tool-Ergebnis mit isError an die KI - nie ein Stacktrace.
 */
public class ToolException extends RuntimeException {

    public ToolException(String message) {
        super(message);
    }
}
