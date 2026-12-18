package at.htlwels.sqldetective.query;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Erste Sicherheitsschicht: laesst nur lesende Abfragen durch (F31, F32, F111).
 *
 * Die zweite Schicht ist der Datenbankbenutzer game_readonly, der ohnehin nur
 * SELECT darf. Beide Schichten muessen bestehen bleiben - diese hier liefert
 * dem Spieler eine verstaendliche Meldung, die andere faengt ab, was hier
 * durchrutscht.
 *
 * Vorgehen:
 *   1. Zeichenketten und Kommentare neutralisieren, damit Tricks wie
 *      "SELECT 1 --; DROP TABLE persons;" oder "SELECT 'DROP TABLE x'"
 *      nicht zu falschen Ergebnissen fuehren.
 *   2. Pruefen, dass nur EIN Statement uebrig bleibt.
 *   3. Pruefen, dass es mit SELECT oder WITH beginnt.
 *   4. Pruefen, dass kein verbotenes Schluesselwort vorkommt.
 */
@Component
public class SqlValidator {

    /**
     * Verbotene Schluesselwoerter. Neben den offensichtlichen Schreibbefehlen
     * stehen hier auch COPY (kann ueber FROM PROGRAM Shell-Befehle ausfuehren)
     * und die Cursor- und Sitzungsbefehle.
     */
    private static final Set<String> FORBIDDEN = Set.of(
            "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "CREATE", "TRUNCATE",
            "GRANT", "REVOKE", "COPY", "CALL", "DO", "SET", "RESET",
            "VACUUM", "ANALYZE", "CLUSTER", "REINDEX", "LOCK", "COMMENT",
            "PREPARE", "EXECUTE", "DEALLOCATE", "DECLARE", "FETCH", "MOVE",
            "LISTEN", "NOTIFY", "UNLISTEN", "REFRESH", "IMPORT", "MERGE",
            "BEGIN", "COMMIT", "ROLLBACK", "SAVEPOINT",
            "INTO"      // SELECT ... INTO neue_tabelle legt eine Tabelle an
    );

    private static final Pattern WORD = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    /** Schema-Praefix eines Falls, auch in Anfuehrungszeichen: case_002.persons, "case_002".persons */
    private static final Pattern CASE_SCHEMA_PREFIX = Pattern.compile("(?i)\"?\\b(case_\\d+)\\b\"?\\s*\\.");

    /**
     * Systemkatalog und Systemfunktionen (SCRUM-51, F115): Katalog-Schemas und
     * -Sichten (pg_catalog, information_schema, pg_tables ...) und Funktionen,
     * die SQL aus einer Zeichenkette ausfuehren (query_to_xml, table_to_xml ...)
     * oder Dateien und Fremdverbindungen oeffnen. Ueber sie liessen sich Tabellen
     * anderer Faelle lesen - und damit Loesungen spaeterer Faelle.
     *
     * set_config und current_setting bleiben erlaubt: Sie lesen keine Tabellen,
     * und QueryApiTest prueft mit ihnen, dass nichts in die naechste Abfrage
     * durchsickert.
     */
    private static final Pattern SYSTEM_ACCESS = Pattern.compile(
            "(?i)(?<![\\w$])\"?(information_schema|pg_[a-z0-9_]+|[a-z_]+_to_xml(?:schema|_and_xmlschema)?"
                    + "|dblink\\w*|lo_import|lo_export|lo_get)\"?(?![\\w$])");

    /** Harmlose Systemfunktionen, die erlaubt bleiben (pg_sleep fuer die Zeitlimit-Tests). */
    private static final Set<String> ALLOWED_SYSTEM_FUNCTIONS = Set.of("pg_sleep", "pg_typeof");

