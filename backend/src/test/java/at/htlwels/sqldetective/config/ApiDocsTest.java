package at.htlwels.sqldetective.config;

import at.htlwels.sqldetective.ApiTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests zu SCRUM-92: Jeder Endpunkt steht in /v3/api-docs, ist einem Bereich
 * zugeordnet und hat Beschreibung und Fehlercodes.
 *
 * Die Endpunkte werden aus den Controllern gelesen, nicht von Hand aufgezaehlt -
 * ein neuer Controller ohne passende Doku laesst diesen Test also sofort fehlschlagen.
 */
class ApiDocsTest extends ApiTestBase {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mappings;

    @Autowired
    ObjectMapper json;

    private JsonNode docs;

    @BeforeEach
    void loadDocs() throws Exception {
        String body = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        docs = json.readTree(body);
    }

    /** Pfad und Methode jeder Controller-Methode unter /api. */
    private List<String[]> endpoints() {
        List<String[]> result = new ArrayList<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> e : mappings.getHandlerMethods().entrySet()) {
            if (!e.getValue().getBeanType().getPackageName().startsWith("at.htlwels.sqldetective")) {
                continue;
            }
            Set<String> patterns = e.getKey().getPatternValues();
            Set<RequestMethod> methods = e.getKey().getMethodsCondition().getMethods();
            for (String pattern : patterns) {
                for (RequestMethod method : methods) {
                    result.add(new String[] {pattern, method.name().toLowerCase()});
                }
            }
        }
        return result;
    }

    @Test
    @DisplayName("/v3/api-docs ist ohne Anmeldung erreichbar und enthaelt jeden Controller-Pfad mit Beschreibung")
    void everyControllerPathIsDocumented() {
        List<String[]> endpoints = endpoints();
        assertTrue(endpoints.size() >= 18, "zu wenige Endpunkte gefunden: " + endpoints.size());

        for (String[] endpoint : endpoints) {
            String where = endpoint[1].toUpperCase() + " " + endpoint[0];
            JsonNode operation = docs.path("paths").path(endpoint[0]).path(endpoint[1]);
            assertFalse(operation.isMissingNode(), where + " fehlt in /v3/api-docs");
            assertFalse(operation.path("summary").asText().isBlank(), where + " hat keine Beschreibung");
        }
    }

    @Test
    @DisplayName("Jede Operation liegt in genau einem der Bereiche, die Bereiche stehen in fester Reihenfolge")
    void everyOperationHasOneArea() {
        List<String> areas = OpenApiConfig.AREAS.stream().map(OpenApiConfig.Area::name).toList();
        List<String> tags = StreamSupport.stream(docs.path("tags").spliterator(), false)
                .map(t -> t.path("name").asText()).toList();
        assertEquals(areas, tags);

        docs.path("paths").properties().forEach(path -> path.getValue().properties().forEach(op -> {
            String where = op.getKey().toUpperCase() + " " + path.getKey();
            JsonNode opTags = op.getValue().path("tags");
            assertEquals(1, opTags.size(), where + " hat nicht genau einen Bereich");
            assertTrue(areas.contains(opTags.get(0).asText()), where + " liegt in keinem bekannten Bereich");
        }));
        assertEquals("Anmeldung", OpenApiConfig.areaOf("/api/auth/login"));
        assertEquals("Notizen", OpenApiConfig.areaOf("/api/cases/{caseId}/notes/{noteId}"));
        assertEquals("Profil", OpenApiConfig.areaOf("/api/me/summary"));
        assertEquals("Abfragen", OpenApiConfig.areaOf("/api/cases/{caseId}/queries"));
        assertEquals("Fälle", OpenApiConfig.areaOf("/api/cases/last"));
    }

    @Test
    @DisplayName("Fehlercodes: 401 bei geschuetzten, 403 bei schreibenden Endpunkten, alle Fehler im Format ApiError")
    void errorCodesAreDocumented() {
        docs.path("paths").properties().forEach(path -> path.getValue().properties().forEach(op -> {
            String where = op.getKey().toUpperCase() + " " + path.getKey();
            JsonNode responses = op.getValue().path("responses");
            if (!OpenApiConfig.OPEN_PATHS.contains(path.getKey())) {
                assertTrue(responses.has("401"), where + " ohne 401");
            }
            if (!op.getKey().equals("get")) {
                assertTrue(responses.has("403"), where + " ohne 403");
            }
            if (path.getKey().contains("{caseId}")) {
                assertTrue(responses.has("404"), where + " ohne 404");
            }
            if (!path.getKey().equals("/api/health")) {
                responses.properties().forEach(r -> {
                    if (r.getKey().startsWith("4") || r.getKey().startsWith("5")) {
                        assertEquals("#/components/schemas/ApiError",
                                r.getValue().path("content").path("application/json").path("schema").path("$ref").asText(),
                                where + " " + r.getKey() + " ohne ApiError");
                    }
                });
            }
        }));
        assertFalse(docs.path("paths").path("/api/auth/logout").path("post").isMissingNode(), "Logout fehlt");
    }

    @Test
    @DisplayName("Fehlerformat mit allen type-Werten, Anmeldung mit Sitzung und CSRF erklaert, Beispiel-Bodies")
    void errorFormatSessionAndExamples() {
        JsonNode error = docs.path("components").path("schemas").path("ApiError");
        List<String> types = StreamSupport.stream(error.path("properties").path("type").path("enum").spliterator(), false)
                .map(JsonNode::asText).toList();
        assertEquals(OpenApiConfig.ERROR_TYPES, types);

        String description = docs.path("info").path("description").asText();
        for (String needed : List.of("X-XSRF-TOKEN", "XSRF-TOKEN", "JSESSIONID", "/api/auth/login", "KI_UNAVAILABLE")) {
            assertTrue(description.contains(needed), "Beschreibung erwaehnt " + needed + " nicht");
        }
        for (String type : OpenApiConfig.ERROR_TYPES) {
            assertTrue(description.contains("`" + type + "`"), "type " + type + " fehlt in der Tabelle");
        }

        JsonNode schemas = docs.path("components").path("schemas");
        assertEquals("case-001", schemas.path("QueryRequest").path("example").path("caseId").asText());
        assertEquals("max", schemas.path("LoginRequest").path("example").path("username").asText());
        assertTrue(schemas.path("RegisterRequest").path("example").has("email"));
        assertTrue(schemas.path("ChatRequest").path("example").has("message"));
        assertTrue(schemas.path("SolutionRequest").path("example").path("confirmed").asBoolean());
    }
}
