// Autosave des Editors (SCRUM-36, F105): der angefangene SQL-Text bleibt je
// Spieler und Fall im Browser erhalten. Missionen, Hinweise und Beweise
// speichert das Backend - hier geht es nur um den Editor.

/** Beispielabfrage, wenn für den Fall noch nichts gespeichert ist. */
export const DEFAULT_SQL = 'SELECT * FROM persons;';

/** Spätestens so lange nach der letzten Eingabe wird gespeichert. */
export const DRAFT_DELAY_MS = 500;

/** Der Schlüssel enthält die Benutzer-ID - zwei Spieler am selben Rechner sehen nicht den Text des anderen. */
export function draftKey(userId: number, caseId: string): string {
  return `sqldetective.draft.${userId}.${caseId}`;
}

export function loadDraft(userId: number | undefined, caseId: string): string | null {
  if (userId === undefined) {
    return null;
  }
  try {
    return localStorage.getItem(draftKey(userId, caseId));
  } catch {
    // z. B. gesperrter Speicher im privaten Modus - dann eben ohne Autosave
    return null;
  }
}

export function saveDraft(userId: number | undefined, caseId: string, sql: string): void {
  if (userId === undefined) {
    return;
  }
  try {
    localStorage.setItem(draftKey(userId, caseId), sql);
  } catch {
    // Speicher voll oder gesperrt: das Spiel bleibt bedienbar
  }
}
