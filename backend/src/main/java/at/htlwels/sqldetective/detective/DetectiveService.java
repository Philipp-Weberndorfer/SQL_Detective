package at.htlwels.sqldetective.detective;

import at.htlwels.sqldetective.cases.CaseModel.LoadedCase;
import at.htlwels.sqldetective.detective.ChatRepository.StoredMessage;
import at.htlwels.sqldetective.detective.DetectiveModel.ToolBox;
import at.htlwels.sqldetective.detective.DetectiveModel.Turn;
import at.htlwels.sqldetective.detective.DetectiveTools.ToolSpec;
import at.htlwels.sqldetective.game.RuleException;
import at.htlwels.sqldetective.query.QueryLogRepository;
import at.htlwels.sqldetective.query.QueryLogRepository.LoggedQuery;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Chat mit dem KI-Detektiv (SCRUM-66, F55-F57) und AI SQL Error Coach (SCRUM-68, F63, F64).
 *
 * Je Nachricht: Tageslimit pruefen, bisherigen Verlauf laden, das Modell mit
 * den MCP-Tools fuer GENAU diesen Spieler und Fall antworten lassen, beides
 * speichern. Ist kein Modell eingerichtet oder faellt es aus, gibt es eine
 * klare Meldung - das restliche Spiel ist davon nicht betroffen.
 */
@Service
public class DetectiveService {

    /** So viele fruehere Nachrichten bekommt das Modell als Verlauf mit. */
    static final int HISTORY = 20;

    /** So viele Nachrichten zeigt der Chat beim Oeffnen. */
    static final int SHOWN = 100;

    /** So steht die Bitte um eine Fehlererklaerung im Chatverlauf. */
    static final String EXPLAIN_REQUEST = "Was ist an meiner Abfrage falsch?";

    public record ChatState(List<StoredMessage> messages, int dailyLimit, int remainingToday, boolean available) {
    }

    public record Answer(StoredMessage reply, int remainingToday) {
    }

    public record Explanation(StoredMessage reply, int remainingToday, String errorCategory) {
    }

    private final ChatRepository chats;
    private final DetectiveModel model;
    private final DetectiveTools tools;
    private final DetectivePrompt prompt;
    private final SolutionGuard guard;
    private final QueryLogRepository queryLog;
    private final int dailyLimit;

    public DetectiveService(ChatRepository chats, DetectiveModel model, DetectiveTools tools, DetectivePrompt prompt,
                            SolutionGuard guard, QueryLogRepository queryLog,
                            @Value("${sqldetective.detective.daily-limit}") int dailyLimit) {
        this.chats = chats;
        this.model = model;
        this.tools = tools;
        this.prompt = prompt;
        this.guard = guard;
        this.queryLog = queryLog;
        this.dailyLimit = dailyLimit;
    }

    public ChatState state(long userId, LoadedCase c) {
        return new ChatState(chats.recent(userId, c.id(), SHOWN), dailyLimit, remaining(userId), model.available());
    }

    public Answer send(long userId, LoadedCase c, String message) {
        requireAvailableAndBelowLimit(userId);

        String text = message.trim();
        String reply = guard.check(model.reply(prompt.system(), history(userId, c), text, toolsFor(userId, c.id())), c);
        StoredMessage stored = store(userId, c, text, reply);
        return new Answer(stored, remaining(userId));
    }

    /**
     * Erklaert die letzte Abfrage des Spielers in diesem Fall, wenn sie gescheitert ist
     * (SCRUM-68). Die Erklaerung beschreibt den Fehler, ohne eine korrigierte Abfrage
     * zu liefern, und landet wie jede Antwort im Chatverlauf.
     */
    public Explanation explainLastError(long userId, LoadedCase c) {
        LoggedQuery last = queryLog.latest(userId, c.id())
                .filter(q -> !q.success())
                .orElseThrow(() -> new RuleException("Deine letzte Abfrage in diesem Fall hatte keinen Fehler."));
        requireAvailableAndBelowLimit(userId);

        String request = """
                Meine Abfrage hat nicht funktioniert. Erklär mir bitte, was daran falsch ist.

                Abfrage:
                ```sql
                %s
                ```

                Meldung: %s
                Fehlerart: %s
                """.formatted(last.sql(), last.errorMessage(), last.errorCategory());
        String reply = guard.check(model.reply(prompt.errorCoach(), history(userId, c), request,
                toolsFor(userId, c.id())), c);

        StoredMessage stored = store(userId, c, EXPLAIN_REQUEST + "\n\n" + last.sql(), reply);
        return new Explanation(stored, remaining(userId), last.errorCategory());
    }

    private void requireAvailableAndBelowLimit(long userId) {
        if (!model.available()) {
            throw new KiUnavailableException(KiUnavailableException.DEFAULT_MESSAGE);
        }
        if (remaining(userId) <= 0) {
            throw new ChatLimitException(dailyLimit);
        }
    }

    private List<Turn> history(long userId, LoadedCase c) {
        return chats.recent(userId, c.id(), HISTORY).stream()
                .map(m -> new Turn(m.role(), m.content()))
                .toList();
    }

    /** Erst nach einer Antwort speichern: Ein Ausfall kostet den Spieler keine Nachricht. */
    private StoredMessage store(long userId, LoadedCase c, String question, String reply) {
        chats.add(userId, c.id(), "user", question);
        chats.add(userId, c.id(), "assistant", reply);
        List<StoredMessage> latest = chats.recent(userId, c.id(), 1);
        return latest.get(latest.size() - 1);
    }

    private int remaining(long userId) {
        return Math.max(0, dailyLimit - chats.countPlayerMessagesToday(userId));
    }

    /** Spieler und Fall sind hier fest - das Modell waehlt nur Tool und Argumente. */
    private ToolBox toolsFor(long userId, String caseId) {
        return new ToolBox() {
            @Override
            public List<ToolSpec> specs() {
                return tools.list();
            }

            @Override
            public JsonNode call(String name, JsonNode arguments) {
                return tools.call(name, arguments, userId, caseId);
            }
        };
    }
}
