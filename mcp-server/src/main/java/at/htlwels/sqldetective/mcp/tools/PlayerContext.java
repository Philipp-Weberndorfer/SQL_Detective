package at.htlwels.sqldetective.mcp.tools;

/**
 * Fuer wen und in welchem Fall ein Tool laeuft.
 *
 * Kommt ausschliesslich aus den Headern X-SQLD-Player und X-SQLD-Case, die das
 * Backend setzt. Kein Tool nimmt Spieler oder Fall als Parameter - die KI kann
 * also weder einen anderen Spieler noch einen anderen Fall abfragen (AE-07, F119).
 */
public record PlayerContext(long userId, String caseId) {
}
