package at.htlwels.sqldetective.notes;

/**
 * Die Notiz gibt es nicht - oder sie gehoert einem anderen Spieler. Beides
 * ergibt 404, damit niemand fremde Notiz-IDs ausprobieren kann.
 */
public class NoteNotFoundException extends RuntimeException {

    public NoteNotFoundException(long noteId) {
        super("Die Notiz " + noteId + " gibt es nicht.");
    }
}
