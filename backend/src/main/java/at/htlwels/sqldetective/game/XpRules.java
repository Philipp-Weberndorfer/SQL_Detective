package at.htlwels.sqldetective.game;

/**
 * Regeln des Punktesystems (SCRUM-61, F79, F80), festgelegt in
 * docs/sprints/sprint-04-planung.md.
 *
 * Bewusst ohne Datenbank und ohne Spring: Die Regeln lassen sich so ohne
 * Testcontainers pruefen (SCRUM-94).
 */
public final class XpRules {

    /** XP fuer eine Mission, die ohne Hinweis geloest wurde. */
    public static final int BASE_XP = 100;

    /** Einmaliger Bonus fuer die richtige Schlussfolgerung. */
    public static final int CONCLUSION_BONUS = 50;

    private XpRules() {
    }

    /**
     * XP fuer eine geloeste Mission. Fehlversuche und Bearbeitungszeit kosten
     * nichts - laut F80 ist korrektes Lernen wichtiger als Geschwindigkeit.
     *
     * @param maxHintLevel hoechste Hinweisstufe vor dem Loesen (0 = keine)
     */
    public static int missionXp(int maxHintLevel) {
        return BASE_XP;
    }
}
