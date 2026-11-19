package at.htlwels.sqldetective.mcp.tools;

import at.htlwels.sqldetective.mcp.data.CaseCatalog;
import at.htlwels.sqldetective.mcp.data.PlayerData;
import at.htlwels.sqldetective.mcp.data.PlayerData.CaseRow;
import at.htlwels.sqldetective.mcp.data.PlayerData.MissionRow;
import at.htlwels.sqldetective.mcp.data.PlayerData.QueryRow;
import at.htlwels.sqldetective.mcp.data.PublicCase;
import at.htlwels.sqldetective.mcp.data.PublicCase.PublicEvidence;
import at.htlwels.sqldetective.mcp.data.PublicCase.PublicHint;
import at.htlwels.sqldetective.mcp.data.PublicCase.PublicMission;
import at.htlwels.sqldetective.mcp.data.SchemaReader;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Die Lese-Tools des KI-Detektivs (SCRUM-72, F69-F73).
 *
 * Grundsaetze:
 *   - Jedes Tool liefert nur Daten des Spielers und Falls aus dem PlayerContext.
 *   - Nichts hier kennt Loesungen, erwartete Ergebnisse oder Testabfragen
 *     (PublicCase hat diese Felder nicht).
 *   - Beweistexte nur fuer gefundene Beweise, Hinweistexte nur fuer bereits
 *     erhaltene Stufen 1 bis 4. Die Komplettloesung (Stufe 5) nie.
 *
 * Die Beschreibungen richten sich an die KI und sagen ihr, wofuer ein Tool gut ist.
 */
@Component
public class GameTools {

    private static final Map<Integer, String> HINT_NAMES = Map.of(
            1, "Denkanstoß", 2, "Konkrete Tabelle", 3, "SQL-Konzept", 4, "Abfragegerüst");

    static final int DEFAULT_HISTORY = 10;
    static final int MAX_HISTORY = 20;

    private final CaseCatalog cases;
    private final PlayerData players;
    private final SchemaReader schemas;
    private final ObjectMapper json;
    private final Map<String, ToolDefinition> tools = new LinkedHashMap<>();

    public GameTools(CaseCatalog cases, PlayerData players, SchemaReader schemas, ObjectMapper json) {
        this.cases = cases;
        this.players = players;
        this.schemas = schemas;
        this.json = json;

        add("get_case",
                "Titel, Schwierigkeit, Ausgangslage (Briefing) und Ermittlungsziel des Falls, den der Spieler "
                        + "gerade bearbeitet. Enthält keine Lösungen.",
                noParameters(), (args, ctx) -> getCase(ctx));
        add("get_current_mission",
                "Die Mission, an der der Spieler gerade arbeitet: Frage, gesuchte Ausgabe, Lernziele, Zahl der "
                        + "Fehlversuche und wie viele Hinweisstufen er schon hat. Enthält weder die Lösung noch das "
                        + "erwartete Ergebnis.",
                noParameters(), (args, ctx) -> getCurrentMission(ctx));
        add("get_case_schema",
                "Aufbau der Tabellen des Falls: Spalten mit Datentyp, Primärschlüssel, Pflichtfelder und "
                        + "Fremdschlüssel, dazu die Zeilenanzahl. Dasselbe, was der Spieler im Database Explorer sieht.",
                noParameters(), (args, ctx) -> new CaseSchema(schemas.tables(caseOf(ctx).id())));
        add("get_discovered_evidence",
                "Beweise, die der Spieler in diesem Fall schon gefunden oder gesichert hat, mit Text. Noch nicht "
                        + "gefundene Beweise erscheinen nur als Anzahl.",
                noParameters(), (args, ctx) -> getDiscoveredEvidence(ctx));
        add("get_query_history",
                "Die letzten SQL-Abfragen des Spielers in diesem Fall, neueste zuerst: SQL-Text, Erfolg, "
                        + "Fehlerart und -meldung, Zeilenanzahl und Spalten des Ergebnisses (nie die Zeilen selbst).",
                historyParameters(), this::getQueryHistory);
        add("get_previous_hints",
                "Die Hinweisstufen, die der Spieler zur aktuellen Mission schon erhalten hat (1 Denkanstoß, "
                        + "2 konkrete Tabelle, 3 SQL-Konzept, 4 Abfragegerüst). Gib keine Hilfe, die über die "
                        + "nächste Stufe hinausgeht.",
                noParameters(), (args, ctx) -> getPreviousHints(ctx));
        add("get_player_progress",
                "Fortschritt des Spielers: Stand im aktuellen Fall (Missionen, Beweise) und wie viele Fälle er "
                        + "begonnen oder gelöst hat.",
                noParameters(), (args, ctx) -> getPlayerProgress(ctx));
        add("get_player_skills",
                "SQL-Kenntnisse des Spielers je Thema (z. B. JOIN, GROUP BY) als Erfolge und Versuche. "
                        + "Ist die Liste leer, gibt es noch keine Auswertung.",
                noParameters(), (args, ctx) -> getPlayerSkills(ctx));
    }

