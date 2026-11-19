package at.htlwels.sqldetective.detective;

import at.htlwels.sqldetective.auth.AuthService;
import at.htlwels.sqldetective.cases.CaseRegistry;
import at.htlwels.sqldetective.detective.ChatRepository.StoredMessage;
import at.htlwels.sqldetective.detective.DetectiveService.Answer;
import at.htlwels.sqldetective.detective.DetectiveService.ChatState;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/** Chat mit dem KI-Detektiv im Fall (SCRUM-66, F55-F57). */
@RestController
@RequestMapping("/api/cases/{caseId}/chat")
public class DetectiveController {

    public record ChatMessage(String role, String content, LocalDateTime createdAt) {

        static ChatMessage of(StoredMessage m) {
            return new ChatMessage(m.role(), m.content(), m.createdAt());
        }
    }

    public record ChatView(List<ChatMessage> messages, int dailyLimit, int remainingToday, boolean available) {
    }

    public record ChatRequest(
            @NotBlank(message = "Die Nachricht ist leer.")
            @Size(max = 1000, message = "Die Nachricht ist zu lang (höchstens 1000 Zeichen).")
            String message
    ) {
    }

    public record ChatReply(ChatMessage reply, int remainingToday) {
    }

    public record ErrorExplanation(ChatMessage reply, int remainingToday, String errorCategory) {
    }

    private final CaseRegistry cases;
    private final DetectiveService detective;
    private final AuthService users;

    public DetectiveController(CaseRegistry cases, DetectiveService detective, AuthService users) {
        this.cases = cases;
        this.detective = detective;
        this.users = users;
    }

    @GetMapping
    @Operation(summary = "Chatverlauf mit dem KI-Detektiv in diesem Fall, Tageslimit und ob er erreichbar ist")
    public ChatView history(@PathVariable String caseId, Authentication auth) {
        ChatState state = detective.state(userId(auth), cases.get(caseId));
        return new ChatView(state.messages().stream().map(ChatMessage::of).toList(), state.dailyLimit(),
                state.remainingToday(), state.available());
    }

    @PostMapping
    @Operation(summary = "Nachricht an den KI-Detektiv schicken",
            description = "Der Detektiv liest den Spielzustand ueber den MCP-Server und gibt Denkanstoesse, "
                    + "keine fertigen Abfragen.")
    @ApiResponse(responseCode = "429", description = "Tageslimit erreicht (LIMIT)")
    @ApiResponse(responseCode = "503", description = "KI-Dienst nicht erreichbar oder nicht eingerichtet (KI_UNAVAILABLE)")
    public ChatReply send(@PathVariable String caseId, @Valid @RequestBody ChatRequest request, Authentication auth) {
        Answer answer = detective.send(userId(auth), cases.get(caseId), request.message());
        return new ChatReply(ChatMessage.of(answer.reply()), answer.remainingToday());
    }

    @PostMapping("/explain-error")
    @Operation(summary = "AI SQL Error Coach: die letzte fehlgeschlagene Abfrage im Fall erklaeren lassen",
            description = "Beschreibt, was falsch ist, ohne eine korrigierte Abfrage zu liefern. Zaehlt zum "
                    + "Tageslimit und erscheint im Chatverlauf.")
    @ApiResponse(responseCode = "409", description = "Die letzte Abfrage hatte keinen Fehler (RULE)")
    @ApiResponse(responseCode = "429", description = "Tageslimit erreicht (LIMIT)")
    @ApiResponse(responseCode = "503", description = "KI-Dienst nicht erreichbar oder nicht eingerichtet (KI_UNAVAILABLE)")
    public ErrorExplanation explainError(@PathVariable String caseId, Authentication auth) {
        DetectiveService.Explanation e = detective.explainLastError(userId(auth), cases.get(caseId));
        return new ErrorExplanation(ChatMessage.of(e.reply()), e.remainingToday(), e.errorCategory());
    }

    private long userId(Authentication auth) {
        return users.getByUsername(auth.getName()).id();
    }
}
