package at.htlwels.sqldetective.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * API-Dokumentation unter /swagger-ui.html (SCRUM-92, F130).
 *
 * Die Bereiche (Tags) werden hier zentral nach dem Pfad vergeben, nicht je
 * Controller - so landen auch neue Endpunkte sofort im richtigen Bereich, und
 * ApiDocsTest schlaegt an, wenn ein Pfad in keinen Bereich passt. Ebenso
 * bekommt jede Operation die Fehlercodes, die fuer alle gelten (401 ohne
 * Anmeldung, 403 ohne CSRF-Token, 404 bei unbekanntem Fall, 500), jeweils mit
 * dem einheitlichen Fehlerformat.
 */
@Configuration
public class OpenApiConfig {

    public record Area(String name, String description) {
    }

    /** Bereiche in der Reihenfolge, in der Swagger sie anzeigt. */
    public static final List<Area> AREAS = List.of(
            new Area("Anmeldung", "Konto anlegen, anmelden, abmelden. Die Sitzung liegt im Cookie JSESSIONID."),
            new Area("Fälle", "Fallübersicht, Fall mit Fortschritt, Tabellen des Falls und das Finale."),
            new Area("Abfragen", "SQL-Abfragen der Spieler – nur lesend gegen die Ermittlungsdatenbank des Falls."),
            new Area("Hinweise", "Gestufte Hinweise zur offenen Mission, die Komplettlösung erst ganz am Ende."),
            new Area("Beweise", "Evidence Board: gefundene Beweisstücke sichern."),
            new Area("Chat", "KI-Detektiv und AI SQL Error Coach – Hinweise, niemals Lösungen."),
            new Area("Profil", "XP, Level und gelöste Fälle des angemeldeten Spielers."),
            new Area("Notizen", "Detective Notebook: eigene Notizen je Fall, optional mit Abfrage und Ergebnis."),
            new Area("System", "Zustand des Systems, ohne Anmeldung."));

    /** Ohne Anmeldung erreichbar (Logout antwortet auch ohne Sitzung mit 204) - alle anderen sonst 401. */
    public static final Set<String> OPEN_PATHS =
            Set.of("/api/health", "/api/auth/register", "/api/auth/login", "/api/auth/logout");

    /** Alle Werte von "type" im Fehlerformat. */
    public static final List<String> ERROR_TYPES = List.of(
            "VALIDATION", "SQL", "BAD_REQUEST", "UNAUTHORIZED", "FORBIDDEN", "NOT_FOUND", "TIMEOUT",
            "CONFLICT", "RULE", "LIMIT", "INTERNAL", "KI_UNAVAILABLE");

    static final String ERROR_SCHEMA = "ApiError";