    /**
     * Wie {@link #validate(String)}, zusaetzlich nur Tabellen des eigenen Falls:
     * Ein Schema-Praefix eines anderen Falls wird abgewiesen (AE-10).
     */
    public void validate(String sql, String allowedSchema) {
        validate(sql);
        Matcher m = CASE_SCHEMA_PREFIX.matcher(neutralise(sql, true));
        while (m.find()) {
            if (!m.group(1).equalsIgnoreCase(allowedSchema)) {
                throw new InvalidQueryException("Du kannst nur die Tabellen des aktuellen Falls abfragen.");
            }
        }
    }

    public void validate(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new InvalidQueryException("Die Abfrage ist leer.");
        }

        String cleaned = neutralise(sql).trim();

        // Ein abschliessendes Semikolon ist erlaubt, mehr als ein Statement nicht.
        if (cleaned.endsWith(";")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }
        if (cleaned.contains(";")) {
            throw new InvalidQueryException(
                    "Es ist nur eine einzelne Abfrage erlaubt. Bitte entferne das zusaetzliche Semikolon.");
        }
        if (cleaned.isBlank()) {
            throw new InvalidQueryException("Die Abfrage enthaelt keinen ausfuehrbaren Befehl.");
        }

        Matcher m = WORD.matcher(cleaned);

        if (!m.find()) {
            throw new InvalidQueryException("Die Abfrage enthaelt keinen ausfuehrbaren Befehl.");
        }
        String first = cleaned.substring(m.start(), m.end()).toUpperCase(Locale.ROOT);
        if (!first.equals("SELECT") && !first.equals("WITH")) {
            throw new InvalidQueryException(
                    "Im Spielmodus sind nur lesende Abfragen erlaubt. Beginne mit SELECT.");
        }

