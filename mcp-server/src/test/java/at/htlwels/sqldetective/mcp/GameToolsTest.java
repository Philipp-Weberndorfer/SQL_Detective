package at.htlwels.sqldetective.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SCRUM-72: Jedes Lese-Tool an Fall 001 - mit einem zweiten Spieler, der nichts
 * vom ersten sehen darf.
 */
class GameToolsTest extends McpTestBase {

    private static final String CASE = "case-001";

    private static JsonNode caseJson;

    @BeforeAll
    static void readCase() throws Exception {
        caseJson = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(McpTestDatabases.CASES_DIR.resolve(CASE).resolve("case.json").toFile());
    }

    private static JsonNode missionJson(String id) {
        for (JsonNode m : caseJson.path("missions")) {
            if (m.path("id").asText().equals(id)) {
                return m;
            }
        }
        throw new IllegalArgumentException(id);
    }

    private static String hintText(String missionId, int level) {
        for (JsonNode h : missionJson(missionId).path("hints")) {
            if (h.path("level").asInt() == level) {
                return h.path("text").asText();
            }
        }
        throw new IllegalArgumentException(missionId + "/" + level);
    }

    private static String evidenceText(String id) {
        for (JsonNode e : caseJson.path("evidence")) {
            if (e.path("id").asText().equals(id)) {
                return e.path("text").asText();
            }
        }
        throw new IllegalArgumentException(id);
    }

    @Test
    @DisplayName("get_case: Titel, Briefing und Ziel aus case.json")
    void getCase() throws Exception {
        JsonNode c = tool(newPlayer(), CASE, "get_case");
        assertThat(c.path("title").asText()).isEqualTo(caseJson.path("title").asText());
        assertThat(c.path("goal").asText()).isEqualTo(caseJson.path("goal").asText());
        assertThat(c.path("briefing").asText()).isEqualTo(caseJson.path("briefing").asText());
        assertThat(c.path("number").asText()).isEqualTo("001");
        assertThat(c.path("missionCount").asInt()).isEqualTo(5);
    }

    @Test
    @DisplayName("get_current_mission: vor dem Start Mission 1, danach die offene mit Fehlversuchen und Hinweisen")
    void getCurrentMission() throws Exception {
        long fresh = newPlayer();
        JsonNode before = tool(fresh, CASE, "get_current_mission");
        assertThat(before.path("caseStatus").asText()).isEqualTo("AVAILABLE");
        assertThat(before.path("currentMission").path("id").asText()).isEqualTo("m1");

        long player = newPlayer();
        startCase(player, CASE, "m2");
        mission(player, CASE, "m1", true, 1);
        mission(player, CASE, "m2", false, 2);
        hint(player, CASE, "m2", 1);
        hint(player, CASE, "m2", 2);

        JsonNode now = tool(player, CASE, "get_current_mission");
        assertThat(now.path("caseStatus").asText()).isEqualTo("IN_PROGRESS");
        assertThat(now.path("missionsSolved").asInt()).isEqualTo(1);
        JsonNode m = now.path("currentMission");
        assertThat(m.path("id").asText()).isEqualTo("m2");
        assertThat(m.path("number").asInt()).isEqualTo(2);
        assertThat(m.path("title").asText()).isEqualTo(missionJson("m2").path("title").asText());
        assertThat(m.path("output").asText()).isEqualTo(missionJson("m2").path("output").asText());
        assertThat(m.path("failedAttempts").asInt()).isEqualTo(2);
        assertThat(m.path("hintLevelsReceived").asInt()).isEqualTo(2);

        // der frische Spieler ist davon nicht betroffen
        assertThat(tool(fresh, CASE, "get_current_mission").path("currentMission").path("id").asText()).isEqualTo("m1");
    }