    private static final String DESCRIPTION = """
            REST-API des Lernspiels **SQL Detective**. Alle Endpunkte liefern JSON, Zeitangaben ohne Zeitzone \
            (Serverzeit).

            ## Anmeldung – auch direkt hier in Swagger

            1. Einmal `POST /api/auth/register`, danach `POST /api/auth/login` mit Benutzername und Passwort \
            ausführen. Das Backend legt die Sitzung im Cookie `JSESSIONID` an, der Browser schickt es ab dann \
            automatisch mit.
            2. Schreibende Aufrufe (POST, DELETE) brauchen zusätzlich das **CSRF-Token**: Das Backend setzt bei jeder \
            Antwort das Cookie `XSRF-TOKEN`, sein Wert gehört in den Header `X-XSRF-TOKEN`. Swagger UI erledigt das \
            hier automatisch. Antwortet ein POST mit 403, einfach noch einmal ausführen – beim allerersten Aufruf \
            gab es das Cookie noch nicht.
            3. Ohne Anmeldung antworten alle Endpunkte außer Registrierung, Login, Logout und Health mit **401**.

            Andere Clients machen es genauso: Cookies speichern und bei jedem POST/DELETE das Cookie `XSRF-TOKEN` als \
            Header `X-XSRF-TOKEN` mitschicken.

            ## Fehlerformat

            Jeder Fehler hat die Form `{"message": "...", "type": "..."}` (Schema `ApiError`). `message` ist ein \
            lesbarer deutscher Text für Spieler, nie ein Stacktrace. Mögliche Werte von `type`:

            | type | HTTP | Bedeutung |
            |---|---|---|
            | `VALIDATION` | 400 | Eingabe abgewiesen: leeres Feld, verbotene SQL-Anweisung, zu lange Notiz … |
            | `SQL` | 400 | PostgreSQL hat die Spielerabfrage abgelehnt, die Meldung nennt den Grund |
            | `BAD_REQUEST` | 400, 405, 415 | Anfrage nicht lesbar (kein JSON) oder falsche Methode |
            | `UNAUTHORIZED` | 401 | Nicht angemeldet, Sitzung abgelaufen oder Login falsch |
            | `FORBIDDEN` | 403 | CSRF-Token fehlt oder ist falsch |
            | `NOT_FOUND` | 404 | Fall, Tabelle oder Notiz unbekannt |
            | `TIMEOUT` | 408 | Abfrage hat das Zeitlimit überschritten |
            | `CONFLICT` | 409 | Benutzername oder E-Mail-Adresse schon vergeben |
            | `RULE` | 409 | Spielregel verletzt, z. B. Hinweis ohne offene Mission |
            | `LIMIT` | 429 | Tageslimit für Chatnachrichten erreicht |
            | `INTERNAL` | 500 | Unerwarteter Fehler |
            | `KI_UNAVAILABLE` | 503 | KI-Detektiv gerade nicht erreichbar – das Spiel läuft weiter |

            Lösungen, erwartete Ergebnisse und noch nicht gefundene Beweise liefert kein Endpunkt.
            """;

    /** Beispiel-Bodies je Schema - fehlt ein Schema (Endpunkt noch nicht da), passiert nichts. */
    static final Map<String, Object> EXAMPLES = Map.of(
            "RegisterRequest", Map.of("username", "max", "email", "max@example.com", "password", "geheim123"),
            "LoginRequest", Map.of("username", "max", "password", "geheim123"),
            "QueryRequest", Map.of("caseId", "case-001",
                    "sql", "SELECT first_name, last_name FROM persons WHERE last_name LIKE 'B%'"),
            "ChatRequest", Map.of("message", "In welcher Tabelle sehe ich, wer sich zuletzt angemeldet hat?"),
            "ConclusionRequest", Map.of("answer", "<eine der Antworten aus GET /conclusion>",
                    "evidenceIds", List.of("e1", "e3")),
            "SolutionRequest", Map.of("confirmed", true),
            "NoteRequest", Map.of("text", "NB-042 war zuletzt Anna Berger zugeordnet.",
                    "linkedQuery", "SELECT first_name, last_name FROM persons WHERE id = 7",
                    "linkedResult", Map.of("columns", List.of("first_name", "last_name"),
                            "rows", List.of(List.of("Anna", "Berger")), "truncated", false)));

    /** Bereich eines Pfads; null, wenn keiner passt (dann schlaegt ApiDocsTest an). */
    public static String areaOf(String path) {
        if (path.startsWith("/api/auth/")) {
            return "Anmeldung";
        }
        if (path.equals("/api/queries") || path.matches("/api/cases/[^/]+/queries(/.*)?")) {
            return "Abfragen";
        }
        if (path.matches("/api/cases/[^/]+/hints(/.*)?")) {
            return "Hinweise";
        }
        if (path.matches("/api/cases/[^/]+/evidence(/.*)?")) {
            return "Beweise";
        }
        if (path.matches("/api/cases/[^/]+/chat(/.*)?")) {
            return "Chat";
        }
        if (path.matches("/api/cases/[^/]+/notes(/.*)?")) {
            return "Notizen";
        }
        if (path.equals("/api/me") || path.startsWith("/api/me/")) {
            return "Profil";
        }
        if (path.equals("/api/health")) {
            return "System";
        }
        if (path.equals("/api/cases") || path.startsWith("/api/cases/")) {
            return "Fälle";
        }
        return null;
    }