        m.reset();
        while (m.find()) {
            String word = cleaned.substring(m.start(), m.end()).toUpperCase(Locale.ROOT);
            if (FORBIDDEN.contains(word)) {
                throw new InvalidQueryException(
                        "Der Befehl " + word + " ist im Spielmodus nicht erlaubt. "
                                + "Du kannst die Ermittlungsdatenbank nur lesen, nicht veraendern.");
            }
        }
        rejectSystemAccess(sql);
    }

    /** Systemkatalog und Systemfunktionen sind tabu - auch in Anfuehrungszeichen (SCRUM-51). */
    private void rejectSystemAccess(String sql) {
        Matcher m = SYSTEM_ACCESS.matcher(neutralise(sql, true));
        while (m.find()) {
            String name = m.group(1).toLowerCase(Locale.ROOT);
            if (!ALLOWED_SYSTEM_FUNCTIONS.contains(name)) {
                throw new InvalidQueryException("Systemtabellen und -funktionen wie " + name
                        + " sind im Spiel nicht erlaubt. Du kannst nur die Tabellen des Falls abfragen.");
            }
        }
    }

    /**
     * Ersetzt Kommentare durch ein Leerzeichen und den Inhalt von Zeichenketten
     * durch nichts. Dadurch kann weder ein Kommentar ein Schluesselwort
     * verstecken noch eine Zeichenkette einen Fehlalarm ausloesen.
     *
     * Beispiele:
     *   SELECT 1 --; DROP TABLE persons    ->  SELECT 1
     *   SELECT 'DROP TABLE persons'        ->  SELECT ''
     *   SELECT 1 /* DROP *&#47; FROM t     ->  SELECT 1   FROM t
     *   SELECT $$ -- $$; DROP TABLE x      ->  SELECT ''; DROP TABLE x
     *   SELECT E'\'' ; DROP TABLE x        ->  SELECT E'' ; DROP TABLE x
     *
     * Die Zerlegung muss genau der von PostgreSQL entsprechen. Wo sie
     * abweicht, liesse sich ein Befehl vor der Pruefung verstecken - deshalb
     * werden auch Dollar-Quoting und E-Strings (Backslash-Escapes) erkannt.
     */
    String neutralise(String sql) {
        return neutralise(sql, false);
    }

    /**
     * @param keepQuotedIdentifiers Bezeichner in Anfuehrungszeichen stehen lassen,
     *                              statt sie durch einen Platzhalter zu ersetzen
     */
    String neutralise(String sql, boolean keepQuotedIdentifiers) {
        StringBuilder out = new StringBuilder(sql.length());
        int i = 0;
        int n = sql.length();

        while (i < n) {
            char c = sql.charAt(i);

            // Zeilenkommentar
            if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                while (i < n && sql.charAt(i) != '\n') {
                    i++;
                }
                out.append(' ');
                continue;
            }

            // Blockkommentar, in PostgreSQL schachtelbar
            if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
                int depth = 1;
                i += 2;
                while (i < n && depth > 0) {
                    if (c(sql, i) == '/' && c(sql, i + 1) == '*') {
                        depth++;
                        i += 2;
                    } else if (c(sql, i) == '*' && c(sql, i + 1) == '/') {
                        depth--;
                        i += 2;
                    } else {
                        i++;
                    }
                }
                out.append(' ');
                continue;
            }

            // Dollar-Quoting: $$...$$ oder $tag$...$tag$ - Inhalt verwerfen
            if (c == '$' && !isIdentifierPart(c(sql, i - 1))) {
                int tagEnd = dollarTagEnd(sql, i);
                if (tagEnd > 0) {
                    String tag = sql.substring(i, tagEnd);
                    int close = sql.indexOf(tag, tagEnd);
                    out.append("''");
                    i = close < 0 ? n : close + tag.length();
                    continue;
                }
            }

            // Zeichenkette - Inhalt verwerfen, '' bleibt als Platzhalter stehen.
            // In E'...' maskiert ein Backslash das folgende Zeichen, auch ein Hochkomma.
            if (c == '\'') {
                char prev = c(sql, i - 1);
                boolean escapeString = (prev == 'E' || prev == 'e') && !isIdentifierPart(c(sql, i - 2));
                out.append("''");
                i++;
                while (i < n) {
                    if (escapeString && sql.charAt(i) == '\\') {
                        i += 2;
                    } else if (sql.charAt(i) == '\'') {
                        if (i + 1 < n && sql.charAt(i + 1) == '\'') {
                            i += 2;   // verdoppeltes Hochkomma innerhalb der Zeichenkette
                        } else {
                            i++;
                            break;
                        }
                    } else {
                        i++;
                    }
                }
                continue;
            }

            // Bezeichner in Anfuehrungszeichen bleiben erhalten, duerfen aber
            // keine Schluesselwoerter maskieren - deshalb als Platzhalter.
            if (c == '"') {
                int startQuote = i;
                i++;
                while (i < n && sql.charAt(i) != '"') {
                    i++;
                }
                i++;
                out.append(keepQuotedIdentifiers ? sql.substring(startQuote, Math.min(i, n)) : "\"x\"");
                continue;
            }

            out.append(c);
            i++;
        }

        return out.toString();
    }

    private static char c(String s, int i) {
        return i >= 0 && i < s.length() ? s.charAt(i) : '\0';
    }

    private static boolean isIdentifierPart(char ch) {
        return Character.isLetterOrDigit(ch) || ch == '_' || ch == '$';
    }

    /**
     * Prueft, ob bei {@code start} ein Dollar-Quote-Tag beginnt ($$ oder $tag$),
     * und liefert die Position direkt dahinter - sonst -1. Ein Tag folgt den
     * Regeln fuer Bezeichner, darf aber kein $ enthalten und nicht mit einer
     * Ziffer beginnen ($1 ist ein Parameter, kein Quote).
     */
    private static int dollarTagEnd(String s, int start) {
        int i = start + 1;
        if (i < s.length() && Character.isDigit(s.charAt(i))) {
            return -1;
        }
        while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_')) {
            i++;
        }
        return c(s, i) == '$' ? i + 1 : -1;
    }
}
