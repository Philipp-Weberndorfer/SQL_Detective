package at.htlwels.sqldetective.detective;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** SCRUM-73: Die Vereinheitlichung, mit der SolutionGuard Loesungen in KI-Antworten erkennt. */
class SolutionGuardTest {

    @Test
    @DisplayName("Schreibweise, Leerraum, Backticks und Semikolon spielen keine Rolle")
    void normalizesFormatting() {
        String solution = "SELECT p.first_name, p.last_name FROM devices d JOIN persons p ON p.id = d.assigned_to";
        String reply = "Versuch:\n`select p.first_name ,p.last_name\n  from devices d join persons p on p.id=d.assigned_to;`";

        assertThat(SolutionGuard.normalize(reply)).contains(SolutionGuard.normalize(solution));
    }

    @Test
    @DisplayName("Ein Geruest mit Luecken ist keine Loesung")
    void skeletonIsNotASolution() {
        String solution = "SELECT p.first_name FROM devices d JOIN persons p ON p.id = d.assigned_to";
        String skeleton = "SELECT ... FROM devices d JOIN persons p ON ...";

        assertThat(SolutionGuard.normalize(skeleton)).doesNotContain(SolutionGuard.normalize(solution));
    }
}
