package at.htlwels.sqldetective.detective;

import at.htlwels.sqldetective.detective.DetectiveModel.ToolBox;
import at.htlwels.sqldetective.detective.DetectiveModel.Turn;
import at.htlwels.sqldetective.detective.DetectiveTools.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * SCRUM-66: Die Gemini-Anbindung ueber REST - ohne Netzwerk, gegen einen
 * nachgebauten Server. Prueft Anfrageformat, Tool-Schleife und Fehlerfaelle.
 */
class GeminiDetectiveModelTest {

    private static final String URL = "https://gemini.test/v1beta/models/gemini-test:generateContent";

    private final ObjectMapper json = new ObjectMapper();
    private MockRestServiceServer server;
    private GeminiDetectiveModel model;
    private final List<String> toolCalls = new ArrayList<>();

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        model = GeminiDetectiveModel.withBuilder(builder, json, "test-key", "gemini-test", "https://gemini.test/v1beta");
        toolCalls.clear();
    }

    private ToolBox tools() {
        ObjectNode noParams = json.createObjectNode().put("type", "object");
        noParams.putObject("properties");
        ObjectNode withLimit = json.createObjectNode().put("type", "object");
        withLimit.putObject("properties").putObject("limit").put("type", "integer");
        return new ToolBox() {
            @Override
            public List<ToolSpec> specs() {
                return List.of(new ToolSpec("get_current_mission", "Mission", noParams),
                        new ToolSpec("get_query_history", "Abfragen", withLimit));
            }

            @Override
            public JsonNode call(String name, JsonNode arguments) {
                toolCalls.add(name + " " + arguments);
                return json.createObjectNode().put("mission", "Wem gehört NB-042?");
            }
        };
    }

    private static String text(String text) {
        return "{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\"" + text + "\"}]}}]}";
    }

    @Test
    @DisplayName("Schickt Systemprompt, Verlauf, Nachricht und Tools - Schluessel nur im Header")
    void requestFormat() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value("Du bist der Detektiv."))
                .andExpect(jsonPath("$.contents[0].role").value("user"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value("Hallo"))
                .andExpect(jsonPath("$.contents[1].role").value("model"))
                .andExpect(jsonPath("$.contents[2].parts[0].text").value("Ich komme nicht weiter."))
                .andExpect(jsonPath("$.tools[0].functionDeclarations[0].name").value("get_current_mission"))
                .andExpect(jsonPath("$.tools[0].functionDeclarations[0].parametersJsonSchema").doesNotExist())
                .andExpect(jsonPath("$.tools[0].functionDeclarations[1].parametersJsonSchema.properties.limit.type")
                        .value("integer"))
                .andExpect(jsonPath("$.toolConfig.functionCallingConfig.mode").value("AUTO"))
                .andRespond(withSuccess(text("Schau dir die Geräte an."), MediaType.APPLICATION_JSON));

        String reply = model.reply("Du bist der Detektiv.",
                List.of(new Turn("user", "Hallo"), new Turn("assistant", "Servus!")),
                "Ich komme nicht weiter.", tools());

        assertThat(reply).isEqualTo("Schau dir die Geräte an.");
        server.verify();
    }

    @Test
    @DisplayName("Fuehrt Tool-Aufrufe aus und gibt die Modellantwort samt thoughtSignature unveraendert zurueck")
    void toolLoop() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"role":"model","parts":[
                          {"functionCall":{"name":"get_current_mission","args":{},"id":"c1"},"thoughtSignature":"sig-1"}
                        ]}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.contents[1].role").value("model"))
                .andExpect(jsonPath("$.contents[1].parts[0].thoughtSignature").value("sig-1"))
                .andExpect(jsonPath("$.contents[2].role").value("user"))
                .andExpect(jsonPath("$.contents[2].parts[0].functionResponse.name").value("get_current_mission"))
                .andExpect(jsonPath("$.contents[2].parts[0].functionResponse.id").value("c1"))
                .andExpect(jsonPath("$.contents[2].parts[0].functionResponse.response.mission").value("Wem gehört NB-042?"))
                .andRespond(withSuccess(text("Welche Tabelle kennt die Geräte?"), MediaType.APPLICATION_JSON));

        String reply = model.reply("System", List.of(), "Hilfe", tools());

        assertThat(reply).isEqualTo("Welche Tabelle kennt die Geräte?");
        assertThat(toolCalls).containsExactly("get_current_mission {}");
        server.verify();
    }

    @Test
    @DisplayName("In der letzten Runde sind Tools abgeschaltet, damit sicher Text kommt")
    void lastRoundWithoutTools() {
        String call = """
                {"candidates":[{"content":{"role":"model","parts":[
                  {"functionCall":{"name":"get_current_mission","args":{}}}]}}]}
                """;
        server.expect(times(GeminiDetectiveModel.MAX_ROUNDS - 1), requestTo(URL))
                .andRespond(withSuccess(call, MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.toolConfig.functionCallingConfig.mode").value("NONE"))
                .andRespond(withSuccess(text("Genug nachgeschaut."), MediaType.APPLICATION_JSON));

        assertThat(model.reply("System", List.of(), "Hilfe", tools())).isEqualTo("Genug nachgeschaut.");
        server.verify();
    }

    @Test
    @DisplayName("Gedanken-Teile werden nicht als Antwort ausgegeben")
    void skipsThoughts() {
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"candidates":[{"content":{"role":"model","parts":[
                  {"text":"intern ueberlegt","thought":true},{"text":"Denk an JOIN."}]}}]}
                """, MediaType.APPLICATION_JSON));

        assertThat(model.reply("System", List.of(), "Hilfe", tools())).isEqualTo("Denk an JOIN.");
    }

    @Test
    @DisplayName("Ein gesperrter Prompt ergibt eine freundliche Ersatzantwort")
    void blockedPrompt() {
        server.expect(requestTo(URL)).andRespond(withSuccess(
                "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}", MediaType.APPLICATION_JSON));

        assertThat(model.reply("System", List.of(), "Hilfe", tools())).isEqualTo(GeminiDetectiveModel.FALLBACK);
    }

    @Test
    @DisplayName("429 heisst ausgelastet, andere Fehler heissen nicht erreichbar")
    void errors() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatThrownBy(() -> model.reply("System", List.of(), "Hilfe", tools()))
                .isInstanceOf(KiUnavailableException.class)
                .hasMessage(GeminiDetectiveModel.BUSY);

        server.reset();
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        assertThatThrownBy(() -> model.reply("System", List.of(), "Hilfe", tools()))
                .isInstanceOf(KiUnavailableException.class)
                .hasMessage(KiUnavailableException.DEFAULT_MESSAGE);
    }

    @Test
    @DisplayName("Ohne API-Schluessel nicht verfuegbar - und kein Aufruf ins Netz")
    void withoutKey() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer noCalls = MockRestServiceServer.bindTo(builder).build();
        GeminiDetectiveModel withoutKey = GeminiDetectiveModel.withBuilder(builder, json, " ", "gemini-test",
                "https://gemini.test/v1beta");

        assertThat(withoutKey.available()).isFalse();
        assertThatThrownBy(() -> withoutKey.reply("System", List.of(), "Hilfe", tools()))
                .isInstanceOf(KiUnavailableException.class);
        noCalls.verify();
    }
}