    @Test
    @DisplayName("get_case_schema: Tabellen mit Typen, Schluesseln und Zeilenanzahl")
    void getCaseSchema() throws Exception {
        JsonNode tables = tool(newPlayer(), CASE, "get_case_schema").path("tables");
        List<String> names = new ArrayList<>();
        JsonNode devices = null;
        for (JsonNode t : tables) {
            names.add(t.path("name").asText());
            if (t.path("name").asText().equals("devices")) {
                devices = t;
            }
        }
        assertThat(names).contains("persons", "devices", "access_logs", "wifi_connections");
        assertThat(devices).isNotNull();
        JsonNode assignedTo = null;
        for (JsonNode col : devices.path("columns")) {
            if (col.path("name").asText().equals("assigned_to")) {
                assignedTo = col;
            }
        }
        assertThat(assignedTo).isNotNull();
        assertThat(assignedTo.path("references").path("table").asText()).isEqualTo("persons");
        assertThat(assignedTo.path("references").path("column").asText()).isEqualTo("id");
        assertThat(devices.path("rowCount").asLong()).isPositive();
    }

    @Test
    @DisplayName("get_discovered_evidence: nur gefundene und gesicherte Beweise mit Text")
    void getDiscoveredEvidence() throws Exception {
        long player = newPlayer();
        startCase(player, CASE, "m3");
        mission(player, CASE, "m1", true, 1);
        mission(player, CASE, "m2", true, 1);
        sql("INSERT INTO discovered_evidence (user_id, case_id, evidence_id) VALUES (?, ?, 'e1')", player, CASE);

        JsonNode evidence = tool(player, CASE, "get_discovered_evidence");
        assertThat(evidence.path("found")).hasSize(2);
        assertThat(evidence.path("secured").asInt()).isEqualTo(1);
        assertThat(evidence.path("total").asInt()).isEqualTo(caseJson.path("evidence").size());
        assertThat(evidence.path("notYetFound").asInt()).isEqualTo(caseJson.path("evidence").size() - 2);

        String text = evidence.toString();
        assertThat(text).contains(evidenceText("e1")).contains(evidenceText("e2"));
        assertThat(text).doesNotContain(evidenceText("e3")).doesNotContain(evidenceText("e5"));

        assertThat(tool(newPlayer(), CASE, "get_discovered_evidence").path("found")).isEmpty();
    }

    @Test
    @DisplayName("get_query_history: eigene Abfragen in diesem Fall, neueste zuerst, mit Limit")
    void getQueryHistory() throws Exception {
        long anna = newPlayer();
        long bernd = newPlayer();
        String insert = "INSERT INTO query_log (user_id, case_id, mission_id, sql_text, success, error_type, "
                + "error_message, row_count, result_columns, executed_at) VALUES (?, ?, 'm1', ?, ?, ?, ?, ?, ?::jsonb, ?::timestamp)";
        sql(insert, anna, CASE, "SELECT * FROM devices", true, null, null, 40, "[\"id\",\"inventory_no\"]", "2026-11-19 10:00:00");
        sql(insert, anna, CASE, "SELECT nope FROM persons", false, "SQL", "column \"nope\" does not exist", null, null, "2026-11-19 10:01:00");
        sql(insert, anna, CASE, "SELECT first_name FROM persons", true, null, null, 32, "[\"first_name\"]", "2026-11-19 10:02:00");
        sql(insert, anna, "case-900", "SELECT * FROM suspects", true, null, null, 3, "[\"name\"]", "2026-11-19 10:03:00");
        sql(insert, bernd, CASE, "SELECT * FROM rooms", true, null, null, 5, "[\"id\"]", "2026-11-19 10:04:00");

        JsonNode queries = tool(anna, CASE, "get_query_history").path("queries");
        assertThat(queries).hasSize(3);
        assertThat(queries.get(0).path("sql").asText()).isEqualTo("SELECT first_name FROM persons");
        assertThat(queries.get(1).path("errorType").asText()).isEqualTo("SQL");
        assertThat(queries.get(1).path("errorMessage").asText()).contains("nope");
        assertThat(queries.get(2).path("columns")).hasSize(2);
        assertThat(queries.get(0).path("missionNumber").asInt()).isEqualTo(1);
        assertThat(queries.toString()).doesNotContain("rooms").doesNotContain("suspects");

        JsonNode limited = tool(anna, CASE, "get_query_history",
                json.createObjectNode().put("limit", 2)).path("queries");
        assertThat(limited).hasSize(2);

        assertThat(tool(bernd, CASE, "get_query_history").path("queries")).hasSize(1);
    }

