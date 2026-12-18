import { useEffect, useState } from 'react';
import { ApiError, api, type HintState } from '../../api';

/** Was die Stufen bedeuten (F58–F61). */
const LEVEL_NAMES: Record<number, string> = {
  1: 'Denkanstoß',
  2: 'Konkrete Tabelle',
  3: 'SQL-Konzept',
  4: 'Abfragegerüst',
};

const levelName = (level: number) => LEVEL_NAMES[level] ?? `Stufe ${level}`;

interface Props {
  caseId: string;
  /** offene Mission – wechselt sie, lädt das Panel neu */
  missionId: string;
  /** zählt nach jeder Abfrage hoch, weil Fehlversuche die Lösung freischalten können */
  refreshKey: number;
}

/**
 * Gestuftes Hinweissystem zur offenen Mission (F58–F62). Die nächste Stufe
 * gibt es erst nach der vorherigen; die Komplettlösung erst nach allen Stufen
 * und mehreren Fehlversuchen – und nur nach Rückfrage. Funktioniert ohne KI.
 */
export default function HintPanel({ caseId, missionId, refreshKey }: Props) {
  const [state, setState] = useState<HintState | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    api
      .hints(caseId)
      .then((s) => active && setState(s))
      .catch((err) => active && setError(err instanceof ApiError ? err.message : 'Die Hinweise konnten nicht geladen werden.'));
    return () => {
      active = false;
    };
  }, [caseId, missionId, refreshKey]);

  async function requestHint() {
    setBusy(true);
    setError(null);
    try {
      await api.requestHint(caseId);
      setState(await api.hints(caseId));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Der Hinweis konnte nicht geladen werden.');
    } finally {
      setBusy(false);
    }
  }

  async function revealSolution() {
    if (!window.confirm('Willst du die Lösung wirklich sehen? Ohne sie lernst du mehr.')) {
      return;
    }
    setBusy(true);
    setError(null);
    try {
      setState(await api.revealSolution(caseId));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Die Lösung konnte nicht geladen werden.');
    } finally {
      setBusy(false);
    }
  }

  if (!state || !state.missionId) {
    return error ? <p className="muted">{error}</p> : null;
  }

  const allReceived = state.nextLevel === null;
  return (
    <section className="hint-panel" aria-label="Hinweise">
      <div className="hint-head">
        <h2>Hinweise</h2>
        <span className="muted">
          {state.hints.length} von {state.totalLevels} erhalten
        </span>
      </div>
      {state.xpNow !== undefined && !state.revealedSolution && (
        <p className="hint-xp muted">Diese Mission bringt dir noch {state.xpNow} XP.</p>
      )}

      {state.hints.length > 0 && (
        <ol className="hint-list">
          {state.hints.map((h) => (
            <li key={h.level}>
              <span className="hint-level">{levelName(h.level)}</span>
              <span className="hint-text">{h.text}</span>
            </li>
          ))}
        </ol>
      )}

      {!allReceived && (
        <button type="button" className="secondary small" onClick={requestHint} disabled={busy}>
          Hinweis anfordern: {levelName(state.nextLevel!)}
          {state.xpAfterNext != null && ` – danach noch ${state.xpAfterNext} XP`}
        </button>
      )}

      {allReceived && !state.revealedSolution && (
        state.solutionAvailable ? (
          <button type="button" className="secondary small" onClick={revealSolution} disabled={busy}>
            Lösung anzeigen
            {state.xpWithSolution !== undefined && ` – danach noch ${state.xpWithSolution} XP`}
          </button>
        ) : (
          <p className="hint-note muted">
            Die Lösung gibt es nach {state.requiredFailedAttempts} Fehlversuchen (bisher {state.failedAttempts}).
          </p>
        )
      )}

      {state.revealedSolution && (
        <div className="hint-solution">
          <span className="hint-level">Lösung</span>
          <pre>{state.revealedSolution}</pre>
        </div>
      )}

      {error && <p className="muted">{error}</p>}
    </section>
  );
}
