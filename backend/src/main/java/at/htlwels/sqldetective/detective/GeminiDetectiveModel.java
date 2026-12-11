package at.htlwels.sqldetective.detective;

import at.htlwels.sqldetective.detective.DetectiveTools.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Der KI-Detektiv mit der Gemini-API (AE-06), direkt ueber REST (generateContent).
 *
 * Ablauf einer Antwort:
 *   1. Systemprompt, bisheriger Verlauf, neue Nachricht und die MCP-Tools als
 *      functionDeclarations an Gemini schicken.
 *   2. Will das Modell Tools aufrufen, fuehrt das Backend sie fuer den Spieler aus
 *      und schickt die Ergebnisse als functionResponse zurueck.
 *   3. Wiederholen, bis eine Textantwort kommt - hoechstens MAX_ROUNDS-mal; in der
 *      letzten Runde sind Tools abgeschaltet, damit sicher Text kommt.
 *
 * Die Antwort des Modells geht unveraendert zurueck in den Verlauf - samt
 * "thoughtSignature", die neuere Gemini-Modelle bei Tool-Aufrufen verlangen.
 *
 * Der API-Schluessel steht nur in der .env (GEMINI_API_KEY) und geht als Header
 * x-goog-api-key mit, nie in der URL (sonst landet er in Logs).
 */
@Component
public class GeminiDetectiveModel implements DetectiveModel {

    private static final Logger log = LoggerFactory.getLogger(GeminiDetectiveModel.class);

    static final int MAX_ROUNDS = 6;

    static final String FALLBACK = "Dazu fällt mir gerade nichts Hilfreiches ein. Formuliere deine Frage bitte "
            + "anders – oder hol dir über „Hinweis anfordern“ einen Tipp.";

    static final String BUSY = "Der KI-Detektiv ist gerade ausgelastet. Versuch es in einer Minute noch einmal.";

    private final RestClient http;
    private final ObjectMapper json;
    private final String apiKey;
    private final String model;

    @Autowired
    public GeminiDetectiveModel(RestClient.Builder builder, ObjectMapper json,
                                @Value("${sqldetective.detective.gemini.api-key:}") String apiKey,
                                @Value("${sqldetective.detective.gemini.model}") String model,
                                @Value("${sqldetective.detective.gemini.base-url}") String baseUrl) {
        this(builder.clone().requestFactory(timeouts()).baseUrl(baseUrl).build(), json, apiKey, model);
    }

    private GeminiDetectiveModel(RestClient http, ObjectMapper json, String apiKey, String model) {
        this.http = http;
        this.json = json;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
    }

    /** Fuer Tests: der Builder wird so verwendet, wie er ist (z. B. an MockRestServiceServer gebunden). */
    static GeminiDetectiveModel withBuilder(RestClient.Builder configured, ObjectMapper json, String apiKey,
                                            String model, String baseUrl) {
        return new GeminiDetectiveModel(configured.baseUrl(baseUrl).build(), json, apiKey, model);
    }