    @Bean
    public OpenAPI sqlDetectiveOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("SQL Detective API")
                        .version("Sprint 4")
                        .description(DESCRIPTION))
                .tags(AREAS.stream().map(a -> new Tag().name(a.name()).description(a.description())).toList())
                .components(new Components());
    }

    @Bean
    public OpenApiCustomizer sqlDetectiveDocs() {
        return openApi -> {
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            openApi.getComponents().addSchemas(ERROR_SCHEMA, errorSchema());
            addLogout(openApi);
            openApi.getPaths().forEach((path, item) ->
                    item.readOperationsMap().forEach((method, operation) -> document(path, method, operation)));
            EXAMPLES.forEach((name, example) -> {
                Schema<?> schema = openApi.getComponents().getSchemas() == null
                        ? null : openApi.getComponents().getSchemas().get(name);
                if (schema != null) {
                    schema.setExample(example);
                }
            });
        };
    }

    private static void document(String path, PathItem.HttpMethod method, Operation operation) {
        String area = areaOf(path);
        if (area != null) {
            operation.setTags(List.of(area));
        }
        if (operation.getResponses() == null) {
            operation.setResponses(new ApiResponses());
        }
        ApiResponses responses = operation.getResponses();
        if (operation.getRequestBody() != null) {
            addIfMissing(responses, "400", "Eingabe abgewiesen (VALIDATION) oder kein gültiges JSON (BAD_REQUEST)");
        }
        if (!OPEN_PATHS.contains(path)) {
            addIfMissing(responses, "401", "Nicht angemeldet oder Sitzung abgelaufen (UNAUTHORIZED)");
        }
        if (method != PathItem.HttpMethod.GET) {
            addIfMissing(responses, "403", "CSRF-Token im Header X-XSRF-TOKEN fehlt oder ist falsch (FORBIDDEN)");
        }
        if (path.contains("{caseId}")) {
            addIfMissing(responses, "404", "Unbekannter Fall (NOT_FOUND)");
        }
        addIfMissing(responses, "500", "Unerwarteter Fehler (INTERNAL)");

        // Alle Fehler haben dasselbe Format - ausser der Health-Antwort, die auch bei 503 ihren Status liefert.
        if (!path.equals("/api/health")) {
            responses.forEach((code, response) -> {
                if (code.startsWith("4") || code.startsWith("5")) {
                    response.setContent(errorContent());
                }
            });
        }
    }

    private static void addIfMissing(ApiResponses responses, String code, String description) {
        if (!responses.containsKey(code)) {
            responses.addApiResponse(code, new ApiResponse().description(description));
        }
    }

    /** Logout uebernimmt Spring Security selbst - ohne Controller, deshalb hier von Hand. */
    private static void addLogout(OpenAPI openApi) {
        if (openApi.getPaths() == null || openApi.getPaths().containsKey("/api/auth/logout")) {
            return;
        }
        Operation logout = new Operation()
                .summary("Abmelden und Sitzung beenden")
                .description("Beendet die Sitzung, auch wenn keine bestand. Danach antworten geschützte Endpunkte mit 401.")
                .operationId("logout")
                .responses(new ApiResponses()
                        .addApiResponse("204", new ApiResponse().description("Abgemeldet")));
        openApi.getPaths().addPathItem("/api/auth/logout", new PathItem().post(logout));
    }

    private static Content errorContent() {
        return new Content().addMediaType(org.springframework.http.MediaType.APPLICATION_JSON_VALUE,
                new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + ERROR_SCHEMA)));
    }

    private static Schema<?> errorSchema() {
        Map<String, Schema> properties = new LinkedHashMap<>();
        properties.put("message", new StringSchema()
                .description("Lesbarer Text für Spieler, nie ein Stacktrace")
                .example("Bitte melde dich zuerst an."));
        StringSchema type = new StringSchema();
        type.setEnum(ERROR_TYPES);
        type.description("Art des Fehlers - siehe Tabelle in der Beschreibung oben");
        type.example("UNAUTHORIZED");
        properties.put("type", type);
        ObjectSchema schema = new ObjectSchema();
        schema.setProperties(properties);
        schema.setRequired(List.of("message", "type"));
        schema.description("Einheitliches Fehlerformat aller Endpunkte");
        return schema;
    }
}
