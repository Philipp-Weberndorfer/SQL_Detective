package at.htlwels.sqldetective.game;

/**
 * Regeln des Punktesystems (SCRUM-61, SCRUM-62, F79-F81), festgelegt in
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

    /**
     * XP je hoechster Hinweisstufe vor dem Loesen (F81): Index 0 = kein Hinweis,
     * 1 Denkanstoss, 2 konkrete Tabelle, 3 SQL-Konzept, 4 Abfragegeruest,
     * 5 Komplettloesung. Stufe 4 = 35 XP ist neu festgelegt, das Konzept kennt
     * nur drei Stufen vor der Komplettloesung.
     */
    private static final int[] XP_BY_HINT_LEVEL = {BASE_XP, 90, 75, 50, 35, 20};

    private XpRules() {
    }

    /**
     * XP fuer eine geloeste Mission. Fehlversuche und Bearbeitungszeit kosten
     * nichts - laut F80 ist korrektes Lernen wichtiger als Geschwindigkeit.
     * Hilfe im Chat mit dem KI-Detektiv zaehlt nicht als Hinweisstufe.
     *
     * @param maxHintLevel hoechste Hinweisstufe vor dem Loesen (0 = keine, 5 = Komplettloesung)
     */
    public static int missionXp(int maxHintLevel) {
        int level = Math.max(0, Math.min(maxHintLevel, XP_BY_HINT_LEVEL.length - 1));
        return XP_BY_HINT_LEVEL[level];
    }
}
