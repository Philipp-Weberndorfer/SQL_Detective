package at.htlwels.sqldetective.api;

/**
 * Einheitliche Fehlerantwort aller Endpunkte. Die Meldung ist fuer Spieler
 * gedacht und wird im Frontend direkt angezeigt (F28).
 *
 * @param message lesbarer Text, niemals ein Stacktrace
 * @param type    VALIDATION | SQL | TIMEOUT | BAD_REQUEST | UNAUTHORIZED | FORBIDDEN | CONFLICT | NOT_FOUND | RULE |
 *                KI_UNAVAILABLE | LIMIT | INTERNAL - mit Bedeutung in der Swagger-Doku (config/OpenApiConfig)
 */
public record ApiError(String message, String type) {
}
