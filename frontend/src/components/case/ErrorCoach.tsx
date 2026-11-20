import { useState } from 'react';
import { ApiError, api } from '../../api';
import InlineCode from './InlineCode';

interface Props {
  caseId: string;
  /** nach einer Erklärung - der Chat lädt dann neu, weil sie dort auch erscheint */
  onExplained: () => void;
}

/**
 * AI SQL Error Coach (F63, F64): erklärt auf Wunsch die letzte fehlgeschlagene
 * Abfrage, ohne die korrigierte Abfrage zu verraten. Ohne KI-Dienst bleibt die
 * normale Fehlermeldung stehen, nur ein kurzer Hinweis kommt dazu.
 */
export default function ErrorCoach({ caseId, onExplained }: Props) {
  const [explanation, setExplanation] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [note, setNote] = useState<string | null>(null);

  async function explain() {
    setBusy(true);
    setNote(null);
    try {
      const r = await api.explainError(caseId);
      setExplanation(r.reply.content);
      onExplained();
    } catch (err) {
      setNote(err instanceof ApiError ? err.message : 'Der KI-Detektiv ist gerade nicht erreichbar.');
    } finally {
      setBusy(false);
    }
  }

  if (explanation) {
    return (
      <div className="coach">
        <span className="coach-author">KI-Detektiv</span>
        <p>
          <InlineCode text={explanation} />
        </p>
      </div>
    );
  }
  return (
    <div className="coach-actions">
      <button type="button" className="secondary small" onClick={explain} disabled={busy}>
        {busy ? 'Der Detektiv sieht nach …' : 'Fehler erklären lassen'}
      </button>
      {note && <p className="coach-note">{note}</p>}
    </div>
  );
}
