// Zugriff auf das Backend. Alle Aufrufe gehen an /api auf demselben Ursprung
// (Vite-Proxy bzw. nginx), damit das Sitzungs-Cookie automatisch mitgeht.

export interface User {
  id: number;
  username: string;
  email: string;
  role: string;
}

/** Ein Beweisstück; text ist null, solange es nicht gefunden wurde. */
export interface EvidenceView {
  id: string;
  title: string;
  text: string | null;
  state: 'SECURED' | 'FOUND' | 'OPEN';
}

/** Das Evidence Board: alle Beweise des Falls und wie viele gesichert sind. */
export interface EvidenceBoardData {
  items: EvidenceView[];
  secured: number;
  total: number;
}

/** Das Finale: Frage und Antworten – ohne richtige Antwort. */
export interface ConclusionView {
  question: string;
  options: string[];
  maxEvidence: number;
  solved: boolean;
}

/** Ergebnis der Beweisführung. */
export interface ConclusionResult {
  solved: boolean;
  message: string;
  missionsSolved: number;
  missionsTotal: number;
  evidenceSecured: number;
  evidenceTotal: number;
  /** Bonus für die richtige Schlussfolgerung, nur beim ersten Lösen */
  xpEarned?: number;
  /** das neue Level, wenn der Bonus zu einem Aufstieg geführt hat */
  newLevel?: number | null;
}

/** Ergebnis der automatischen Missionsprüfung – verrät bei Fehlversuchen nichts über die Lösung. */
export interface MissionOutcome {
  missionId: string;
  solved: boolean;
  nextMissionId: string | null;
  allSolved: boolean;
  /** das Beweisstück, das die gelöste Mission freischaltet */
  evidence?: EvidenceView | null;
  /** XP für diese Abfrage – nur beim ersten Lösen einer Mission, sonst 0 */
  xpEarned?: number;
  /** das neue Level, wenn der Spieler damit aufgestiegen ist */
  newLevel?: number | null;
}

/** XP, Level und gelöste Fälle des angemeldeten Spielers (GET /api/me/summary). */
export interface PlayerSummary {
  username: string;
  displayName: string | null;
  memberSince: string;
  xp: number;
  level: number;
  /** ab so vielen XP gilt das aktuelle Level */
  levelStartXp: number;
  /** ab so vielen XP beginnt das nächste Level, null auf dem höchsten */
  nextLevelXp: number | null;
  solvedCases: { caseId: string; number: string; title: string; solvedAt: string | null; xp: number }[];
  casesTotal: number;
}

export interface QueryResult {
  columns: string[];
  rows: unknown[][];
  rowCount: number;
  truncated: boolean;
  durationMs: number;
  /** null, wenn es nichts zu prüfen gab */
  mission?: MissionOutcome | null;
}

export type CaseStatus = 'LOCKED' | 'AVAILABLE' | 'IN_PROGRESS' | 'SOLVED';

/** Eine Zeile der Fallübersicht. */
export interface CaseSummary {
  id: string;
  number: string;
  title: string;
  difficulty: number;
  focus: string[];
  status: CaseStatus;
}

/** Ein Fall mit dem Fortschritt des angemeldeten Spielers. */
export interface CaseDetail {
  id: string;
  number: string;
  title: string;
  difficulty: number;
  briefing: string;
  goal: string;
  status: CaseStatus;
  currentMissionId: string | null;
  solvedMissionIds: string[];
  missions: MissionView[];
}

/** Eine Mission mit Nummer, Frage und Zustand – ohne Lösung. */
export interface MissionView {
  id: string;
  number: number;
  title: string;
  /** was ausgegeben werden soll, z. B. „Vor- und Nachname“ */
  output: string | null;
  state: 'SOLVED' | 'CURRENT' | 'LOCKED';
}

/** Eine Tabelle des Falls im Database Explorer. */
export interface TableSummary {
  name: string;
  rowCount: number;
}

/** Aufbau einer Tabelle mit Schlüsseln. */
export interface TableDetail {
  name: string;
  rowCount: number;
  columns: {
    name: string;
    type: string;
    primaryKey: boolean;
    notNull: boolean;
    references: { table: string; column: string } | null;
  }[];
}

/** Eine erhaltene Hinweisstufe. */
export interface HintView {
  level: number;
  text: string;
}

/** Hinweise zur offenen Mission – die Lösung nur, wenn der Spieler sie schon angefordert hat. */
export interface HintState {
  missionId: string | null;
  missionNumber: number | null;
  hints: HintView[];
  totalLevels: number;
  nextLevel: number | null;
  failedAttempts: number;
  requiredFailedAttempts: number;
  solutionAvailable: boolean;
  revealedSolution: string | null;
  /** so viele XP bringt die Mission mit den bisherigen Hinweisen noch */
  xpNow?: number;
  /** so viele XP nach dem nächsten Hinweis, null wenn es keinen mehr gibt */
  xpAfterNext?: number | null;
  /** so viele XP nach der Komplettlösung */
  xpWithSolution?: number;
}

/** Eine Nachricht im Chat mit dem KI-Detektiv. */
export interface ChatMessage {
  role: 'user' | 'assistant';
  content: string;
  createdAt: string;
}

/** Chatverlauf im Fall, Tageslimit und ob der Detektiv erreichbar ist. */
export interface ChatView {
  messages: ChatMessage[];
  dailyLimit: number;
  remainingToday: number;
  available: boolean;
}

export interface ChatReply {
  reply: ChatMessage;
  remainingToday: number;
}