    @Test
    @DisplayName("get_previous_hints: nur erhaltene Stufen 1 bis 4 der offenen Mission, nie die Loesung")
    void getPreviousHints() throws Exception {
        long player = newPlayer();
        startCase(player, CASE, "m1");
        hint(player, CASE, "m1", 1);
        hint(player, CASE, "m1", 2);

        JsonNode hints = tool(player, CASE, "get_previous_hints");
        assertThat(hints.path("missionId").asText()).isEqualTo("m1");
        assertThat(hints.path("hints")).hasSize(2);
        assertThat(hints.path("hints").get(0).path("text").asText()).isEqualTo(hintText("m1", 1));
        assertThat(hints.path("hints").get(1).path("name").asText()).isEqualTo("Konkrete Tabelle");
        assertThat(hints.toString()).doesNotContain(hintText("m1", 3)).doesNotContain(hintText("m1", 4));
        assertThat(hints.path("solutionShown").asBoolean()).isFalse();

        hint(player, CASE, "m1", 3);
        hint(player, CASE, "m1", 4);
        hint(player, CASE, "m1", 5);
        JsonNode all = tool(player, CASE, "get_previous_hints");
        assertThat(all.path("hints")).hasSize(4);
        assertThat(all.path("solutionShown").asBoolean()).isTrue();
        assertThat(all.toString()).doesNotContain(missionJson("m1").path("solution").asText());

        assertThat(tool(newPlayer(), CASE, "get_previous_hints").path("hints")).isEmpty();
    }

    @Test
    @DisplayName("get_player_progress: Stand im Fall und Zahl der Faelle des eigenen Spielers")
    void getPlayerProgress() throws Exception {
        long player = newPlayer();
        startCase(player, CASE, "m2");
        mission(player, CASE, "m1", true, 1);
        sql("INSERT INTO case_progress (user_id, case_id, status, current_mission) VALUES (?, 'case-900', 'SOLVED', NULL)", player);

        JsonNode progress = tool(player, CASE, "get_player_progress");
        assertThat(progress.path("currentCase").path("status").asText()).isEqualTo("IN_PROGRESS");
        assertThat(progress.path("currentCase").path("missionsSolved").asInt()).isEqualTo(1);
        assertThat(progress.path("casesSolved").asLong()).isEqualTo(1);
        assertThat(progress.path("casesInProgress").asLong()).isEqualTo(1);

        JsonNode fresh = tool(newPlayer(), CASE, "get_player_progress");
        assertThat(fresh.path("casesSolved").asLong()).isZero();
        assertThat(fresh.path("currentCase").path("status").asText()).isEqualTo("AVAILABLE");
    }

    @Test
    @DisplayName("get_player_skills: leer ohne Auswertung, sonst je Thema")
    void getPlayerSkills() throws Exception {
        long player = newPlayer();
        assertThat(tool(player, CASE, "get_player_skills").path("skills")).isEmpty();

        sql("INSERT INTO skill_progress (user_id, skill, successes, attempts) VALUES (?, 'JOIN', 3, 5)", player);
        JsonNode skills = tool(player, CASE, "get_player_skills").path("skills");
        assertThat(skills).hasSize(1);
        assertThat(skills.get(0).path("skill").asText()).isEqualTo("JOIN");
        assertThat(skills.get(0).path("attempts").asInt()).isEqualTo(5);

        assertThat(tool(newPlayer(), CASE, "get_player_skills").path("skills")).isEmpty();
    }
}