    private static JdkClientHttpRequestFactory timeouts() {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(60));
        return factory;
    }

    @Override
    public boolean available() {
        return !apiKey.isEmpty();
    }

    @Override
    public String reply(String systemPrompt, List<Turn> history, String message, ToolBox tools) {
        if (!available()) {
            throw new KiUnavailableException(KiUnavailableException.DEFAULT_MESSAGE);
        }
        ArrayNode contents = json.createArrayNode();
        for (Turn turn : history) {
            contents.add(textContent("assistant".equals(turn.role()) ? "model" : "user", turn.content()));
        }
        contents.add(textContent("user", message));
        ArrayNode declarations = declarations(tools.specs());

        for (int round = 0; round < MAX_ROUNDS; round++) {
            boolean lastRound = round == MAX_ROUNDS - 1;
            JsonNode response = send(request(systemPrompt, contents, declarations, lastRound));

            JsonNode content = response.path("candidates").path(0).path("content");
            if (!content.path("parts").isArray()) {
                log.info("Gemini ohne Antwort: blockReason={}, finishReason={}",
                        response.path("promptFeedback").path("blockReason").asText("-"),
                        response.path("candidates").path(0).path("finishReason").asText("-"));
                return FALLBACK;
            }
            // unveraendert zurueck in den Verlauf, inklusive thoughtSignature
            contents.add(content);

            List<JsonNode> calls = new ArrayList<>();
            StringBuilder text = new StringBuilder();
            for (JsonNode part : content.get("parts")) {
                if (part.has("functionCall")) {
                    calls.add(part.get("functionCall"));
                } else if (part.has("text") && !part.path("thought").asBoolean(false)) {
                    text.append(part.get("text").asText());
                }
            }
            if (calls.isEmpty()) {
                String answer = text.toString().trim();
                return answer.isEmpty() ? FALLBACK : answer;
            }

            ArrayNode results = json.createArrayNode();
            for (JsonNode call : calls) {
                String name = call.path("name").asText();
                JsonNode result = tools.call(name, call.path("args"));
                ObjectNode functionResponse = results.addObject().putObject("functionResponse");
                functionResponse.put("name", name);
                if (call.hasNonNull("id")) {
                    functionResponse.set("id", call.get("id"));
                }
                functionResponse.set("response", result != null && result.isObject() ? result : wrap(result));
            }
            ObjectNode toolTurn = contents.addObject();
            toolTurn.put("role", "user");
            toolTurn.set("parts", results);
        }
        return FALLBACK;
    }

    private ObjectNode request(String systemPrompt, ArrayNode contents, ArrayNode declarations, boolean noTools) {
        ObjectNode body = json.createObjectNode();
        body.putObject("systemInstruction").putArray("parts").addObject().put("text", systemPrompt);
        body.set("contents", contents);
        if (!declarations.isEmpty()) {
            body.putArray("tools").addObject().set("functionDeclarations", declarations);
            body.putObject("toolConfig").putObject("functionCallingConfig").put("mode", noTools ? "NONE" : "AUTO");
        }
        body.putObject("generationConfig").put("maxOutputTokens", 2048);
        return body;
    }

    /** MCP-Tools als functionDeclarations; Tools ohne Parameter bekommen kein Schema. */
    private ArrayNode declarations(List<ToolSpec> specs) {
        ArrayNode list = json.createArrayNode();
        for (ToolSpec spec : specs) {
            ObjectNode declaration = list.addObject();
            declaration.put("name", spec.name());
            declaration.put("description", spec.description());
            JsonNode properties = spec.inputSchema() == null ? null : spec.inputSchema().get("properties");
            if (properties != null && properties.isObject() && !properties.isEmpty()) {
                declaration.set("parametersJsonSchema", spec.inputSchema());
            }
        }
        return list;
    }

    private JsonNode send(ObjectNode body) {
        try {
            JsonNode response = http.post()
                    .uri("/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (response == null) {
                throw new KiUnavailableException(KiUnavailableException.DEFAULT_MESSAGE);
            }
            if (log.isDebugEnabled() && response.has("usageMetadata")) {
                log.debug("Gemini-Verbrauch: {}", response.get("usageMetadata"));
            }
            return response;
        } catch (HttpStatusCodeException e) {
            if (e.getStatusCode().value() == HttpStatus.TOO_MANY_REQUESTS.value()) {
                log.warn("Gemini-Kontingent erschoepft (429)");
                throw new KiUnavailableException(BUSY, e);
            }
            String detail = e.getResponseBodyAsString();
            log.warn("Gemini antwortet mit {}: {}", e.getStatusCode().value(),
                    detail.length() > 500 ? detail.substring(0, 500) : detail);
            throw new KiUnavailableException(KiUnavailableException.DEFAULT_MESSAGE, e);
        } catch (RestClientException e) {
            log.warn("Gemini nicht erreichbar: {}", e.getMessage());
            throw new KiUnavailableException(KiUnavailableException.DEFAULT_MESSAGE, e);
        }
    }

    private ObjectNode textContent(String role, String text) {
        ObjectNode content = json.createObjectNode();
        content.put("role", role);
        content.putArray("parts").addObject().put("text", text);
        return content;
    }

    private ObjectNode wrap(JsonNode value) {
        ObjectNode node = json.createObjectNode();
        node.set("result", value);
        return node;
    }
}
