package at.htlwels.sqldetective.game;

/**
 * Regeln des Punktesystems (SCRUM-61, SCRUM-62, SCRUM-75, F79-F81, F83),
 * festgelegt in docs/sprints/sprint-04-planung.md.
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

    /** Alle 150 XP ein Level (SCRUM-75, F83). */
    public static final int XP_PER_LEVEL = 150;

    /** Hoechstes Level - ab 2.850 XP. */
    public static final int MAX_LEVEL = 20;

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

    /** Level = 1 + abgerundet(XP / 150), hoechstens 20 (SCRUM-75). */
    public static int level(int xp) {
        return Math.min(MAX_LEVEL, 1 + Math.max(0, xp) / XP_PER_LEVEL);
    }

    /** Ab so vielen XP gilt das Level. */
    public static int levelStartXp(int level) {
        return (Math.max(1, Math.min(level, MAX_LEVEL)) - 1) * XP_PER_LEVEL;
    }

    /** Ab so vielen XP beginnt das naechste Level; null auf dem hoechsten Level. */
    public static Integer nextLevelXp(int level) {
        return level >= MAX_LEVEL ? null : Math.max(1, level) * XP_PER_LEVEL;
    }

    /**
     * Das neue Level, wenn sich durch die gutgeschriebenen XP das Level geaendert
     * hat - sonst null. Fuer die Meldung "Level 5 erreicht!".
     */
    public static Integer levelUp(int xpBefore, int xpAfter) {
        int after = level(xpAfter);
        return after > level(xpBefore) ? after : null;
    }
}
