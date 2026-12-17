package at.htlwels.sqldetective.game;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit-Tests zu den Regeln des Punktesystems (SCRUM-61, SCRUM-62) - ohne Datenbank. */
class XpRulesTest {

    @ParameterizedTest(name = "Hinweisstufe {0} -> {1} XP")
    @CsvSource({
            "0, 100",   // ohne Hinweis
            "1, 90",    // Denkanstoss
            "2, 75",    // konkrete Tabelle
            "3, 50",    // SQL-Konzept
            "4, 35",    // Abfragegeruest
            "5, 20"     // Komplettloesung
    })
    @DisplayName("XP je hoechster Hinweisstufe vor dem Loesen")
    void xpPerHintLevel(int level, int xp) {
        assertThat(XpRules.missionXp(level)).isEqualTo(xp);
    }

    @Test
    @DisplayName("Werte ausserhalb der Stufen werden auf 0 bzw. 5 begrenzt")
    void outOfRangeIsClamped() {
        assertThat(XpRules.missionXp(-1)).isEqualTo(100);
        assertThat(XpRules.missionXp(9)).isEqualTo(20);
    }

    @Test
    @DisplayName("Der Bonus fuer die Schlussfolgerung betraegt 50 XP")
    void conclusionBonus() {
        assertThat(XpRules.CONCLUSION_BONUS).isEqualTo(50);
    }

    // ------------------------------------------------------------ SCRUM-75

    @ParameterizedTest(name = "{0} XP -> Level {1}")
    @CsvSource({
            "0, 1",
            "149, 1",
            "150, 2",
            "599, 4",
            "600, 5",
            "1349, 9",
            "1350, 10",
            "2849, 19",
            "2850, 20",
            "99999, 20",
            "-5, 1"
    })
    @DisplayName("Level = 1 + abgerundet(XP / 150), hoechstens 20")
    void levelFromXp(int xp, int level) {
        assertThat(XpRules.level(xp)).isEqualTo(level);
    }

    @Test
    @DisplayName("Grenzen des aktuellen und des naechsten Levels")
    void levelBounds() {
        assertThat(XpRules.levelStartXp(1)).isZero();
        assertThat(XpRules.nextLevelXp(1)).isEqualTo(150);
        assertThat(XpRules.levelStartXp(5)).isEqualTo(600);
        assertThat(XpRules.nextLevelXp(5)).isEqualTo(750);
        assertThat(XpRules.levelStartXp(20)).isEqualTo(2850);
        assertThat(XpRules.nextLevelXp(20)).isNull();
    }

    @Test
    @DisplayName("Ein Levelaufstieg wird nur gemeldet, wenn sich das Level aendert")
    void levelUp() {
        assertThat(XpRules.levelUp(100, 200)).isEqualTo(2);
        assertThat(XpRules.levelUp(0, 100)).isNull();
        assertThat(XpRules.levelUp(2800, 2900)).isEqualTo(20);
        assertThat(XpRules.levelUp(2900, 3000)).isNull();
    }
}
