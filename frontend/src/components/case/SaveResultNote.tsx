import { useState, type FormEvent } from 'react';
import { ApiError, api, type QueryResult } from '../../api';
import { NOTE_MAX_LENGTH } from './NotebookPanel';

/** So viele Zeilen kommen in die Momentaufnahme, wie im Backend (NotesController.MAX_ROWS). */
export const NOTE_MAX_ROWS = 20;

interface Props {
  caseId: string;
  /** die Abfrage, die dieses Ergebnis geliefert hat - nicht der aktuelle Editor-Text */
  sql: string;
  result: QueryResult;
  onSaved: () => void;
}

/**
 * „Als Notiz speichern“ unter einem Ergebnis (SCRUM-54, F38): Abfrage und
 * Momentaufnahme des Ergebnisses landen im Notizbuch, auf Wunsch mit Text.
 */
export default function SaveResultNote({ caseId, sql, result, onSaved }: Props) {
  const [open, setOpen] = useState(false);
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function save(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await api.createNote(caseId, {
        text,
        linkedQuery: sql,
        linkedResult: {
          columns: result.columns,
          rows: result.rows.slice(0, NOTE_MAX_ROWS),
          truncated: result.truncated || result.rows.length > NOTE_MAX_ROWS,
        },
      });
      setSaved(true);
      setOpen(false);
      onSaved();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Die Notiz konnte nicht gespeichert werden.');
    } finally {
      setBusy(false);
    }
  }

  if (saved) {
    return (
      <p className="save-note muted" role="status">
        Im Notizbuch gespeichert.
      </p>
    );
  }
  if (!open) {
    return (
      <div className="save-note">
        <button type="button" className="secondary small" onClick={() => setOpen(true)}>
          Als Notiz speichern
        </button>
      </div>
    );
  }
  return (
    <form className="save-note save-note-form" onSubmit={save}>
      <label htmlFor="result-note-text">Notiz zum Ergebnis (optional)</label>
      <input
        id="result-note-text"
        type="text"
        value={text}
        maxLength={NOTE_MAX_LENGTH}
        placeholder="z. B. Besitzerin von NB-042"
        onChange={(e) => setText(e.target.value)}
      />
      <div className="save-note-actions">
        <button type="submit" className="small" disabled={busy}>
          Speichern
        </button>
        <button type="button" className="secondary small" onClick={() => setOpen(false)} disabled={busy}>
          Abbrechen
        </button>
      </div>
      {error && <p className="muted">{error}</p>}
    </form>
  );
}
