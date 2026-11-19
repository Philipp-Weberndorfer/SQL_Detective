package at.htlwels.sqldetective.game;

import at.htlwels.sqldetective.auth.AuthService;
import at.htlwels.sqldetective.cases.CaseRegistry;
import at.htlwels.sqldetective.game.CaseDtos.HintState;
import at.htlwels.sqldetective.game.CaseDtos.HintView;
import at.htlwels.sqldetective.game.CaseDtos.SolutionRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Gestuftes Hinweissystem zur offenen Mission (SCRUM-67, F58-F62). */
@RestController
@RequestMapping("/api/cases/{caseId}/hints")
public class HintController {

    private final CaseRegistry cases;
    private final HintService hints;
    private final AuthService users;

    public HintController(CaseRegistry cases, HintService hints, AuthService users) {
        this.cases = cases;
        this.hints = hints;
        this.users = users;
    }

    @GetMapping
    @Operation(summary = "Erhaltene Hinweise zur offenen Mission und was als Naechstes moeglich ist")
    public HintState state(@PathVariable String caseId, Authentication auth) {
        return hints.state(userId(auth), cases.get(caseId));
    }

    @PostMapping
    @Operation(summary = "Naechste Hinweisstufe anfordern (Denkanstoss, Tabelle, SQL-Konzept, Abfragegeruest)")
    @ApiResponse(responseCode = "409", description = "Keine Mission offen oder schon alle Stufen erhalten (RULE)")
    public HintView next(@PathVariable String caseId, Authentication auth) {
        return hints.next(userId(auth), cases.get(caseId));
    }

    @PostMapping("/solution")
    @Operation(summary = "Komplettloesung anzeigen - erst nach allen Stufen und drei Fehlversuchen",
            description = "Verlangt {\"confirmed\": true}. Die Loesung kommt nur vom Backend, nie von der KI.")
    @ApiResponse(responseCode = "400", description = "Nicht bestaetigt (VALIDATION)")
    @ApiResponse(responseCode = "409", description = "Bedingungen noch nicht erfuellt (RULE)")
    public HintState solution(@PathVariable String caseId, @Valid @RequestBody SolutionRequest request,
                              Authentication auth) {
        return hints.revealSolution(userId(auth), cases.get(caseId));
    }

    private long userId(Authentication auth) {
        return users.getByUsername(auth.getName()).id();
    }
}
