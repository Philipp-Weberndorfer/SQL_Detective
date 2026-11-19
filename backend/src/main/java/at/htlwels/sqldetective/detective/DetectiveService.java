package at.htlwels.sqldetective.detective;

import at.htlwels.sqldetective.cases.CaseModel.LoadedCase;
import at.htlwels.sqldetective.detective.ChatRepository.StoredMessage;
import at.htlwels.sqldetective.detective.DetectiveModel.ToolBox;
import at.htlwels.sqldetective.detective.DetectiveModel.Turn;
import at.htlwels.sqldetective.detective.DetectiveTools.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Chat mit dem KI-Detektiv (SCRUM-66, F55-F57).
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

    public record ChatState(List<StoredMessage> messages, int dailyLimit, int remainingToday, boolean available) {
    }

    public record Answer(StoredMessage reply, int remainingToday) {
    }

    private final ChatRepository chats;
    private final DetectiveModel model;
    private final DetectiveTools tools;
    private final DetectivePrompt prompt;
    private final SolutionGuard guard;
    private final int dailyLimit;

    public DetectiveService(ChatRepository chats, DetectiveModel model, DetectiveTools tools, DetectivePrompt prompt,
                            SolutionGuard guard, @Value("${sqldetective.detective.daily-limit}") int dailyLimit) {
        this.chats = chats;
        this.model = model;
        this.tools = tools;
        this.prompt = prompt;
        this.guard = guard;
        this.dailyLimit = dailyLimit;
    }

    public ChatState state(long userId, LoadedCase c) {
        return new ChatState(chats.recent(userId, c.id(), SHOWN), dailyLimit, remaining(userId), model.available());
    }

    public Answer send(long userId, LoadedCase c, String message) {
        if (!model.available()) {
            throw new KiUnavailableException(KiUnavailableException.DEFAULT_MESSAGE);
        }
        if (remaining(userId) <= 0) {
            throw new ChatLimitException(dailyLimit);
        }

        String text = message.trim();
        List<Turn> history = chats.recent(userId, c.id(), HISTORY).stream()
                .map(m -> new Turn(m.role(), m.content()))
                .toList();
        String reply = guard.check(model.reply(prompt.system(), history, text, toolsFor(userId, c.id())), c);

        // erst nach einer Antwort speichern: ein Ausfall kostet den Spieler keine Nachricht
        chats.add(userId, c.id(), "user", text);
        chats.add(userId, c.id(), "assistant", reply);
        List<StoredMessage> latest = chats.recent(userId, c.id(), 1);
        return new Answer(latest.get(latest.size() - 1), remaining(userId));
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
