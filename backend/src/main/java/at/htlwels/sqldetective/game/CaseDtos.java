package at.htlwels.sqldetective.game;

import java.util.List;

/**
 * Oeffentliche Sicht auf die Faelle. Hier stehen bewusst KEINE Loesungsfelder
 * (expectedResult, solution, testQueries, conclusion.correct, requiredEvidence)
 * - nur diese Records gehen an das Frontend (F75, F118).
 */
public final class CaseDtos {

    private CaseDtos() {
    }

    /** Eine Zeile der Falluebersicht (F09) mit dem Status des Spielers (F11). */
    public record CaseSummary(
            String id,
            String number,          // "001" - fuer die Anzeige als #001
            String title,
            int difficulty,
            List<String> focus,
            CaseStatus status
    ) {
    }

    /** Eine Tabelle des Falls im Database Explorer (F20). */
    public record TableSummary(String name, long rowCount) {
    }

    /** Aufbau einer Tabelle (F21) mit Fremdschluesseln (F22). */
    public record TableDetail(String name, long rowCount, List<Column> columns) {
    }

    /** @param references Zieltabelle und -spalte eines Fremdschluessels, sonst null */
    public record Column(String name, String type, boolean primaryKey, boolean notNull, Reference references) {
    }

    public record Reference(String table, String column) {
    }

    /** Ein Fall mit dem Fortschritt des angemeldeten Spielers. */
    public record CaseDetail(
            String id,
            String number,
            String title,
            int difficulty,
            String briefing,            // Ausgangslage (F12)
            String goal,                // Ermittlungsziel (F13)
            CaseStatus status,
            String currentMissionId,
            List<String> solvedMissionIds,
            List<MissionView> missions
    ) {
    }

    /** Zustand eines Beweisstuecks fuer den Spieler. */
    public enum EvidenceState {
        SECURED,    // gesichert
        FOUND,      // Mission geloest, noch nicht gesichert
        OPEN        // noch nicht gefunden - nur der Titel geht raus, nie der Text
    }

    /** Ein Beweisstueck; text ist null, solange es nicht gefunden wurde. */
    public record EvidenceView(String id, String title, String text, EvidenceState state) {
    }

    /** Das Evidence Board (F41): alle Beweise des Falls und wie viele gesichert sind. */
    public record EvidenceBoard(List<EvidenceView> items, long secured, int total) {
    }

    /** Das Finale eines Falls - ohne richtige Antwort und ohne geforderte Beweise. */
    public record ConclusionView(String question, List<String> options, int maxEvidence, boolean solved) {
    }

    /** Was der Spieler vorlegt: eine Antwort und die Beweise, die sie belegen. */
    public record ConclusionRequest(
            @jakarta.validation.constraints.NotBlank(message = "Bitte waehle eine Antwort.")
            String answer,

            @jakarta.validation.constraints.NotNull(message = "Bitte waehle die Beweise aus.")
            List<String> evidenceIds
    ) {
    }

    /**
     * Ergebnis der Beweisfuehrung; bei einem Fehlversuch ohne Hinweis auf die richtige Antwort.
     *
     * @param xpEarned Bonus fuer die richtige Schlussfolgerung - nur beim ersten Loesen, sonst 0 (SCRUM-61)
     * @param newLevel das neue Level, wenn der Bonus zu einem Aufstieg gefuehrt hat, sonst null (SCRUM-75)
     */
    public record ConclusionResult(
            boolean solved,
            String message,
            int missionsSolved,
            int missionsTotal,
            long evidenceSecured,
            int evidenceTotal,
            int xpEarned,
            Integer newLevel
    ) {
    }

    /** Eine Mission mit Nummer, Frage und Zustand fuer den Spieler (F14, F43) - ohne Loesung. */
    public record MissionView(String id, int number, String title, String output, ProgressService.MissionState state) {
    }

    /** Eine erhaltene Hinweisstufe (F58-F61). */
    public record HintView(int level, String text) {
    }

    /**
     * Hinweise zur offenen Mission (SCRUM-67).
     *
     * @param missionId        offene Mission, null wenn keine offen ist
     * @param hints            bereits erhaltene Stufen, aufsteigend
     * @param totalLevels      wie viele Stufen die Mission hat (meist 4)
     * @param nextLevel        die naechste anforderbare Stufe, null wenn alle erhalten sind
     * @param failedAttempts   Fehlversuche bei dieser Mission
     * @param solutionAvailable true, wenn die Komplettloesung jetzt angefordert werden darf (F62)
     * @param revealedSolution die Komplettloesung - nur, wenn der Spieler sie schon angefordert hat
     * @param xpNow            so viele XP bringt die Mission mit den bisherigen Hinweisen noch (SCRUM-62)
     * @param xpAfterNext      so viele XP nach dem naechsten Hinweis, null wenn es keinen mehr gibt
     * @param xpWithSolution   so viele XP nach der Komplettloesung
     */
    public record HintState(
            String missionId,
            Integer missionNumber,
            List<HintView> hints,
            int totalLevels,
            Integer nextLevel,
            int failedAttempts,
            int requiredFailedAttempts,
            boolean solutionAvailable,
            String revealedSolution,
            int xpNow,
            Integer xpAfterNext,
            int xpWithSolution
    ) {
    }

    /** Die Komplettloesung gibt es nur nach ausdruecklicher Bestaetigung (F62). */
    public record SolutionRequest(
            @jakarta.validation.constraints.AssertTrue(message = "Bitte bestätige, dass du die Lösung sehen willst.")
            boolean confirmed
    ) {
    }
}