    public List<ToolDefinition> definitions() {
        return List.copyOf(tools.values());
    }

    public Optional<ToolDefinition> find(String name) {
        return Optional.ofNullable(tools.get(name));
    }

    public boolean knowsCase(String caseId) {
        return cases.find(caseId).isPresent();
    }

    // ------------------------------------------------------------- Tools

    record CaseInfo(String id, String number, String title, int difficulty, List<String> focus,
                    String briefing, String goal, int missionCount) {
    }

    private CaseInfo getCase(PlayerContext ctx) {
        PublicCase c = caseOf(ctx);
        return new CaseInfo(c.id(), c.number(), c.title(), c.difficulty(), c.focus(), c.briefing(), c.goal(),
                c.missions().size());
    }

    record CaseSchema(List<SchemaReader.Table> tables) {
    }

    record MissionInfo(String id, int number, String title, String output, List<String> learningGoals,
                       int failedAttempts, int hintLevelsReceived) {
    }

    record CurrentMission(String caseStatus, int missionsSolved, int missionsTotal, MissionInfo currentMission,
                          String note) {
    }

    private CurrentMission getCurrentMission(PlayerContext ctx) {
        PublicCase c = caseOf(ctx);
        Progress p = progress(ctx, c);
        if (p.current() == null) {
            return new CurrentMission(p.status(), p.solved().size(), c.missions().size(), null,
                    "Alle Missionen dieses Falls sind gelöst. Jetzt fehlt nur noch die Schlussfolgerung.");
        }
        PublicMission m = p.current();
        List<Integer> levels = players.hintLevels(ctx.userId(), c.id(), m.id());
        int received = (int) levels.stream().filter(l -> l >= 1 && l <= 4).count();
        return new CurrentMission(p.status(), p.solved().size(), c.missions().size(),
                new MissionInfo(m.id(), c.missionNumber(m.id()), m.title(), m.output(), m.learningGoals(),
                        p.failedAttempts(m.id()), received),
                null);
    }

    record FoundEvidence(String id, String title, String text, boolean secured) {
    }

    record EvidenceInfo(List<FoundEvidence> found, int secured, int notYetFound, int total) {
    }

    private EvidenceInfo getDiscoveredEvidence(PlayerContext ctx) {
        PublicCase c = caseOf(ctx);
        Progress p = progress(ctx, c);
        Set<String> secured = players.securedEvidence(ctx.userId(), c.id());
        Set<String> found = c.missions().stream()
                .filter(m -> m.evidenceOnSuccess() != null && p.solved().contains(m.id()))
                .map(PublicMission::evidenceOnSuccess)
                .collect(Collectors.toSet());

        List<PublicEvidence> all = c.evidence() == null ? List.of() : c.evidence();
        List<FoundEvidence> visible = all.stream()
                .filter(e -> found.contains(e.id()) || secured.contains(e.id()))
                .map(e -> new FoundEvidence(e.id(), e.title(), e.text(), secured.contains(e.id())))
                .toList();
        return new EvidenceInfo(visible, (int) visible.stream().filter(FoundEvidence::secured).count(),
                all.size() - visible.size(), all.size());
    }

    record QueryInfo(LocalDateTime executedAt, Integer missionNumber, String sql, boolean success,
                     String errorType, String errorMessage, Integer rowCount, List<String> columns) {
    }

    record QueryHistory(List<QueryInfo> queries) {
    }

    private QueryHistory getQueryHistory(JsonNode args, PlayerContext ctx) {
        PublicCase c = caseOf(ctx);
        int limit = DEFAULT_HISTORY;
        JsonNode value = args == null ? null : args.get("limit");
        if (value != null && !value.isNull()) {
            limit = value.asInt(DEFAULT_HISTORY);
        }
        limit = Math.max(1, Math.min(MAX_HISTORY, limit));

        List<QueryRow> rows = players.queries(ctx.userId(), c.id(), limit);
        return new QueryHistory(rows.stream()
                .map(r -> new QueryInfo(r.executedAt(),
                        r.missionId() == null ? null : c.missionNumber(r.missionId()),
                        r.sql(), r.success(), r.errorType(), r.errorMessage(), r.rowCount(), r.columns()))
                .toList());
    }

    record HintInfo(int level, String name, String text) {
    }

    record PreviousHints(String missionId, Integer missionNumber, List<HintInfo> hints, int totalLevels,
                         boolean solutionShown) {
    }

