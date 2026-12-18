package at.htlwels.sqldetective.notes;

import at.htlwels.sqldetective.auth.AuthService;
import at.htlwels.sqldetective.cases.CaseRegistry;
import at.htlwels.sqldetective.notes.NotesRepository.StoredNote;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Detective Notebook (SCRUM-53, SCRUM-54, F36-F38): eigene Notizen je Fall,
 * auf Wunsch mit Abfrage und Momentaufnahme des Ergebnisses.
 *
 * Notizen haengen nicht am Spielfortschritt - sie bleiben auch nach einem
 * Zuruecksetzen des Falls erhalten.
 */
@RestController
@RequestMapping("/api/cases/{caseId}/notes")
public class NotesController {

    public static final int MAX_LENGTH = 2000;
    public static final int MAX_QUERY_LENGTH = 10_000;
    /** So viele Ergebniszeilen bleiben in der Momentaufnahme, der Rest gilt als gekuerzt. */
    public static final int MAX_ROWS = 20;
    public static final int MAX_COLUMNS = 50;
    /** Laengere Zellen werden abgeschnitten, damit eine Notiz klein bleibt. */
    public static final int MAX_CELL_LENGTH = 500;

    /** Momentaufnahme eines Ergebnisses: Spalten und hoechstens 20 Zeilen (SCRUM-54). */
    public record LinkedResult(List<String> columns, List<List<Object>> rows, boolean truncated) {
    }

    public record NoteView(long id, String text, String linkedQuery, LinkedResult linkedResult,
                           LocalDateTime createdAt) {

        static NoteView of(StoredNote n) {
            return new NoteView(n.id(), n.text(), n.linkedQuery(), n.linkedResult(), n.createdAt());
        }
    }

    /**
     * Eine Notiz braucht Text oder eine Abfrage. Ein Ergebnis gibt es nur mit
     * der zugehoerigen Abfrage.
     */
    public record NoteRequest(
            @Size(max = MAX_LENGTH, message = "Die Notiz ist zu lang (höchstens 2.000 Zeichen).")
            String text,
            @Size(max = MAX_QUERY_LENGTH, message = "Die Abfrage ist zu lang für eine Notiz.")
            String linkedQuery,
            LinkedResult linkedResult
    ) {
    }

    private final CaseRegistry cases;
    private final NotesRepository notes;
    private final AuthService users;

    public NotesController(CaseRegistry cases, NotesRepository notes, AuthService users) {
        this.cases = cases;
        this.notes = notes;
        this.users = users;
    }

    @GetMapping
    @Operation(summary = "Eigene Notizen zum Fall, neueste zuerst")
    public List<NoteView> list(@PathVariable String caseId, Authentication auth) {
        cases.get(caseId);
        return notes.findByCase(userId(auth), caseId).stream().map(NoteView::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Notiz anlegen, optional mit Abfrage und Ergebnis",
            description = "Text höchstens 2.000 Zeichen. Vom Ergebnis werden Spalten und höchstens 20 Zeilen "
                    + "gespeichert, mehr Zeilen setzen truncated. Die Momentaufnahme ändert sich danach nicht mehr.")
    @ApiResponse(responseCode = "400", description = "Leere oder zu große Notiz (VALIDATION)")
    public NoteView create(@PathVariable String caseId, @Valid @RequestBody NoteRequest request,
                           Authentication auth) {
        cases.get(caseId);
        String text = request.text() == null ? "" : request.text().strip();
        String query = request.linkedQuery() == null || request.linkedQuery().isBlank()
                ? null : request.linkedQuery().strip();
        if (text.isEmpty() && query == null) {
            throw new InvalidNoteException("Die Notiz ist leer.");
        }
        if (request.linkedResult() != null && query == null) {
            throw new InvalidNoteException("Ein Ergebnis lässt sich nur zusammen mit seiner Abfrage speichern.");
        }
        LinkedResult snapshot = request.linkedResult() == null ? null : snapshot(request.linkedResult());
        return NoteView.of(notes.insert(userId(auth), caseId, text, query, snapshot));
    }

    @DeleteMapping("/{noteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eigene Notiz löschen")
    @ApiResponse(responseCode = "404", description = "Keine eigene Notiz mit dieser ID (NOT_FOUND)")
    public void delete(@PathVariable String caseId, @PathVariable long noteId, Authentication auth) {
        cases.get(caseId);
        if (!notes.delete(userId(auth), caseId, noteId)) {
            throw new NoteNotFoundException(noteId);
        }
    }

    /** Hoechstens 20 Zeilen, nur einfache Werte, lange Zellen gekuerzt. */
    static LinkedResult snapshot(LinkedResult result) {
        List<String> columns = result.columns() == null ? List.of() : result.columns();
        if (columns.isEmpty() || columns.size() > MAX_COLUMNS) {
            throw new InvalidNoteException("Das Ergebnis braucht 1 bis " + MAX_COLUMNS + " Spalten.");
        }
        List<List<Object>> rows = result.rows() == null ? List.of() : result.rows();
        List<List<Object>> kept = new ArrayList<>();
        for (List<Object> row : rows.subList(0, Math.min(rows.size(), MAX_ROWS))) {
            if (row == null || row.size() != columns.size()) {
                throw new InvalidNoteException("Jede Ergebniszeile braucht so viele Werte wie Spalten.");
            }
            kept.add(row.stream().map(NotesController::cell).toList());
        }
        return new LinkedResult(columns.stream().map(c -> shorten(String.valueOf(c))).toList(),
                kept, result.truncated() || rows.size() > MAX_ROWS);
    }

    private static Object cell(Object value) {
        if (value == null || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        return shorten(value.toString());
    }

    private static String shorten(String value) {
        return value.length() <= MAX_CELL_LENGTH ? value : value.substring(0, MAX_CELL_LENGTH) + "…";
    }

    private long userId(Authentication auth) {
        return users.getByUsername(auth.getName()).id();
    }
}
