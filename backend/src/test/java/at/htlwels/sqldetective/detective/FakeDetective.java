package at.htlwels.sqldetective.detective;

import at.htlwels.sqldetective.detective.DetectiveTools.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Ersatz fuer LLM und MCP-Server in allen API-Tests: kein Netzwerk, keine Kosten,
 * kein API-Schluessel (SCRUM-66). Eingebunden in ApiTestBase, damit alle
 * API-Tests weiterhin denselben Spring-Kontext teilen.
 *
 * Die echten Klassen testen GeminiDetectiveModelTest und HttpMcpClientTest
 * gegen einen nachgebauten HTTP-Server.
 */
@TestConfiguration
public class FakeDetective {

    @Bean
    @Primary
    public Model fakeDetectiveModel() {
        return new Model();
    }

    @Bean
    @Primary
    public Tools fakeDetectiveTools() {
        return new Tools();
    }

    /** Antwortet nach einem einstellbaren Verhalten und merkt sich jede Anfrage. */
    public static class Model implements DetectiveModel {

        public record Request(String systemPrompt, List<Turn> history, String message) {
        }

        public interface Behaviour {
            String answer(String message, ToolBox tools);
        }

        /** Fragt wie ein echter Detektiv zuerst die aktuelle Mission ab. */
        public static final Behaviour DEFAULT = (message, tools) -> {
            tools.call("get_current_mission", new ObjectMapper().createObjectNode());
            return "Welche Tabelle haelt fest, wem ein Geraet gehoert?";
        };

        private final List<Request> requests = new CopyOnWriteArrayList<>();
        private volatile Behaviour behaviour = DEFAULT;
        private volatile boolean available = true;

        public void reset() {
            requests.clear();
            behaviour = DEFAULT;
            available = true;
        }

        public void behave(Behaviour behaviour) {
            this.behaviour = behaviour;
        }

        public void setAvailable(boolean available) {
            this.available = available;
        }

        public List<Request> requests() {
            return requests;
        }

        @Override
        public boolean available() {
            return available;
        }

        @Override
        public String reply(String systemPrompt, List<Turn> history, String message, ToolBox tools) {
            requests.add(new Request(systemPrompt, List.copyOf(history), message));
            return behaviour.answer(message, tools);
        }
    }

    /** Zwei Tools; jeder Aufruf wird mit Spieler und Fall mitgeschrieben. */
    public static class Tools implements DetectiveTools {

        public record Call(String name, JsonNode arguments, long userId, String caseId) {
        }

        private final ObjectMapper json = new ObjectMapper();
        private final List<Call> calls = new CopyOnWriteArrayList<>();

        public void reset() {
            calls.clear();
        }

        public List<Call> calls() {
            return calls;
        }

        @Override
        public List<ToolSpec> list() {
            ObjectNode empty = json.createObjectNode().put("type", "object");
            empty.putObject("properties");
            return List.of(
                    new ToolSpec("get_current_mission", "Aktuelle Mission", empty),
                    new ToolSpec("get_query_history", "Letzte Abfragen", empty));
        }

        @Override
        public JsonNode call(String name, JsonNode arguments, long userId, String caseId) {
            calls.add(new Call(name, arguments, userId, caseId));
            return json.createObjectNode().put("tool", name);
        }
    }
}
