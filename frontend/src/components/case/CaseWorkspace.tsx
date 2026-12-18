import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiError, api, type CaseDetail, type MissionOutcome, type QueryResult } from '../../api';
import { useAuth } from '../../auth';
import { DEFAULT_SQL, DRAFT_DELAY_MS, loadDraft, saveDraft } from '../../draft';
import ResultTable from '../ResultTable';
import SqlEditor from '../SqlEditor';
import ChatPanel, { openChat } from './ChatPanel';
import ConclusionPanel from './ConclusionPanel';
import EvidenceBoard from './EvidenceBoard';
import ErrorCoach from './ErrorCoach';
import EvidenceOffer from './EvidenceOffer';
import HintPanel from './HintPanel';
import InvestigationPanel from './InvestigationPanel';
import MissionBanner from './MissionBanner';
import MissionFeedback from './MissionFeedback';
import NotebookPanel from './NotebookPanel';
import SaveResultNote from './SaveResultNote';
import SchemaView from './SchemaView';
import TableExplorer from './TableExplorer';

const ERROR_TITLES: Record<string, string> = {
  VALIDATION: 'Abfrage abgewiesen',
  SQL: 'SQL-Fehler',
  TIMEOUT: 'Zeitlimit überschritten',
  NETWORK: 'Keine Verbindung',
};

const isMac = typeof navigator !== 'undefined' && /Mac|iPhone|iPad/.test(navigator.platform);

interface Props {
  detail: CaseDetail;
  onShowBriefing: () => void;
  /** nach einer gelösten Mission: Fortschritt neu laden */
  onProgress: () => void;
}

/**
 * Arbeitsbereich eines Falls: links der Explorer, in der Mitte Editor und
 * Ergebnis. Jede Funktion ist eine eigene Komponente, die hier nur
 * eingebunden wird.
 */
