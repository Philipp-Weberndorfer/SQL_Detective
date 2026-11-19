package at.htlwels.sqldetective.detective;

import at.htlwels.sqldetective.cases.CaseModel.LoadedCase;
import at.htlwels.sqldetective.cases.CaseModel.Mission;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Letzte Sicherung vor der Antwort des KI-Detektivs (SCRUM-73).
 *
 * Die KI sieht die Loesungen nie (Architekturregel 3). Sie koennte eine richtige
 * Abfrage aber selbst aus dem Tabellenaufbau ableiten. Steht in ihrer Antwort
 * eine Referenzloesung oder einer der hinterlegten richtigen Loesungswege des
 * Falls, wird die Antwort durch einen Hinweis ersetzt. Die Loesung verlaesst
 * dabei nie den Server - verglichen wird nur hier.
 */
@Component
public class SolutionGuard {

    private static final Logger log = LoggerFactory.getLogger(SolutionGuard.class);

    static final String REPLACEMENT = "Da hätte ich dir fast die fertige Abfrage verraten – die findest du lieber "
            + "selbst. Sag mir, wo du gerade hängst, oder hol dir unter der Mission den nächsten Hinweis.";

    public String check(String reply, LoadedCase c) {
        String normalizedReply = normalize(reply);
        for (Mission m : c.definition().missions()) {
            for (String sql : solutionsOf(m)) {
                String normalized = normalize(sql);
                if (!normalized.isEmpty() && normalizedReply.contains(normalized)) {
                    log.warn("KI-Antwort im Fall {} enthielt die Loesung von {} - ersetzt", c.id(), m.id());
                    return REPLACEMENT;
                }
            }
        }
        return reply;
    }

    private static List<String> solutionsOf(Mission m) {
        List<String> all = new ArrayList<>();
        all.add(m.solution());
        if (m.testQueries() != null && m.testQueries().correct() != null) {
            all.addAll(m.testQueries().correct());
        }
        return all;
    }

    /** Gross-/Kleinschreibung, Leerraum, Backticks und abschliessende Semikolons spielen keine Rolle. */
    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT)
                .replace("`", "")
                .replaceAll("\\s+", " ")
                .replaceAll("\\s*([,()=<>;])\\s*", "$1")
                .replaceAll(";+$", "")
                .replace(";", "")
                .trim();
    }
}
