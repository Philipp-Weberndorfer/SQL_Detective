package at.htlwels.sqldetective.game;

import at.htlwels.sqldetective.game.CaseDtos.EvidenceView;

/**
 * Ergebnis der automatischen Missionspruefung einer Abfrage (F44).
 *
 * Bei einer falschen Abfrage steht hier nur, dass die Mission noch offen ist -
 * weder erwartete Werte noch die Referenzloesung.
 *
 * @param nextMissionId die jetzt offene Mission, null wenn alle geloest sind
 * @param evidence      das Beweisstueck, das die geloeste Mission freischaltet (F39), sonst null
 * @param xpEarned      XP fuer diese Abfrage - nur beim ersten Loesen einer Mission, sonst 0 (SCRUM-61)
 * @param newLevel      das neue Level, wenn der Spieler damit aufgestiegen ist, sonst null (SCRUM-75)
 */
public record MissionOutcome(
        String missionId,
        boolean solved,
        String nextMissionId,
        boolean allSolved,
        EvidenceView evidence,
        int xpEarned,
        Integer newLevel
) {

    static MissionOutcome stillOpen(String missionId) {
        return new MissionOutcome(missionId, false, null, false, null, 0, null);
    }
}
