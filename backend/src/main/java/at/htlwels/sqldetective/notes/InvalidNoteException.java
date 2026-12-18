package at.htlwels.sqldetective.notes;

/** Die Notiz ist leer oder zu gross (400 VALIDATION). */
public class InvalidNoteException extends RuntimeException {

    public InvalidNoteException(String message) {
        super(message);
    }
}
