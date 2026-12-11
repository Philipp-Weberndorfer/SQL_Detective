package at.htlwels.sqldetective.mcp.data;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Aufbau der Tabellen eines Falls (get_case_schema), gelesen ueber game_readonly
 * aus dem PostgreSQL-Katalog - dieselben Angaben, die der Spieler im Database
 * Explorer sieht. Die Daten aendern sich nach dem Laden nicht, deshalb wird je
 * Fall nur einmal gelesen.
 */
@Component
public class SchemaReader {

    private static final Pattern SCHEMA = Pattern.compile("case_\\d{3}");

    public record Column(String name, String type, boolean primaryKey, boolean notNull, Reference references) {
    }

    public record Reference(String table, String column) {
    }

    public record Table(String name, long rowCount, List<Column> columns) {
    }

    private final DataSource gameDataSource;
    private final Map<String, List<Table>> cache = new ConcurrentHashMap<>();

    public SchemaReader(@Qualifier("gameDataSource") DataSource gameDataSource) {
        this.gameDataSource = gameDataSource;
    }

    public List<Table> tables(String caseId) {
        String schema = caseId.replace('-', '_');
        if (!SCHEMA.matcher(schema).matches()) {
            throw new IllegalArgumentException("Kein Fall: " + caseId);
        }
        return cache.computeIfAbsent(schema, s -> {
            try {
                return describe(s);
            } catch (SQLException e) {
                throw new IllegalStateException("Aufbau von " + s + " nicht lesbar: " + e.getMessage(), e);
            }
        });
    }

    private List<Table> describe(String schema) throws SQLException {
        try (Connection conn = gameDataSource.getConnection()) {
            Map<String, List<String[]>> columnsByTable = new LinkedHashMap<>();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT c.relname, a.attname, format_type(a.atttypid, a.atttypmod), a.attnotnull
                    FROM pg_attribute a
                    JOIN pg_class c ON c.oid = a.attrelid
                    JOIN pg_namespace n ON n.oid = c.relnamespace
                    WHERE n.nspname = ? AND c.relkind = 'r' AND a.attnum > 0 AND NOT a.attisdropped
                    ORDER BY c.relname, a.attnum
                    """)) {
                ps.setString(1, schema);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        columnsByTable.computeIfAbsent(rs.getString(1), t -> new ArrayList<>())
                                .add(new String[]{rs.getString(2), shortType(rs.getString(3)),
                                        String.valueOf(rs.getBoolean(4))});
                    }
                }
            }

            DatabaseMetaData meta = conn.getMetaData();
            List<Table> tables = new ArrayList<>();
            for (Map.Entry<String, List<String[]>> entry : columnsByTable.entrySet()) {
                String table = entry.getKey();
                Set<String> primaryKey = new HashSet<>();
                try (ResultSet rs = meta.getPrimaryKeys(null, schema, table)) {
                    while (rs.next()) {
                        primaryKey.add(rs.getString("COLUMN_NAME"));
                    }
                }
                Map<String, Reference> foreignKeys = new HashMap<>();
                try (ResultSet rs = meta.getImportedKeys(null, schema, table)) {
                    while (rs.next()) {
                        foreignKeys.put(rs.getString("FKCOLUMN_NAME"),
                                new Reference(rs.getString("PKTABLE_NAME"), rs.getString("PKCOLUMN_NAME")));
                    }
                }
                List<Column> columns = entry.getValue().stream()
                        .map(c -> new Column(c[0], c[1], primaryKey.contains(c[0]), Boolean.parseBoolean(c[2]),
                                foreignKeys.get(c[0])))
                        .toList();

                long rowCount;
                try (Statement s = conn.createStatement();
                     ResultSet rs = s.executeQuery("SELECT count(*) FROM " + schema + "." + quote(table))) {
                    rs.next();
                    rowCount = rs.getLong(1);
                }
                tables.add(new Table(table, rowCount, columns));
            }
            return tables;
        }
    }

    /** "character varying(50)" -> "varchar(50)" usw., wie im Database Explorer. */
    static String shortType(String type) {
        return type
                .replace("character varying", "varchar")
                .replace("timestamp without time zone", "timestamp")
                .replace("timestamp with time zone", "timestamptz")
                .replace("time without time zone", "time")
                .replaceFirst("^character\\(", "char(");
    }

    private static String quote(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }
}
