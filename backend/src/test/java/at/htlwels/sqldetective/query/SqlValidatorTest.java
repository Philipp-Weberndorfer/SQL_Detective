package at.htlwels.sqldetective.query;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests zu SCRUM-28 (F31, F32, F111, F126).
 *
 * Das Konzept verlangt ausdruecklich, dass DROP TABLE persons; und
 * DELETE FROM persons; zuverlaessig verhindert werden - diese beiden Faelle
 * stehen deshalb unten als eigener, benannter Test.
 */
class SqlValidatorTest {

    private final SqlValidator validator = new SqlValidator();

    // ------------------------------------------------------------- erlaubt

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT * FROM persons",
            "select * from persons",
            "SELECT * FROM access_logs WHERE room_id = 3;",
            "SELECT p.first_name, a.access_time FROM persons p JOIN access_logs a ON p.id = a.person_id",
            "WITH letzte AS (SELECT * FROM device_logins) SELECT * FROM letzte",
            "SELECT COUNT(*) FROM persons GROUP BY role HAVING COUNT(*) > 1",
            "SELECT * FROM persons -- nur ein Kommentar",
            "SELECT 'DROP TABLE persons' AS harmloser_text",
            "SELECT * FROM persons ORDER BY last_name LIMIT 10 OFFSET 5"
    })
    @DisplayName("Lesende Abfragen werden durchgelassen")
    void allowsReadingQueries(String sql) {
        assertDoesNotThrow(() -> validator.validate(sql));
    }

    // ------------------------------------------------------------ verboten

    @Test
    @DisplayName("Die beiden Faelle aus dem Konzept (F126) werden verhindert")
    void blocksTheTwoCasesFromTheConcept() {
        assertThrows(InvalidQueryException.class, () -> validator.validate("DROP TABLE persons;"));
        assertThrows(InvalidQueryException.class, () -> validator.validate("DELETE FROM persons;"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "INSERT INTO persons (first_name) VALUES ('x')",
            "UPDATE persons SET last_name = 'x'",
            "ALTER TABLE persons ADD COLUMN x INT",
            "TRUNCATE persons",
            "CREATE TABLE x (id INT)",
            "GRANT ALL ON persons TO public",
            "COPY persons FROM PROGRAM 'whoami'",
            "DO $$ BEGIN END $$"
    })
    @DisplayName("Schreibende und gefaehrliche Befehle werden abgewiesen")
    void blocksWritingStatements(String sql) {
        assertThrows(InvalidQueryException.class, () -> validator.validate(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT 1; DROP TABLE persons;",
            "SELECT 1;DELETE FROM persons",
            "SELECT 1; SELECT 2"
    })
    @DisplayName("Mehrere Statements in einer Eingabe werden abgewiesen")
    void blocksMultipleStatements(String sql) {
        assertThrows(InvalidQueryException.class, () -> validator.validate(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT 1 --\nDROP TABLE persons",
            "SELECT 1 /* Kommentar */ ; DROP TABLE persons",
            "SELECT /* DROP */ 1; TRUNCATE persons"
    })
    @DisplayName("Kommentare koennen die Pruefung nicht aushebeln")
    void commentsDoNotBypassValidation(String sql) {
        assertThrows(InvalidQueryException.class, () -> validator.validate(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT $$ -- $$; DROP TABLE persons",
            "SELECT $tag$ /* $tag$; DELETE FROM persons; -- */",
            "SELECT E'\\'' ; DROP TABLE persons; --'",
            "SELECT e'\\\\' ; DROP TABLE persons",
            "SELECT 'a' /* ' */ ; DROP TABLE persons"
    })
    @DisplayName("Dollar-Quoting und E-Strings koennen die Pruefung nicht aushebeln")
    void quotingTricksDoNotBypassValidation(String sql) {
        assertThrows(InvalidQueryException.class, () -> validator.validate(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT $$DROP TABLE persons$$ AS text",
            "SELECT E'It\\'s; fine' AS text",
            "SELECT 'a;b' AS text",
            "SELECT \"first_name\" FROM persons",
            "SELECT first_name AS \"DROP\" FROM persons"
    })
    @DisplayName("Schluesselwoerter und Semikolons in Texten sind erlaubt")
    void keywordsInsideLiteralsAreAllowed(String sql) {
        assertDoesNotThrow(() -> validator.validate(sql));
    }

    @Test
    @DisplayName("SELECT ... INTO legt eine Tabelle an und wird abgewiesen")
    void blocksSelectInto() {
        assertThrows(InvalidQueryException.class, () -> validator.validate("SELECT * INTO kopie FROM persons"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\n\t"})
    @DisplayName("Leere Eingaben werden abgewiesen")
    void blocksEmptyInput(String sql) {
        assertThrows(InvalidQueryException.class, () -> validator.validate(sql));
    }

    @Test
    @DisplayName("Ein Kommentar allein ist keine Abfrage")
    void blocksCommentOnly() {
        assertThrows(InvalidQueryException.class, () -> validator.validate("-- nur ein Kommentar"));
    }

    // ------------------------------------------- nur der eigene Fall (SCRUM-44)

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT * FROM persons",
            "SELECT * FROM case_001.persons",
            "SELECT * FROM \"case_001\".persons",
            "SELECT 'case_900.suspects' AS nur_text",
            "SELECT * FROM persons -- case_900.suspects"
    })
    @DisplayName("Tabellen des eigenen Falls sind erlaubt, auch mit Schema-Praefix")
    void allowsOwnCase(String sql) {
        assertDoesNotThrow(() -> validator.validate(sql, "case_001"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT * FROM case_900.suspects",
            "SELECT * FROM \"case_900\".suspects",
            "SELECT * FROM persons WHERE id IN (SELECT id FROM Case_900 . suspects)"
    })
    @DisplayName("Tabellen eines anderen Falls werden abgewiesen")
    void blocksOtherCases(String sql) {
        assertThrows(InvalidQueryException.class, () -> validator.validate(sql, "case_001"));
    }

    // ----------------------------- Systemtabellen und -funktionen (SCRUM-51)

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT * FROM pg_catalog.pg_tables",
            "SELECT * FROM pg_tables",
            "SELECT relname FROM pg_class",
            "SELECT * FROM \"pg_catalog\".\"pg_namespace\"",
            "SELECT table_name FROM information_schema.tables",
            "SELECT * FROM INFORMATION_SCHEMA.COLUMNS",
            "SELECT query_to_xml('SELECT * FROM case_900.suspects', true, false, '')",
            "SELECT table_to_xml('case_900.suspects', true, false, '')",
            "SELECT Query_To_Xml_And_XmlSchema('SELECT 1', true, false, '')",
            "SELECT cursor_to_xml('c', 1, false, false, '')",
            "SELECT pg_read_file('/etc/passwd')",
            "SELECT lo_import('/etc/passwd')",
            "SELECT * FROM persons WHERE EXISTS (SELECT 1 FROM pg_roles)"
    })
    @DisplayName("Systemtabellen und Funktionen, die SQL aus Text ausfuehren, werden abgewiesen")
    void blocksSystemAccess(String sql) {
        assertThrows(InvalidQueryException.class, () -> validator.validate(sql, "case_001"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT pg_sleep(1)",
            "SELECT pg_typeof(id) FROM persons",
            "SELECT 'pg_catalog' AS nur_text",
            "SELECT * FROM persons -- information_schema",
            "SELECT first_name AS page_name FROM persons"
    })
    @DisplayName("Harmlose Funktionen und Systemnamen in Texten bleiben erlaubt")
    void allowsHarmlessSystemWords(String sql) {
        assertDoesNotThrow(() -> validator.validate(sql, "case_001"));
    }

    // ------------------------------------------- Hilfsmethode neutralise()

    @Test
    @DisplayName("Zeichenketten und Kommentare werden neutralisiert")
    void neutralisesStringsAndComments() {
        String out = validator.neutralise("SELECT 'DROP TABLE x' -- DELETE\n FROM t");
        org.junit.jupiter.api.Assertions.assertFalse(out.toUpperCase().contains("DROP"));
        org.junit.jupiter.api.Assertions.assertFalse(out.toUpperCase().contains("DELETE"));
        org.junit.jupiter.api.Assertions.assertTrue(out.toUpperCase().contains("FROM T"));
    }
}
