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
}
