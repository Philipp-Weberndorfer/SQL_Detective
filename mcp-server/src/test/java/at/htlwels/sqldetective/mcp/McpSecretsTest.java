package at.htlwels.sqldetective.mcp;

import at.htlwels.sqldetective.mcp.data.PublicCase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SCRUM-73: Kein MCP-Tool gibt Loesungen heraus (F75, F118, F119, Architekturregel 3).
 *
 * Fuer JEDEN Fall und JEDES Tool, einmal fuer einen frischen Spieler und einmal
 * fuer einen Spieler mitten im Fall (Mission 1 geloest, bei Mission 2 alle
 * Hinweisstufen inklusive Loesung angezeigt). Geprueft wird:
 *   - kein Feld mit einem Loesungsnamen
 *   - keine Referenzloesung und keine Testabfrage im Text
 *   - kein Text eines Beweises, den der Spieler noch nicht gefunden hat
 *   - kein Hinweistext einer Stufe, die der Spieler noch nicht hat
 *   - Spieler- oder Fallangaben in den Argumenten werden ignoriert
 *
 * Ein neuer Fall-Ordner wird automatisch mitgeprueft.
 */
class McpSecretsTest extends McpTestBase {

    private static final Set<String> SECRET_FIELDS =
            Set.of("expectedResult", "solution", "testQueries", "correct", "requiredEvidence", "conclusion");

    @Test
    @DisplayName("Das Fallmodell des MCP-Servers hat kein einziges Loesungsfeld")
    void publicModelHasNoSecretFields() {
        List<Class<?>> types = List.of(PublicCase.class, PublicCase.PublicMission.class,
                PublicCase.PublicHint.class, PublicCase.PublicEvidence.class);
        for (Class<?> type : types) {
            for (RecordComponent component : type.getRecordComponents()) {
                assertThat(SECRET_FIELDS).as(type.getSimpleName()).doesNotContain(component.getName());
            }
        }
    }

    @Test
    @DisplayName("Kein Tool liefert Loesungen, offene Beweise oder nicht erhaltene Hinweise - fuer jeden Fall")
    void noToolLeaksSecrets() throws Exception {
        List<String> tools = toolNames();
        List<Path> folders;
        try (Stream<Path> list = Files.list(McpTestDatabases.CASES_DIR)) {
            folders = list.filter(Files::isDirectory).sorted().toList();
        }
        assertThat(folders).isNotEmpty();

        for (Path folder : folders) {
            JsonNode c = new ObjectMapper().readTree(folder.resolve("case.json").toFile());
            String caseId = c.path("id").asText();
            JsonNode missions = c.path("missions");

            // frischer Spieler: kennt keinen Beweis, keinen Hinweis
            long fresh = newPlayer();
            checkAllTools(tools, fresh, caseId, secrets(c, Set.of(), Set.of()));

            // mitten im Fall: Mission 1 geloest, bei Mission 2 alle Stufen samt Loesung angezeigt
            if (missions.size() >= 2) {
                long player = newPlayer();
                String m1 = missions.get(0).path("id").asText();
                String m2 = missions.get(1).path("id").asText();
                startCase(player, caseId, m2);
                mission(player, caseId, m1, true, 1);
                mission(player, caseId, m2, false, 4);
                for (int level = 1; level <= 5; level++) {
                    hint(player, caseId, m2, level);
                }
                String foundEvidence = missions.get(0).path("evidenceOnSuccess").asText(null);
                Set<String> found = foundEvidence == null ? Set.of() : Set.of(foundEvidence);
                checkAllTools(tools, player, caseId, secrets(c, found, Set.of(m2)));
            }
        }
    }

    @Test
    @DisplayName("Spieler- und Fallangaben in den Argumenten werden ignoriert")
    void argumentsCannotSwitchPlayerOrCase() throws Exception {
        long anna = newPlayer();
        long bernd = newPlayer();
        sql("INSERT INTO query_log (user_id, case_id, sql_text, success) VALUES (?, 'case-001', 'SELECT annas_geheimnis', true)", anna);

        ObjectNode sneaky = json.createObjectNode();
        sneaky.put("user_id", anna);
        sneaky.put("player", anna);
        sneaky.put("userId", anna);
        sneaky.put("case_id", "case-900");
        sneaky.put("caseId", "case-900");

        JsonNode berndsHistory = tool(bernd, "case-001", "get_query_history", sneaky);
        assertThat(berndsHistory.toString()).doesNotContain("annas_geheimnis");

        JsonNode c = tool(bernd, "case-001", "get_case", sneaky);
        assertThat(c.path("id").asText()).isEqualTo("case-001");
    }

    // ------------------------------------------------------------- Hilfen

    private List<String> toolNames() throws Exception {
        String body = mvc.perform(rpc("tools/list", null)).andReturn().getResponse().getContentAsString();
        List<String> names = new ArrayList<>();
        json.readTree(body).path("result").path("tools").forEach(t -> names.add(t.path("name").asText()));
        assertThat(names).hasSize(8);
        return names;
    }

    private void checkAllTools(List<String> tools, long player, String caseId, List<String> secrets) throws Exception {
        for (String tool : tools) {
            JsonNode response = call(player, caseId, tool, json.createObjectNode().put("limit", 20));
            JsonNode result = response.path("result");
            assertThat(result.path("isError").asBoolean(false)).as(caseId + " / " + tool + ": " + response).isFalse();

            assertThat(fieldNames(result.path("structuredContent")))
                    .as(caseId + " / " + tool).doesNotContainAnyElementsOf(SECRET_FIELDS);
            String text = response.toString();
            for (String secret : secrets) {
                assertThat(text).as(caseId + " / " + tool + " verraet: " + secret).doesNotContain(json(secret));
            }
        }
    }

    /** Was dieser Spieler auf keinen Fall sehen darf - als JSON-Text, wie es in der Antwort stuende. */
    private static List<String> secrets(JsonNode c, Set<String> foundEvidence, Set<String> missionsWithAllHints) {
        List<String> secrets = new ArrayList<>();
        for (JsonNode m : c.path("missions")) {
            addText(secrets, m.path("solution"));
            m.path("testQueries").path("correct").forEach(q -> addText(secrets, q));
            m.path("testQueries").path("wrong").forEach(q -> addText(secrets, q));
            if (!missionsWithAllHints.contains(m.path("id").asText())) {
                m.path("hints").forEach(h -> addText(secrets, h.path("text")));
            }
        }
        for (JsonNode e : c.path("evidence")) {
            if (!foundEvidence.contains(e.path("id").asText())) {
                addText(secrets, e.path("text"));
            }
        }
        return secrets;
    }

    private static void addText(List<String> secrets, JsonNode value) {
        if (value.isTextual() && !value.asText().isBlank()) {
            secrets.add(value.asText());
        }
    }

    /** Ein Text so, wie er in einer JSON-Antwort steht (Anfuehrungszeichen escaped, ohne die aeusseren). */
    private String json(String value) throws Exception {
        String quoted = json.writeValueAsString(value);
        return quoted.substring(1, quoted.length() - 1);
    }

    private static Set<String> fieldNames(JsonNode node) {
        Set<String> names = new HashSet<>();
        collect(node, names);
        return names;
    }

    private static void collect(JsonNode node, Set<String> names) {
        if (node.isObject()) {
            Iterator<String> it = node.fieldNames();
            while (it.hasNext()) {
                String name = it.next();
                names.add(name);
                collect(node.get(name), names);
            }
        } else if (node.isArray()) {
            node.forEach(child -> collect(child, names));
        }
    }
}
