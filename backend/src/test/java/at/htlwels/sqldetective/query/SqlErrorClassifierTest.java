package at.htlwels.sqldetective.query;

import at.htlwels.sqldetective.query.QueryLogRepository.ErrorType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** SCRUM-68: Fehlerkategorien fuer Lernauswertung und AI SQL Error Coach (F122). */
class SqlErrorClassifierTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT persons.name FROM persons JOIN access_logs WHERE persons.id = access_logs.person_id",
            "SELECT * FROM persons p JOIN access_logs a WHERE p.id = a.person_id",
            "select * from devices d join persons as p where d.assigned_to = p.id",
            "SELECT * FROM persons p JOIN access_logs a ON a.person_id = p.id JOIN rooms r WHERE r.id = 3",
            "SELECT * FROM persons JOIN access_logs"
    })
    @DisplayName("JOIN ohne ON wird als eigene Kategorie erkannt")
    void joinWithoutOn(String sql) {
        assertThat(SqlErrorClassifier.classify(ErrorType.SQL, "42601", sql)).isEqualTo("JOIN_OHNE_ON");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT * FROM persons p JOIN access_logs a ON a.person_id = p.id WHER p.id = 1",
            "SELECT * FROM persons JOIN access_logs USING (id) WHERE",
            "SELEC * FROM persons"
    })
    @DisplayName("Andere Syntaxfehler bleiben SYNTAX")
    void otherSyntaxErrors(String sql) {
        assertThat(SqlErrorClassifier.classify(ErrorType.SQL, "42601", sql)).isEqualTo("SYNTAX");
    }

    @ParameterizedTest
    @CsvSource({
            "42P01, TABELLE_UNBEKANNT",
            "42703, SPALTE_UNBEKANNT",
            "42702, SPALTE_MEHRDEUTIG",
            "42803, GROUP_BY_FEHLT",
            "42883, FUNKTION_UNBEKANNT",
            "22007, TYP_FEHLER",
            "21000, SUBQUERY_MEHRERE_ZEILEN",
            "99999, SQL_SONSTIGES"
    })
    @DisplayName("SQL-States von PostgreSQL werden zugeordnet")
    void sqlStates(String state, String category) {
        assertThat(SqlErrorClassifier.classify(ErrorType.SQL, state, "SELECT 1")).isEqualTo(category);
    }

    @Test
    @DisplayName("Abgewiesene und abgebrochene Abfragen haben eigene Kategorien, Erfolg keine")
    void otherTypes() {
        assertThat(SqlErrorClassifier.classify(ErrorType.VALIDATION, null, "DROP TABLE x")).isEqualTo("ABGEWIESEN");
        assertThat(SqlErrorClassifier.classify(ErrorType.TIMEOUT, "57014", "SELECT pg_sleep(9)")).isEqualTo("ZEITLIMIT");
        assertThat(SqlErrorClassifier.classify(ErrorType.SQL, null, "SELECT 1")).isEqualTo("SQL_SONSTIGES");
        assertThat(SqlErrorClassifier.classify(null, null, "SELECT 1")).isNull();
    }
}
