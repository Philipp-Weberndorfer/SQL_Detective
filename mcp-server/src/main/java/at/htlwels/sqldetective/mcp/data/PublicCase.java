package at.htlwels.sqldetective.mcp.data;

import java.util.List;
import java.util.Optional;

/**
 * Der Teil von case.json, den der MCP-Server kennen darf (F75, F118, Architekturregel 3).
 *
 * WICHTIG: Hier stehen bewusst KEINE Felder fuer expectedResult, solution,
 * testQueries, conclusion.correct oder requiredEvidence. Jackson ignoriert
 * unbekannte Felder - die Loesungen werden also gar nicht erst eingelesen und
 * koennen ueber kein Tool herausgegeben werden. Wer hier ein Loesungsfeld
 * ergaenzt, bricht den Loesungsschutz (McpSecretsTest schlaegt an).
 *
 * Hinweistexte und Beweistexte sind hier, weil die Tools sie fuer bereits
 * erhaltene Hinweise und gefundene Beweise brauchen. Welche davon ein Spieler
 * sehen darf, entscheiden die Tools anhand seines Fortschritts.
 */
public record PublicCase(
        String id,
        String title,
        int difficulty,
        List<String> focus,
        String briefing,
        String goal,
        List<PublicMission> missions,
        List<PublicEvidence> evidence
) {

    /** case-001 -> 001 */
    public String number() {
        return id.substring("case-".length());
    }

    public Optional<PublicMission> mission(String missionId) {
        return missions.stream().filter(m -> m.id().equals(missionId)).findFirst();
    }

    public int missionNumber(String missionId) {
        for (int i = 0; i < missions.size(); i++) {
            if (missions.get(i).id().equals(missionId)) {
                return i + 1;
            }
        }
        return 0;
    }

    public record PublicMission(
            String id,
            String title,
            String output,
            List<String> learningGoals,
            List<PublicHint> hints,
            String evidenceOnSuccess
    ) {
    }

    public record PublicHint(int level, String text) {
    }

    public record PublicEvidence(String id, String title, String text) {
    }
}
