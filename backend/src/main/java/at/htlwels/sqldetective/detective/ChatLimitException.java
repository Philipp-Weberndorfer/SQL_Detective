package at.htlwels.sqldetective.detective;

/** Das Tageslimit an Chatnachrichten ist erreicht (429 LIMIT, AE-06). */
public class ChatLimitException extends RuntimeException {

    public ChatLimitException(int limit) {
        super("Du hast heute schon " + limit + " Nachrichten an den KI-Detektiv geschickt. "
                + "Morgen geht es weiter – bis dahin helfen dir die Hinweise.");
    }
}
