import { useEffect, useState, type FormEvent } from 'react';
import { ApiError, api, type LinkedResult, type Note } from '../../api';

/** Höchstlänge einer Notiz, wie im Backend (NotesController.MAX_LENGTH). */
export const NOTE_MAX_LENGTH = 2000;

interface Props {
  caseId: string;
  /** zählt hoch, wenn anderswo eine Notiz angelegt wurde - die Liste lädt dann neu */
  version?: number;
  /** „Abfrage übernehmen“: setzt den SQL-Text einer Notiz in den Editor (SCRUM-54) */
  onUseQuery?: (sql: string) => void;
}

/** Die gespeicherte Momentaufnahme als kleine Tabelle - sie ändert sich nicht mehr. */
function NoteResult({ result }: { result: LinkedResult }) {
  return (
    <div className="note-result">
      <div className="table-scroll">
        <table>
          <thead>
            <tr>
              {result.columns.map((col, i) => (
                <th key={i}>{col}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {result.rows.map((row, r) => (
              <tr key={r}>
                {row.map((cell, c) => (
                  <td key={c}>{cell === null ? <span className="null">NULL</span> : String(cell)}</td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {result.rows.length === 0 && <p className="muted">Keine Zeilen.</p>}
      {result.truncated && <p className="muted">gekürzt – nur die ersten {result.rows.length} Zeilen</p>}
    </div>
  );
}

function formatTime(iso: string): string {
  const date = new Date(iso);
  return Number.isNaN(date.getTime())
    ? iso
    : date.toLocaleString('de-AT', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
}

/**
 * Detective Notebook (SCRUM-53, F36, F37): eigene Notizen zum Fall, neueste
 * zuerst. Die Notizen liegen im Backend - sie bleiben nach Neuladen und
 * erneutem Login erhalten. Der KI-Detektiv sieht sie nicht.
 */
export default function NotebookPanel({ caseId, version = 0, onUseQuery }: Props) {
  const [notes, setNotes] = useState<Note[] | null>(null);
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    api
      .notes(caseId)
      .then((n) => active && setNotes(n))
      .catch((err) => active && setError(err instanceof ApiError ? err.message : 'Das Notizbuch konnte nicht geladen werden.'));
    return () => {
      active = false;
    };
  }, [caseId, version]);

  async function add(event: FormEvent) {
    event.preventDefault();
    if (!text.trim() || busy) {
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const note = await api.createNote(caseId, { text });
      setNotes((current) => [note, ...(current ?? [])]);
      setText('');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Die Notiz konnte nicht gespeichert werden.');
    } finally {
      setBusy(false);
    }
  }

  async function remove(note: Note) {
    if (!window.confirm('Diese Notiz wirklich löschen?')) {
      return;
    }
    setError(null);
    try {
      await api.deleteNote(caseId, note.id);
      setNotes((current) => (current ?? []).filter((n) => n.id !== note.id));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Die Notiz konnte nicht gelöscht werden.');
    }
  }

  return (
    <section className="panel notebook" aria-labelledby="notebook-title">
      <h2 id="notebook-title">Notizbuch</h2>

      <form className="notebook-form" onSubmit={add}>
        <label htmlFor="note-text" className="visually-hidden">
          Neue Notiz
        </label>
        <textarea
          id="note-text"
          rows={3}
          value={text}
          maxLength={NOTE_MAX_LENGTH}
          placeholder="Was hast du herausgefunden?"
          onChange={(e) => setText(e.target.value)}
        />
        <div className="notebook-actions">
          <span className="muted">
            {text.length} / {NOTE_MAX_LENGTH}
          </span>
          <button type="submit" className="secondary small" disabled={busy || !text.trim()}>
            Notiz speichern
          </button>
        </div>
      </form>

      {error && <p className="muted">{error}</p>}
      {!notes && !error && <p className="muted">Lade …</p>}
      {notes && notes.length === 0 && <p className="muted">Noch keine Notizen.</p>}
      {notes && notes.length > 0 && (
        <ul className="note-list">
          {notes.map((n) => (
            <li key={n.id} className="note">
              {n.text && <p className="note-text">{n.text}</p>}
              {n.linkedQuery && (
                <div className="note-linked">
                  <pre className="note-query">{n.linkedQuery}</pre>
                  {n.linkedResult && <NoteResult result={n.linkedResult} />}
                  {onUseQuery && (
                    <button type="button" className="link-button" onClick={() => onUseQuery(n.linkedQuery!)}>
                      Abfrage übernehmen
                    </button>
                  )}
                </div>
              )}
              <div className="note-meta">
                <span className="muted">{formatTime(n.createdAt)}</span>
                <button
                  type="button"
                  className="link-button"
                  onClick={() => remove(n)}
                  aria-label={`Notiz löschen: ${n.text || n.linkedQuery}`}
                >
                  Löschen
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
