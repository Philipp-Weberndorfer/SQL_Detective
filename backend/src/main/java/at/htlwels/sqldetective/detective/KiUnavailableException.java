package at.htlwels.sqldetective.detective;

/**
 * Der KI-Detektiv kann gerade nicht antworten: kein API-Schluessel, Dienst
 * ausgefallen, Kontingent erschoepft. Das Spiel bleibt bedienbar (503 KI_UNAVAILABLE).
 */
public class KiUnavailableException extends RuntimeException {

    public static final String DEFAULT_MESSAGE = "Der KI-Detektiv ist gerade nicht erreichbar.";

    public KiUnavailableException(String message) {
        super(message);
    }

    public KiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
