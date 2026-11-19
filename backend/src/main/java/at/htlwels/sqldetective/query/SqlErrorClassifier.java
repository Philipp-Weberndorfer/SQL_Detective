package at.htlwels.sqldetective.query;

import at.htlwels.sqldetective.query.QueryLogRepository.ErrorType;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Ordnet einen Fehler einer Kategorie zu (SCRUM-68, F122) - fuer die spaetere
 * Lernauswertung und als Stichwort fuer den AI SQL Error Coach.
 *
 * Grundlage ist der SQL-State von PostgreSQL. Ein Syntaxfehler, bei dem nach
 * einem JOIN das ON fehlt, bekommt eine eigene Kategorie, weil das der
 * haeufigste Fehler beim Einstieg in JOINs ist.
 */
public final class SqlErrorClassifier {

    /** JOIN tabelle [alias] direkt gefolgt von WHERE, JOIN, GROUP, ORDER, LIMIT oder dem Ende. */
    private static final Pattern JOIN_WITHOUT_ON = Pattern.compile(
            "\\bjoin\\s+[a-z_][\\w.]*(\\s+(as\\s+)?(?!on\\b|using\\b)[a-z_]\\w*)?\\s*(\\bwhere\\b|\\bjoin\\b|\\bgroup\\b|\\border\\b|\\blimit\\b|;|$)",
            Pattern.CASE_INSENSITIVE);

    private SqlErrorClassifier() {
    }

    public static String classify(ErrorType type, String sqlState, String sql) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case VALIDATION -> "ABGEWIESEN";
            case TIMEOUT -> "ZEITLIMIT";
            case SQL -> fromSqlState(sqlState, sql);
        };
    }

    private static String fromSqlState(String sqlState, String sql) {
        if (sqlState == null) {
            return "SQL_SONSTIGES";
        }
        return switch (sqlState) {
            case "42601" -> joinWithoutOn(sql) ? "JOIN_OHNE_ON" : "SYNTAX";
            case "42P01" -> "TABELLE_UNBEKANNT";
            case "42703" -> "SPALTE_UNBEKANNT";
            case "42702" -> "SPALTE_MEHRDEUTIG";
            case "42803" -> "GROUP_BY_FEHLT";
            case "42883" -> "FUNKTION_UNBEKANNT";
            case "42804", "22007", "22008", "22P02" -> "TYP_FEHLER";
            case "21000" -> "SUBQUERY_MEHRERE_ZEILEN";
            default -> "SQL_SONSTIGES";
        };
    }

    static boolean joinWithoutOn(String sql) {
        return sql != null && JOIN_WITHOUT_ON.matcher(sql.toLowerCase(Locale.ROOT).trim()).find();
    }
}