export default function CaseWorkspace({ detail, onShowBriefing, onProgress }: Props) {
  const { user, sessionExpired } = useAuth();
  const userId = user?.id;
  const [sql, setSql] = useState(() => loadDraft(userId, detail.id) ?? DEFAULT_SQL);

  // Autosave (SCRUM-36): kurz nach der letzten Eingabe speichern, ohne Knopf.
  // Beim Verlassen des Falls wird ein noch ausstehender Stand sofort gespeichert.
  const latestSql = useRef(sql);
  const dirty = useRef(false);
  useEffect(() => {
    if (latestSql.current === sql) {
      return;
    }
    latestSql.current = sql;
    dirty.current = true;
    const timer = window.setTimeout(() => {
      saveDraft(userId, detail.id, sql);
      dirty.current = false;
    }, DRAFT_DELAY_MS);
    return () => window.clearTimeout(timer);
  }, [sql, userId, detail.id]);
  useEffect(
    () => () => {
      if (dirty.current) {
        saveDraft(userId, detail.id, latestSql.current);
      }
    },
    [userId, detail.id],
  );
  const [result, setResult] = useState<QueryResult | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [running, setRunning] = useState(false);
  const [table, setTable] = useState<string | null>(null);
  const [outcome, setOutcome] = useState<MissionOutcome | null>(null);
  /** zählt hoch, wenn sich die gesicherten Beweise ändern - das Evidence Board lädt dann neu */
  const [boardVersion, setBoardVersion] = useState(0);
  const bumpBoard = useCallback(() => setBoardVersion((v) => v + 1), []);
  /** zählt jede ausgeführte Abfrage - Fehlversuche können die Lösung freischalten */
  const [queryCount, setQueryCount] = useState(0);
  /** zählt hoch, wenn der Error Coach etwas in den Chatverlauf geschrieben hat */
  const [chatVersion, setChatVersion] = useState(0);
  const bumpChat = useCallback(() => setChatVersion((v) => v + 1), []);
  /** die Abfrage, die das angezeigte Ergebnis geliefert hat (für „Als Notiz speichern“) */
  const [resultSql, setResultSql] = useState('');
  /** zählt hoch, wenn ein Ergebnis als Notiz gespeichert wurde - das Notizbuch lädt dann neu */
  const [notebookVersion, setNotebookVersion] = useState(0);
  const bumpNotebook = useCallback(() => setNotebookVersion((v) => v + 1), []);

  // Fallabschluss (SCRUM-60): Beweise werden auf dem Evidence Board angekreuzt
  const [concluding, setConcluding] = useState(false);
  const [selectedEvidence, setSelectedEvidence] = useState<string[]>([]);
  const [maxEvidence, setMaxEvidence] = useState(0);
  const toggleEvidence = useCallback((id: string) => {
    setSelectedEvidence((current) => (current.includes(id) ? current.filter((e) => e !== id) : [...current, id]));
  }, []);
  const solved = detail.status === 'SOLVED';

  const run = useCallback(async () => {
    if (running || !sql.trim()) {
      return;
    }
    setRunning(true);
    setError(null);
    setOutcome(null);
    try {
      const r = await api.runQuery(detail.id, sql);
      setResult(r);
      setResultSql(sql);
      setOutcome(r.mission ?? null);
      if (r.mission?.solved) {
        onProgress();
        bumpBoard();
      }
    } catch (err) {
      const apiError = err instanceof ApiError ? err : new ApiError('Unerwarteter Fehler.', 'UNKNOWN', 0);
      if (apiError.status === 401) {
        sessionExpired();
        return;
      }
      setResult(null);
      setError(apiError);
    } finally {
      setRunning(false);
      setQueryCount((n) => n + 1);
    }
  }, [running, sql, detail.id, sessionExpired, onProgress, bumpBoard]);

  return (
    <div className="workspace-page">
      <div className="case-header">
        <h1>
          <span className="case-number">#{detail.number}</span> {detail.title}
        </h1>
        <div className="case-actions">
          <button type="button" onClick={openChat}>
            KI-Detektiv fragen
          </button>
          <button type="button" className="secondary" onClick={onShowBriefing}>
            Briefing
          </button>
        </div>
      </div>

      <div className="workspace has-side">
        <div className="workspace-left">
          <TableExplorer caseId={detail.id} selected={table} onSelect={setTable} />
          {table && <SchemaView caseId={detail.id} table={table} onSelect={setTable} />}
        </div>

        <section className="workspace-main" aria-label="SQL-Editor und Ergebnis">
          {solved && !concluding && (
            <section className="mission-banner done" aria-label="Fallstatus">
              <p className="mission-title">✓ Diesen Fall hast du gelöst.</p>
              <Link to="/faelle">Zur Fallübersicht</Link>
            </section>
          )}
          {!solved && !concluding && (
            <MissionBanner
              missions={detail.missions}
              whenAllSolved={
                <button type="button" onClick={() => setConcluding(true)}>
                  Fall abschließen
                </button>
              }
            />
          )}
          {!solved && !concluding && detail.currentMissionId && (
            <HintPanel caseId={detail.id} missionId={detail.currentMissionId} refreshKey={queryCount} />
          )}
          {concluding && (
            <ConclusionPanel
              caseId={detail.id}
              selectedEvidence={selectedEvidence}
              onMaxEvidence={setMaxEvidence}
              onSolved={onProgress}
              onCancel={() => {
                setConcluding(false);
                setSelectedEvidence([]);
              }}
            />
          )}
          <SqlEditor value={sql} onChange={setSql} onRun={run} />

          <div className="toolbar">
            <button type="button" onClick={run} disabled={running || !sql.trim()}>
              {running ? 'Läuft …' : 'Ausführen'}
            </button>
            <span className="muted">oder {isMac ? '⌘' : 'Strg'} + Enter</span>
            {running && (
              <span className="spinner" role="status" aria-label="Abfrage läuft">
                Abfrage läuft …
              </span>
            )}
          </div>

          {error && (
            <div className="error-box" role="alert">
              <strong>{ERROR_TITLES[error.type] ?? 'Fehler'}</strong>
              <pre>{error.message}</pre>
              {(error.type === 'SQL' || error.type === 'VALIDATION') && (
                <ErrorCoach key={queryCount} caseId={detail.id} onExplained={bumpChat} />
              )}
            </div>
          )}

          {outcome && !error && <MissionFeedback outcome={outcome} />}
          {outcome?.evidence && !error && (
            <EvidenceOffer
              key={outcome.evidence.id}
              caseId={detail.id}
              evidence={outcome.evidence}
              onSecured={bumpBoard}
            />
          )}

          {result && !error && <ResultTable result={result} />}
          {result && !error && (
            <SaveResultNote
              key={queryCount}
              caseId={detail.id}
              sql={resultSql}
              result={result}
              onSaved={bumpNotebook}
            />
          )}
        </section>

        <aside className="workspace-side">
          <InvestigationPanel goal={detail.goal} missions={detail.missions} />
          <ChatPanel caseId={detail.id} refreshKey={chatVersion} />
          <NotebookPanel caseId={detail.id} version={notebookVersion} onUseQuery={setSql} />
          <EvidenceBoard
            caseId={detail.id}
            version={boardVersion}
            onSecured={bumpBoard}
            selection={
              concluding && !solved
                ? { selected: selectedEvidence, max: maxEvidence, onToggle: toggleEvidence }
                : undefined
            }
          />
        </aside>
      </div>
    </div>
  );
}
