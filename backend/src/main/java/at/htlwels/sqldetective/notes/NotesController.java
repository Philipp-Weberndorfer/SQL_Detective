package at.htlwels.sqldetective.notes;

import at.htlwels.sqldetective.auth.AuthService;
import at.htlwels.sqldetective.cases.CaseRegistry;
import at.htlwels.sqldetective.notes.NotesRepository.StoredNote;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
import java.util.List;

/**
 * Detective Notebook (SCRUM-53, F36, F37): eigene Notizen je Fall.
 *
 * Notizen haengen nicht am Spielfortschritt - sie bleiben auch nach einem
 * Zuruecksetzen des Falls erhalten.
 */
@RestController
@RequestMapping("/api/cases/{caseId}/notes")
public class NotesController {

    public static final int MAX_LENGTH = 2000;

    public record NoteView(long id, String text, LocalDateTime createdAt) {

        static NoteView of(StoredNote n) {
            return new NoteView(n.id(), n.text(), n.createdAt());
        }
    }

    public record NoteRequest(
            @NotBlank(message = "Die Notiz ist leer.")
            @Size(max = MAX_LENGTH, message = "Die Notiz ist zu lang (höchstens 2.000 Zeichen).")
            String text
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
    @Operation(summary = "Notiz anlegen (höchstens 2.000 Zeichen)")
    @ApiResponse(responseCode = "400", description = "Leere oder zu lange Notiz (VALIDATION)")
    public NoteView create(@PathVariable String caseId, @Valid @RequestBody NoteRequest request,
                           Authentication auth) {
        cases.get(caseId);
        return NoteView.of(notes.insert(userId(auth), caseId, request.text().strip()));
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

    private long userId(Authentication auth) {
        return users.getByUsername(auth.getName()).id();
    }
}
