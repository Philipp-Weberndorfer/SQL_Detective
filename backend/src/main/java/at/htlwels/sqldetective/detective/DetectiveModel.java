package at.htlwels.sqldetective.detective;

import at.htlwels.sqldetective.detective.DetectiveTools.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Das Sprachmodell hinter dem KI-Detektiv (AE-06). Im Betrieb Gemini
 * ({@link GeminiDetectiveModel}); ein anderer Anbieter braucht nur eine
 * weitere Implementierung dieser Schnittstelle.
 */
public interface DetectiveModel {

    /** Eine fruehere Nachricht im Verlauf; role ist "user" oder "assistant". */
    record Turn(String role, String content) {
    }

    /** Die Tools fuer genau eine Antwort - an Spieler und Fall gebunden. */
    interface ToolBox {

        List<ToolSpec> specs();

        JsonNode call(String name, JsonNode arguments);
    }

    /** Ob ein Modell eingerichtet ist (z. B. ein API-Schluessel vorhanden). */
    boolean available();

    /**
     * Antwort auf die neue Nachricht. Das Modell darf dabei beliebig oft Tools
     * aufrufen, bis es eine Textantwort hat (mit Obergrenze).
     *
     * @throws KiUnavailableException wenn der Dienst nicht antwortet
     */
    String reply(String systemPrompt, List<Turn> history, String message, ToolBox tools);
}