/** Erklärung des AI SQL Error Coach zur letzten fehlgeschlagenen Abfrage. */
export interface ErrorExplanation {
  reply: ChatMessage;
  remainingToday: number;
  errorCategory: string | null;
}

/** Momentaufnahme eines Ergebnisses in einer Notiz: Spalten und höchstens 20 Zeilen (SCRUM-54). */
export interface LinkedResult {
  columns: string[];
  rows: unknown[][];
  truncated: boolean;
}

/** Eine eigene Notiz im Detective Notebook (SCRUM-53), optional mit Abfrage und Ergebnis (SCRUM-54). */
export interface Note {
  id: number;
  text: string;
  linkedQuery?: string | null;
  linkedResult?: LinkedResult | null;
  createdAt: string;
}

/** Neue Notiz - Text, Abfrage oder beides. */
export interface NoteInput {
  text: string;
  linkedQuery?: string;
  linkedResult?: LinkedResult;
}

/** Fehler mit der lesbaren Meldung aus dem Backend (ApiError). */
export class ApiError extends Error {
  constructor(
    message: string,
    readonly type: string,
    readonly status: number,
  ) {
    super(message);
  }
}

/** Das Backend legt das CSRF-Token im Cookie XSRF-TOKEN ab. */
function csrfToken(): string | undefined {
  const cookie = document.cookie.split('; ').find((c) => c.startsWith('XSRF-TOKEN='));
  return cookie ? decodeURIComponent(cookie.substring('XSRF-TOKEN='.length)) : undefined;
}

async function request<T>(method: string, path: string, body?: unknown, retried = false): Promise<T> {
  const headers: Record<string, string> = {};
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  const token = csrfToken();
  if (method !== 'GET' && token) {
    headers['X-XSRF-TOKEN'] = token;
  }

  let response: Response;
  try {
    response = await fetch(path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      credentials: 'same-origin',
    });
  } catch {
    throw new ApiError('Der Server ist nicht erreichbar. Läuft das Backend?', 'NETWORK', 0);
  }

  // Fehlte das CSRF-Cookie noch, hat das Backend es mit dieser Antwort gesetzt.
  if (response.status === 403 && !token && !retried) {
    return request<T>(method, path, body, true);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const data = await response.json().catch(() => null);
  if (!response.ok) {
    throw new ApiError(data?.message ?? `Unerwarteter Fehler (${response.status}).`, data?.type ?? 'UNKNOWN', response.status);
  }
  return data as T;
}

export const api = {
  me: () => request<User>('GET', '/api/auth/me'),
  summary: () => request<PlayerSummary>('GET', '/api/me/summary'),
  login: (username: string, password: string) => request<User>('POST', '/api/auth/login', { username, password }),
  register: (username: string, email: string, password: string) =>
    request<User>('POST', '/api/auth/register', { username, email, password }),
  logout: () => request<void>('POST', '/api/auth/logout'),
  runQuery: (caseId: string, sql: string) => request<QueryResult>('POST', '/api/queries', { caseId, sql }),
  cases: () => request<CaseSummary[]>('GET', '/api/cases'),
  /** zuletzt bearbeiteter Fall in Arbeit, undefined wenn keiner (204) - SCRUM-35 */
  lastCase: () => request<CaseSummary | undefined>('GET', '/api/cases/last'),
  caseDetail: (caseId: string) => request<CaseDetail>('GET', `/api/cases/${caseId}`),
  startCase: (caseId: string) => request<CaseDetail>('POST', `/api/cases/${caseId}/start`),
  tables: (caseId: string) => request<TableSummary[]>('GET', `/api/cases/${caseId}/tables`),
  table: (caseId: string, table: string) =>
    request<TableDetail>('GET', `/api/cases/${caseId}/tables/${encodeURIComponent(table)}`),
  evidence: (caseId: string) => request<EvidenceBoardData>('GET', `/api/cases/${caseId}/evidence`),
  conclusion: (caseId: string) => request<ConclusionView>('GET', `/api/cases/${caseId}/conclusion`),
  submitConclusion: (caseId: string, answer: string, evidenceIds: string[]) =>
    request<ConclusionResult>('POST', `/api/cases/${caseId}/conclusion`, { answer, evidenceIds }),
  secureEvidence: (caseId: string, evidenceId: string) =>
    request<EvidenceView>('POST', `/api/cases/${caseId}/evidence/${encodeURIComponent(evidenceId)}`),
  hints: (caseId: string) => request<HintState>('GET', `/api/cases/${caseId}/hints`),
  requestHint: (caseId: string) => request<HintView>('POST', `/api/cases/${caseId}/hints`),
  revealSolution: (caseId: string) =>
    request<HintState>('POST', `/api/cases/${caseId}/hints/solution`, { confirmed: true }),
  chat: (caseId: string) => request<ChatView>('GET', `/api/cases/${caseId}/chat`),
  sendChat: (caseId: string, message: string) =>
    request<ChatReply>('POST', `/api/cases/${caseId}/chat`, { message }),
  explainError: (caseId: string) => request<ErrorExplanation>('POST', `/api/cases/${caseId}/chat/explain-error`),
  notes: (caseId: string) => request<Note[]>('GET', `/api/cases/${caseId}/notes`),
  createNote: (caseId: string, note: NoteInput) => request<Note>('POST', `/api/cases/${caseId}/notes`, note),
  deleteNote: (caseId: string, noteId: number) => request<void>('DELETE', `/api/cases/${caseId}/notes/${noteId}`),
};
