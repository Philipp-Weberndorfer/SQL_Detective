import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react';
import { ApiError, api, type ChatMessage, type ChatView } from '../../api';
import { useAuth } from '../../auth';
import InlineCode from './InlineCode';

const STUCK = 'Ich komme nicht weiter.';

export const CHAT_SECTION_ID = 'ki-detektiv';
export const CHAT_INPUT_ID = 'ki-detektiv-eingabe';

/** Springt zum Chat und setzt den Cursor ins Eingabefeld - für den Knopf im Fallkopf. */
export function openChat() {
  document.getElementById(CHAT_SECTION_ID)?.scrollIntoView?.({ behavior: 'smooth', block: 'start' });
  document.getElementById(CHAT_INPUT_ID)?.focus({ preventScroll: true });
}

interface Props {
  caseId: string;
  /** zählt hoch, wenn anderswo etwas in den Verlauf geschrieben wurde (Error Coach) */
  refreshKey?: number;
}

/**
 * Chat mit dem KI-Detektiv (F55–F57). Der Verlauf bleibt je Fall erhalten.
 * Fällt der Dienst aus, bleibt der Rest des Spiels bedienbar – nur hier
 * erscheint eine Meldung.
 */
export default function ChatPanel({ caseId, refreshKey = 0 }: Props) {
  const { sessionExpired } = useAuth();
  const [view, setView] = useState<ChatView | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [draft, setDraft] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const logRef = useRef<HTMLOListElement>(null);

  useEffect(() => {
    let active = true;
    api
      .chat(caseId)
      .then((v) => {
        if (active) {
          setView(v);
          setMessages(v.messages);
        }
      })
      .catch((err) => {
        if (!active) return;
        if (err instanceof ApiError && err.status === 401) {
          sessionExpired();
        } else {
          setError(err instanceof ApiError ? err.message : 'Der Chat konnte nicht geladen werden.');
        }
      });
    return () => {
      active = false;
    };
  }, [caseId, sessionExpired, refreshKey]);

  // neueste Nachricht sichtbar halten
  useEffect(() => {
    const log = logRef.current;
    if (log) {
      log.scrollTop = log.scrollHeight;
    }
  }, [messages, busy]);

  async function send(text: string) {
    const message = text.trim();
    if (!message || busy) {
      return;
    }
    setBusy(true);
    setError(null);
    setDraft('');
    setMessages((m) => [...m, { role: 'user', content: message, createdAt: new Date().toISOString() }]);
    try {
      const r = await api.sendChat(caseId, message);
      setMessages((m) => [...m, r.reply]);
      setView((v) => (v ? { ...v, remainingToday: r.remainingToday } : v));
    } catch (err) {
      // die Nachricht wurde nicht gespeichert - zurück ins Eingabefeld
      setMessages((m) => m.slice(0, -1));
      setDraft(message);
      if (err instanceof ApiError && err.status === 401) {
        sessionExpired();
        return;
      }
      setError(err instanceof ApiError ? err.message : 'Der KI-Detektiv ist gerade nicht erreichbar.');
    } finally {
      setBusy(false);
    }
  }

  function submit(e: FormEvent) {
    e.preventDefault();
    send(draft);
  }

  /** Enter schickt ab, Umschalt+Enter macht eine neue Zeile. */
  function onKeyDown(e: KeyboardEvent<HTMLTextAreaElement>) {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      send(draft);
    }
  }

  return (
    <section className="panel chat" id={CHAT_SECTION_ID} aria-labelledby="chat-title">
      <h2 id="chat-title">KI-Detektiv</h2>
      {!view && !error && <p className="muted">Lade …</p>}
      {view && !view.available && (
        <p className="notice">
          Der KI-Detektiv ist gerade nicht erreichbar. Hinweise bekommst du trotzdem unter der Mission.
        </p>
      )}

      {view && (messages.length > 0 || busy) && (
        <ol className="chat-log" ref={logRef}>
          {messages.map((m, i) => (
            <li key={i} className={`chat-msg ${m.role}`}>
              <span className="chat-author">{m.role === 'user' ? 'Du' : 'Detektiv'}</span>
              <p>
                <InlineCode text={m.content} />
              </p>
            </li>
          ))}
          {busy && (
            <li className="chat-msg assistant pending">
              <span className="spinner" role="status" aria-label="Der Detektiv denkt nach">
                Der Detektiv denkt nach …
              </span>
            </li>
          )}
        </ol>
      )}
      {view?.available && messages.length === 0 && !busy && (
        <p className="muted chat-empty">Frag mich, wenn du nicht weiterkommst. Die Lösung verrate ich nicht – aber ich helfe dir, sie zu finden.</p>
      )}

      {error && (
        <p className="chat-error" role="alert">
          {error}
        </p>
      )}

      {view?.available && (
        <form className="chat-form" onSubmit={submit}>
          <textarea
            id={CHAT_INPUT_ID}
            aria-label="Nachricht an den KI-Detektiv"
            value={draft}
            onChange={(e) => setDraft(e.target.value)}
            onKeyDown={onKeyDown}
            rows={2}
            maxLength={1000}
            placeholder="Deine Frage …"
          />
          <div className="chat-actions">
            <button type="button" className="secondary small" onClick={() => send(STUCK)} disabled={busy}>
              Ich komme nicht weiter
            </button>
            <button type="submit" className="small" disabled={busy || !draft.trim()}>
              Senden
            </button>
          </div>
          <p className="chat-limit muted">
            Noch {view.remainingToday} von {view.dailyLimit} Nachrichten heute
          </p>
        </form>
      )}
    </section>
  );
}