    private PreviousHints getPreviousHints(PlayerContext ctx) {
        PublicCase c = caseOf(ctx);
        Progress p = progress(ctx, c);
        if (p.current() == null) {
            return new PreviousHints(null, null, List.of(), 0, false);
        }
        PublicMission m = p.current();
        List<Integer> levels = players.hintLevels(ctx.userId(), c.id(), m.id());
        List<PublicHint> available = m.hints() == null ? List.of() : m.hints();
        List<HintInfo> given = available.stream()
                .filter(h -> h.level() >= 1 && h.level() <= 4 && levels.contains(h.level()))
                .sorted(Comparator.comparingInt(PublicHint::level))
                .map(h -> new HintInfo(h.level(), HINT_NAMES.get(h.level()), h.text()))
                .toList();
        return new PreviousHints(m.id(), c.missionNumber(m.id()), given, available.size(), levels.contains(5));
    }

    record CaseProgressInfo(String caseId, String status, int missionsSolved, int missionsTotal,
                            int evidenceSecured, int evidenceTotal) {
    }

    record PlayerProgress(CaseProgressInfo currentCase, long casesSolved, long casesInProgress, int casesTotal) {
    }

    private PlayerProgress getPlayerProgress(PlayerContext ctx) {
        PublicCase c = caseOf(ctx);
        Progress p = progress(ctx, c);
        int evidenceTotal = c.evidence() == null ? 0 : c.evidence().size();
        List<CaseRow> all = players.allCases(ctx.userId());
        return new PlayerProgress(
                new CaseProgressInfo(c.id(), p.status(), p.solved().size(), c.missions().size(),
                        players.securedEvidence(ctx.userId(), c.id()).size(), evidenceTotal),
                all.stream().filter(r -> "SOLVED".equals(r.status())).count(),
                all.stream().filter(r -> "IN_PROGRESS".equals(r.status())).count(),
                cases.all().size());
    }

    record SkillInfo(String skill, int successes, int attempts) {
    }

    record Skills(List<SkillInfo> skills) {
    }

    private Skills getPlayerSkills(PlayerContext ctx) {
        return new Skills(players.skills(ctx.userId()).stream()
                .map(s -> new SkillInfo(s.skill(), s.successes(), s.attempts()))
                .toList());
    }

    // ----------------------------------------------------------- Hilfen

    /** Fortschritt im Fall - dieselben Regeln wie im Backend (ProgressService). */
    private record Progress(String status, PublicMission current, Set<String> solved, List<MissionRow> rows) {

        int failedAttempts(String missionId) {
            return rows.stream()
                    .filter(r -> r.missionId().equals(missionId) && !r.solved())
                    .mapToInt(MissionRow::attempts)
                    .findFirst()
                    .orElse(0);
        }
    }

    private Progress progress(PlayerContext ctx, PublicCase c) {
        Optional<CaseRow> row = players.caseProgress(ctx.userId(), c.id());
        List<MissionRow> missions = players.missions(ctx.userId(), c.id());
        Set<String> solved = missions.stream().filter(MissionRow::solved).map(MissionRow::missionId)
                .collect(Collectors.toSet());
        if (row.isEmpty()) {
            // noch nicht begonnen: die erste Mission ist die offene
            return new Progress("AVAILABLE", c.missions().get(0), solved, missions);
        }
        String status = row.get().status();
        PublicMission current = "SOLVED".equals(status) || row.get().currentMission() == null
                ? null
                : c.mission(row.get().currentMission()).orElse(null);
        return new Progress(status, current, solved, missions);
    }

    private PublicCase caseOf(PlayerContext ctx) {
        return cases.find(ctx.caseId())
                .orElseThrow(() -> new ToolException("Den Fall " + ctx.caseId() + " gibt es nicht."));
    }

    private void add(String name, String description, ObjectNode schema, ToolDefinition.Handler handler) {
        tools.put(name, new ToolDefinition(name, description, schema, handler));
    }

    private ObjectNode noParameters() {
        ObjectNode schema = json.createObjectNode();
        schema.put("type", "object");
        schema.putObject("properties");
        schema.put("additionalProperties", false);
        return schema;
    }

    private ObjectNode historyParameters() {
        ObjectNode schema = noParameters();
        ObjectNode limit = ((ObjectNode) schema.get("properties")).putObject("limit");
        limit.put("type", "integer");
        limit.put("minimum", 1);
        limit.put("maximum", MAX_HISTORY);
        limit.put("description", "Wie viele Abfragen, höchstens " + MAX_HISTORY + ". Ohne Angabe "
                + DEFAULT_HISTORY + ".");
        return schema;
    }
}
