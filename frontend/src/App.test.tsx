import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { ApiError, api, type CaseDetail, type CaseSummary, type HintState, type QueryResult } from './api';
import App from './App';
import { AuthProvider } from './auth';
import { draftKey } from './draft';

vi.mock('./api', async (importOriginal) => {
  const original = await importOriginal<typeof import('./api')>();
  return {
    ...original,
    api: {
      me: vi.fn(),
      login: vi.fn(),
      register: vi.fn(),
      logout: vi.fn(),
      runQuery: vi.fn(),
      cases: vi.fn(),
      lastCase: vi.fn(),
      caseDetail: vi.fn(),
      startCase: vi.fn(),
      tables: vi.fn(),
      table: vi.fn(),
      secureEvidence: vi.fn(),
      evidence: vi.fn(),
      conclusion: vi.fn(),
      submitConclusion: vi.fn(),
      hints: vi.fn(),
      requestHint: vi.fn(),
      revealSolution: vi.fn(),
      chat: vi.fn(),
      sendChat: vi.fn(),
      explainError: vi.fn(),
      notes: vi.fn(),
      createNote: vi.fn(),
      deleteNote: vi.fn(),
    },
  };
});

/** Hinweisstand ohne erhaltene Stufen. */
const noHints: HintState = {
  missionId: 'm1',
  missionNumber: 1,
  hints: [],
  totalLevels: 4,
  nextLevel: 1,
  failedAttempts: 0,
  requiredFailedAttempts: 3,
  solutionAvailable: false,
  revealedSolution: null,
};

const mocked = vi.mocked(api);
const user = { id: 1, username: 'max', email: 'max@example.com', role: 'player' };

/** Fall 001, schon begonnen - der Editor erscheint ohne Briefing. */
const detail: CaseDetail = {
  id: 'case-001',
  number: '001',
  title: 'Der verschwundene Laptop',
  difficulty: 1,
  briefing: 'Freitag um 16:30 Uhr befand sich Notebook NB-042 noch im Netzwerklabor.',
  goal: 'Rekonstruiere, was zwischen Freitag 16:30 Uhr und Montag 07:15 Uhr passiert ist.',
  status: 'IN_PROGRESS',
  currentMissionId: 'm1',
  solvedMissionIds: [],
  missions: [
    { id: 'm1', number: 1, title: 'Wem war Notebook NB-042 zugeordnet?', output: 'Vor- und Nachname der Person (first_name, last_name)', state: 'CURRENT' },
    { id: 'm2', number: 2, title: 'Wer hat sich zuletzt auf NB-042 angemeldet?', output: null, state: 'LOCKED' },
  ],
};

/** Derselbe Fall, nachdem Mission 1 gelöst wurde. */
const afterMission1: CaseDetail = {
  ...detail,
  currentMissionId: 'm2',
  solvedMissionIds: ['m1'],
  missions: [
    { ...detail.missions[0], state: 'SOLVED' },
    { ...detail.missions[1], state: 'CURRENT' },
  ],
};

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]} future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  vi.resetAllMocks();
  localStorage.clear();
  mocked.lastCase.mockResolvedValue(undefined);
  mocked.caseDetail.mockResolvedValue(detail);
  mocked.tables.mockResolvedValue([
    { name: 'access_logs', rowCount: 120 },
    { name: 'persons', rowCount: 32 },
  ]);
  mocked.evidence.mockResolvedValue({
    items: [{ id: 'e1', title: 'Gerätezuordnung', text: null, state: 'OPEN' }],
    secured: 0,
    total: 1,
  });
  mocked.hints.mockResolvedValue(noHints);
  mocked.chat.mockResolvedValue({ messages: [], dailyLimit: 50, remainingToday: 50, available: true });
  mocked.notes.mockResolvedValue([]);
});

describe('Anmeldung', () => {
  it('leitet geschützte Seiten ohne Anmeldung auf den Login um', async () => {
    mocked.me.mockRejectedValue(new ApiError('Bitte melde dich zuerst an.', 'UNAUTHORIZED', 401));
    renderAt('/faelle/case-001');
    expect(await screen.findByRole('heading', { name: 'Anmelden' })).toBeInTheDocument();
  });

  it('meldet an und kehrt danach zum Editor zurück', async () => {
    mocked.me.mockRejectedValue(new ApiError('', 'UNAUTHORIZED', 401));
    mocked.login.mockResolvedValue(user);
    renderAt('/faelle/case-001');

    await userEvent.type(await screen.findByLabelText('Benutzername'), 'max');
    await userEvent.type(screen.getByLabelText('Passwort'), 'geheim123');
    await userEvent.click(screen.getByRole('button', { name: 'Anmelden' }));

    expect(mocked.login).toHaveBeenCalledWith('max', 'geheim123');
    expect(await screen.findByRole('button', { name: 'Ausführen' })).toBeInTheDocument();
  });

  it('zeigt die Fehlermeldung bei falschem Passwort', async () => {
    mocked.me.mockRejectedValue(new ApiError('', 'UNAUTHORIZED', 401));
    mocked.login.mockRejectedValue(new ApiError('Benutzername oder Passwort ist falsch.', 'UNAUTHORIZED', 401));
    renderAt('/login');

    await userEvent.type(await screen.findByLabelText('Benutzername'), 'max');
    await userEvent.type(screen.getByLabelText('Passwort'), 'falsch');
    await userEvent.click(screen.getByRole('button', { name: 'Anmelden' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Benutzername oder Passwort ist falsch.');
  });

  it('weist leere Felder ab, ohne das Backend zu fragen', async () => {
    mocked.me.mockRejectedValue(new ApiError('', 'UNAUTHORIZED', 401));
    renderAt('/login');
    await userEvent.click(await screen.findByRole('button', { name: 'Anmelden' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Bitte gib Benutzername und Passwort ein.');
    expect(mocked.login).not.toHaveBeenCalled();
  });
});

describe('Fallübersicht', () => {
  const cases: CaseSummary[] = [
    {
      id: 'case-001',
      number: '001',
      title: 'Der verschwundene Laptop',
      difficulty: 1,
      focus: ['SELECT', 'WHERE'],
      status: 'IN_PROGRESS',
    },
    { id: 'case-002', number: '002', title: 'Der manipulierte Stundenplan', difficulty: 2, focus: ['JOIN'], status: 'SOLVED' },
    { id: 'case-003', number: '003', title: 'Das verschwundene Preisgeld', difficulty: 2, focus: ['GROUP BY'], status: 'AVAILABLE' },
    { id: 'case-004', number: '004', title: 'Der geheimnisvolle Login', difficulty: 3, focus: ['Subqueries'], status: 'LOCKED' },
  ];

  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
    mocked.cases.mockResolvedValue(cases);
  });

  it('zeigt alle Fälle mit Nummer, Titel, Schwierigkeit und Schwerpunkt', async () => {
    renderAt('/faelle');

    expect(await screen.findByText('Der verschwundene Laptop')).toBeInTheDocument();
    expect(screen.getByText('#002')).toBeInTheDocument();
    expect(screen.getByLabelText('Schwierigkeit 3 von 4')).toBeInTheDocument();
    expect(screen.getByText('SELECT · WHERE')).toBeInTheDocument();
  });

  it('zeigt den Status jedes Falls als Text, gesperrte Fälle sind nicht anklickbar', async () => {
    renderAt('/faelle');

    expect(await screen.findByText('In Arbeit')).toBeInTheDocument();
    expect(screen.getByText('Gelöst')).toBeInTheDocument();
    expect(screen.getByText('Verfügbar')).toBeInTheDocument();
    expect(screen.getByText('Gesperrt')).toBeInTheDocument();
    expect(screen.getByText('Der geheimnisvolle Login').closest('a')).toBeNull();
    expect(screen.getByText('Das verschwundene Preisgeld').closest('a')).toHaveAttribute('href', '/faelle/case-003');
  });

  it('öffnet einen Fall per Klick', async () => {
    renderAt('/faelle');
    await userEvent.click(await screen.findByText('Der verschwundene Laptop'));
    expect(await screen.findByRole('button', { name: 'Ausführen' })).toBeInTheDocument();
  });

  it('leitet die alte Editor-Adresse auf die Fallübersicht um', async () => {
    renderAt('/editor');
    expect(await screen.findByRole('heading', { name: 'Fälle' })).toBeInTheDocument();
  });
});

describe('Weiterspielen (SCRUM-35)', () => {
  const inProgress: CaseSummary = {
    id: 'case-001',
    number: '001',
    title: 'Der verschwundene Laptop',
    difficulty: 1,
    focus: ['SELECT'],
    status: 'IN_PROGRESS',
  };

  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
    mocked.cases.mockResolvedValue([inProgress]);
  });

  it('öffnet von der Startseite den zuletzt bearbeiteten Fall direkt im Editor mit dem letzten SQL', async () => {
    mocked.lastCase.mockResolvedValue(inProgress);
    localStorage.setItem(draftKey(1, 'case-001'), 'SELECT * FROM access_logs;');
    renderAt('/');

    const link = await screen.findByRole('link', { name: /Weiterspielen/ });
    expect(link).toHaveTextContent('#001 Der verschwundene Laptop');
    await userEvent.click(link);

    expect(await screen.findByLabelText('SQL-Editor')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Ermittlung starten|Zurück zur Ermittlung/ })).not.toBeInTheDocument();
    expect(within(screen.getByLabelText('SQL-Editor')).getByRole('textbox')).toHaveTextContent(
      'SELECT * FROM access_logs;',
    );
  });

  it('bietet ohne Fall in Arbeit kein Weiterspielen an', async () => {
    renderAt('/');
    expect(await screen.findByRole('link', { name: 'Zu den Fällen' })).toBeInTheDocument();
    await waitFor(() => expect(mocked.lastCase).toHaveBeenCalled());
    expect(screen.queryByRole('link', { name: /Weiterspielen/ })).not.toBeInTheDocument();
  });

  it('zeigt den Knopf auch über der Fallübersicht', async () => {
    mocked.lastCase.mockResolvedValue(inProgress);
    renderAt('/faelle');
    expect(await screen.findByRole('link', { name: /Weiterspielen/ })).toHaveAttribute('href', '/faelle/case-001');
  });
});

describe('Case Briefing', () => {
  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('zeigt beim ersten Öffnen zuerst das Briefing und startet dann die Ermittlung', async () => {
    mocked.caseDetail.mockResolvedValue({ ...detail, status: 'AVAILABLE', currentMissionId: null });
    mocked.startCase.mockResolvedValue(detail);
    renderAt('/faelle/case-001');

    expect(await screen.findByRole('heading', { name: 'Der verschwundene Laptop' })).toBeInTheDocument();
    expect(screen.getByText('CASE #001')).toBeInTheDocument();
    expect(screen.getByText(/Notebook NB-042 noch im Netzwerklabor/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Ausführen' })).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Ermittlung starten' }));

    expect(mocked.startCase).toHaveBeenCalledWith('case-001');
    expect(await screen.findByRole('button', { name: 'Ausführen' })).toBeInTheDocument();
  });

  it('geht bei einem begonnenen Fall direkt zum Editor', async () => {
    renderAt('/faelle/case-001');
    expect(await screen.findByRole('button', { name: 'Ausführen' })).toBeInTheDocument();
    expect(mocked.startCase).not.toHaveBeenCalled();
  });

  it('lässt sich während des Falls wieder öffnen', async () => {
    renderAt('/faelle/case-001');
    await userEvent.click(await screen.findByRole('button', { name: 'Briefing' }));

    expect(screen.getByText(/Notebook NB-042 noch im Netzwerklabor/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Zurück zur Ermittlung' }));

    expect(await screen.findByRole('button', { name: 'Ausführen' })).toBeInTheDocument();
    expect(mocked.startCase).not.toHaveBeenCalled();
  });
});

describe('Database Explorer', () => {
  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('listet neben dem Editor die Tabellen des Falls mit Zeilenanzahl', async () => {
    renderAt('/faelle/case-001');

    const explorer = await screen.findByRole('navigation', { name: 'Tabellen' });
    expect(await within(explorer).findByText('persons')).toBeInTheDocument();
    expect(within(explorer).getByText('120 Zeilen')).toBeInTheDocument();
    expect(mocked.tables).toHaveBeenCalledWith('case-001');
    // die feste Liste aus Sprint 1 ist weg
    expect(screen.queryByText(/Tabellen in Fall #001/)).not.toBeInTheDocument();
  });

  it('zeigt per Klick den Aufbau einer Tabelle, ein Fremdschlüssel öffnet die Zieltabelle', async () => {
    mocked.table.mockImplementation(async (_caseId, name) =>
      name === 'access_logs'
        ? {
            name: 'access_logs',
            rowCount: 120,
            columns: [
              { name: 'id', type: 'integer', primaryKey: true, notNull: true, references: null },
              { name: 'person_id', type: 'integer', primaryKey: false, notNull: true, references: { table: 'persons', column: 'id' } },
              { name: 'access_time', type: 'timestamp', primaryKey: false, notNull: true, references: null },
            ],
          }
        : {
            name: 'persons',
            rowCount: 32,
            columns: [{ name: 'first_name', type: 'varchar(50)', primaryKey: false, notNull: true, references: null }],
          },
    );
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: /access_logs/ }));

    const schema = await screen.findByRole('region', { name: 'Aufbau von access_logs' });
    expect(await within(schema).findByText('access_time')).toBeInTheDocument();
    expect(within(schema).getAllByText('timestamp')[0]).toBeInTheDocument();
    expect(within(schema).getByTitle('Primärschlüssel')).toBeInTheDocument();

    await userEvent.click(within(schema).getByRole('button', { name: '→ persons.id' }));
    expect(await screen.findByRole('region', { name: 'Aufbau von persons' })).toBeInTheDocument();
    expect(mocked.table).toHaveBeenLastCalledWith('case-001', 'persons');
    // der Editor ist noch da, der SQL-Text bleibt erhalten
    expect(within(screen.getByLabelText('SQL-Editor')).getByRole('textbox')).toHaveTextContent('SELECT * FROM persons;');
  });
});

describe('Missionsprüfung', () => {
  const base: QueryResult = { columns: ['x'], rows: [['1']], rowCount: 1, truncated: false, durationMs: 1 };

  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('meldet eine gelöste Mission und lädt den Fortschritt neu', async () => {
    mocked.runQuery.mockResolvedValue({
      ...base,
      mission: { missionId: 'm1', solved: true, nextMissionId: 'm2', allSolved: false },
    });
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));

    expect(await screen.findByRole('status', { name: 'Mission gelöst' })).toHaveTextContent(
      'Die nächste Mission ist freigeschaltet.',
    );
    await waitFor(() => expect(mocked.caseDetail).toHaveBeenCalledTimes(2));
  });

  it('zeigt die XP für eine gelöste Mission (SCRUM-61)', async () => {
    mocked.runQuery.mockResolvedValue({
      ...base,
      mission: { missionId: 'm1', solved: true, nextMissionId: 'm2', allSolved: false, xpEarned: 100 },
    });
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));

    expect(await screen.findByRole('status', { name: 'Mission gelöst' })).toHaveTextContent('+100 XP');
  });

  it('meldet einen Levelaufstieg (SCRUM-75)', async () => {
    mocked.runQuery.mockResolvedValue({
      ...base,
      mission: { missionId: 'm1', solved: true, nextMissionId: 'm2', allSolved: false, xpEarned: 100, newLevel: 2 },
    });
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));

    expect(await screen.findByRole('status', { name: 'Mission gelöst' })).toHaveTextContent('Level 2 erreicht!');
  });

  it('zeigt bei einem Fehlversuch keine Fehlermeldung, nur dass die Mission offen ist', async () => {
    mocked.runQuery.mockResolvedValue({
      ...base,
      mission: { missionId: 'm1', solved: false, nextMissionId: null, allSolved: false },
    });
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));

    expect(await screen.findByText('Die Mission ist noch offen.')).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(mocked.caseDetail).toHaveBeenCalledTimes(1);
  });
});

describe('Aktuelle Mission', () => {
  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('steht über dem Editor und wechselt nach dem Lösen ohne Neuladen zur nächsten', async () => {
    mocked.caseDetail.mockResolvedValueOnce(detail).mockResolvedValueOnce(afterMission1);
    mocked.runQuery.mockResolvedValue({
      columns: ['x'],
      rows: [],
      rowCount: 0,
      truncated: false,
      durationMs: 1,
      mission: { missionId: 'm1', solved: true, nextMissionId: 'm2', allSolved: false },
    });
    renderAt('/faelle/case-001');

    const banner = await screen.findByRole('region', { name: 'Aktuelle Mission' });
    expect(banner).toHaveTextContent('Mission 1 von 2');
    expect(banner).toHaveTextContent('Wem war Notebook NB-042 zugeordnet?');
    expect(banner).toHaveTextContent('Gesucht: Vor- und Nachname der Person (first_name, last_name)');

    await userEvent.click(screen.getByRole('button', { name: 'Ausführen' }));

    expect(await screen.findByRole('status', { name: 'Mission gelöst' })).toBeInTheDocument();
    await waitFor(() =>
      expect(screen.getByRole('region', { name: 'Aktuelle Mission' })).toHaveTextContent('Mission 2 von 2'),
    );
  });

  it('zeigt nach der letzten Mission den Hinweis auf den Fallabschluss', async () => {
    mocked.caseDetail.mockResolvedValue({
      ...detail,
      currentMissionId: null,
      solvedMissionIds: ['m1', 'm2'],
      missions: detail.missions.map((m) => ({ ...m, state: 'SOLVED' as const })),
    });
    renderAt('/faelle/case-001');

    expect(await screen.findByRole('region', { name: 'Aktuelle Mission' })).toHaveTextContent(
      'Alle Missionen sind gelöst.',
    );
  });
});

describe('Beweis sichern', () => {
  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('bietet nach einer gelösten Mission das Beweisstück an und sichert es per Klick', async () => {
    mocked.runQuery.mockResolvedValue({
      columns: ['x'],
      rows: [],
      rowCount: 0,
      truncated: false,
      durationMs: 1,
      mission: {
        missionId: 'm1',
        solved: true,
        nextMissionId: 'm2',
        allSolved: false,
        evidence: { id: 'e1', title: 'Gerätezuordnung', text: 'NB-042 ist Max Mustermann zugeordnet.', state: 'FOUND' },
      },
    });
    mocked.secureEvidence.mockResolvedValue({
      id: 'e1',
      title: 'Gerätezuordnung',
      text: 'NB-042 ist Max Mustermann zugeordnet.',
      state: 'SECURED',
    });
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));
    const offer = await screen.findByRole('region', { name: 'Neues Beweisstück' });
    expect(offer).toHaveTextContent('NB-042 ist Max Mustermann zugeordnet.');

    await userEvent.click(within(offer).getByRole('button', { name: 'Als Beweis sichern' }));

    expect(mocked.secureEvidence).toHaveBeenCalledWith('case-001', 'e1');
    expect(await within(offer).findByText(/Gesichert/)).toBeInTheDocument();
    expect(within(offer).queryByRole('button', { name: 'Als Beweis sichern' })).not.toBeInTheDocument();
  });
});

describe('Evidence Board', () => {
  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('zeigt gesicherte Beweise mit Text, offene nur als Platzhalter, und den Stand als Zahl', async () => {
    mocked.evidence.mockResolvedValue({
      items: [
        { id: 'e1', title: 'Gerätezuordnung', text: 'NB-042 ist Max Mustermann zugeordnet.', state: 'SECURED' },
        { id: 'e2', title: 'Letzte Anmeldung', text: null, state: 'OPEN' },
      ],
      secured: 1,
      total: 2,
    });
    renderAt('/faelle/case-001');

    const board = await screen.findByRole('region', { name: 'Evidence Board' });
    expect(await within(board).findByText('1 von 2 Beweisen gesichert')).toBeInTheDocument();
    expect(board).toHaveTextContent('NB-042 ist Max Mustermann zugeordnet.');
    expect(within(board).getByLabelText('gesichert')).toBeInTheDocument();
    expect(within(board).getByLabelText('noch offen')).toBeInTheDocument();
    expect(board).toHaveTextContent('Letzte Anmeldung');
  });

  it('sichert einen gefundenen Beweis direkt auf dem Board und lädt neu', async () => {
    mocked.evidence
      .mockResolvedValueOnce({
        items: [{ id: 'e1', title: 'Gerätezuordnung', text: 'NB-042 ist Max Mustermann zugeordnet.', state: 'FOUND' }],
        secured: 0,
        total: 1,
      })
      .mockResolvedValueOnce({
        items: [{ id: 'e1', title: 'Gerätezuordnung', text: 'NB-042 ist Max Mustermann zugeordnet.', state: 'SECURED' }],
        secured: 1,
        total: 1,
      });
    mocked.secureEvidence.mockResolvedValue({ id: 'e1', title: 'Gerätezuordnung', text: '', state: 'SECURED' });
    renderAt('/faelle/case-001');

    const board = await screen.findByRole('region', { name: 'Evidence Board' });
    await userEvent.click(await within(board).findByRole('button', { name: 'Sichern' }));

    expect(mocked.secureEvidence).toHaveBeenCalledWith('case-001', 'e1');
    expect(await within(board).findByText('1 von 1 Beweisen gesichert')).toBeInTheDocument();
  });
});

describe('Fall abschließen', () => {
  const allSolved: CaseDetail = {
    ...detail,
    currentMissionId: null,
    solvedMissionIds: ['m1', 'm2'],
    missions: detail.missions.map((m) => ({ ...m, state: 'SOLVED' as const })),
  };

  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
    mocked.caseDetail.mockResolvedValue(allSolved);
    mocked.evidence.mockResolvedValue({
      items: [
        { id: 'e1', title: 'Gerätezuordnung', text: 'NB-042 ist Max Mustermann zugeordnet.', state: 'SECURED' },
        { id: 'e2', title: 'Letzte Anmeldung', text: 'Tobias Gruber, Freitag 18:45.', state: 'SECURED' },
      ],
      secured: 2,
      total: 2,
    });
    mocked.conclusion.mockResolvedValue({
      question: 'Wer hat das Notebook mitgenommen?',
      options: ['Max Mustermann', 'Tobias Gruber'],
      maxEvidence: 1,
      solved: false,
    });
  });

  it('wählt Antwort und Beweis auf dem Board und löst den Fall', async () => {
    mocked.submitConclusion.mockResolvedValue({
      solved: true,
      message: 'Fall geloest!',
      missionsSolved: 2,
      missionsTotal: 2,
      evidenceSecured: 2,
      evidenceTotal: 2,
    });
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Fall abschließen' }));
    const form = await screen.findByRole('form', { name: 'Fall abschließen' });
    await userEvent.click(await within(form).findByLabelText('Tobias Gruber'));

    const board = screen.getByRole('region', { name: 'Evidence Board' });
    await userEvent.click(within(board).getByRole('checkbox', { name: 'Letzte Anmeldung' }));
    // höchstens ein Beweis - der zweite lässt sich nicht mehr ankreuzen
    expect(within(board).getByRole('checkbox', { name: 'Gerätezuordnung' })).toBeDisabled();

    await userEvent.click(within(form).getByRole('button', { name: 'Schlussfolgerung vorlegen' }));

    expect(mocked.submitConclusion).toHaveBeenCalledWith('case-001', 'Tobias Gruber', ['e2']);
    const done = await screen.findByRole('region', { name: 'Fall gelöst' });
    expect(done).toHaveTextContent('2 von 2 Missionen gelöst');
  });

  it('zeigt bei einer nicht überzeugenden Beweisführung die Meldung und erlaubt einen neuen Versuch', async () => {
    mocked.submitConclusion.mockResolvedValue({
      solved: false,
      message: 'Deine Beweisfuehrung ueberzeugt noch nicht.',
      missionsSolved: 2,
      missionsTotal: 2,
      evidenceSecured: 2,
      evidenceTotal: 2,
    });
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Fall abschließen' }));
    const form = await screen.findByRole('form', { name: 'Fall abschließen' });
    await userEvent.click(await within(form).findByLabelText('Max Mustermann'));
    await userEvent.click(within(form).getByRole('button', { name: 'Schlussfolgerung vorlegen' }));

    expect(await within(form).findByText('Deine Beweisfuehrung ueberzeugt noch nicht.')).toBeInTheDocument();
    expect(within(form).getByRole('button', { name: 'Schlussfolgerung vorlegen' })).toBeEnabled();
  });
});

describe('Ermittlungsziel und Teilziele', () => {
  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('zeigt Ziel und alle Fragen mit ihrem Zustand und aktualisiert sich nach dem Lösen', async () => {
    mocked.caseDetail.mockResolvedValueOnce(detail).mockResolvedValueOnce(afterMission1);
    mocked.runQuery.mockResolvedValue({
      columns: ['x'],
      rows: [],
      rowCount: 0,
      truncated: false,
      durationMs: 1,
      mission: { missionId: 'm1', solved: true, nextMissionId: 'm2', allSolved: false },
    });
    renderAt('/faelle/case-001');

    const panel = await screen.findByRole('region', { name: 'Ermittlung' });
    expect(panel).toHaveTextContent('Rekonstruiere, was zwischen Freitag 16:30 Uhr');
    expect(panel).toHaveTextContent('0 von 2 gelöst');
    expect(within(panel).getByLabelText('aktuell')).toBeInTheDocument();
    expect(within(panel).getByLabelText('gesperrt')).toBeInTheDocument();
    // auch gesperrte Fragen sind sichtbar
    expect(panel).toHaveTextContent('Wer hat sich zuletzt auf NB-042 angemeldet?');

    await userEvent.click(screen.getByRole('button', { name: 'Ausführen' }));

    await waitFor(() => expect(screen.getByRole('region', { name: 'Ermittlung' })).toHaveTextContent('1 von 2 gelöst'));
    const updated = screen.getByRole('region', { name: 'Ermittlung' });
    expect(within(updated).getByLabelText('gelöst')).toBeInTheDocument();
    expect(within(updated).getByLabelText('aktuell')).toBeInTheDocument();
  });
});

describe('SQL-Editor', () => {
  const result: QueryResult = {
    columns: ['first_name', 'last_name'],
    rows: [['Max', 'Mustermann']],
    rowCount: 1,
    truncated: false,
    durationMs: 3,
  };

  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('führt die Abfrage per Button aus und zeigt das Ergebnis als Tabelle', async () => {
    mocked.runQuery.mockResolvedValue(result);
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));

    expect(mocked.runQuery).toHaveBeenCalledWith('case-001', 'SELECT * FROM persons;');
    expect(await screen.findByRole('columnheader', { name: 'first_name' })).toBeInTheDocument();
    expect(screen.getByRole('cell', { name: 'Mustermann' })).toBeInTheDocument();
  });

  it('zeigt während der Ausführung einen Ladezustand', async () => {
    let finish: (r: QueryResult) => void = () => undefined;
    mocked.runQuery.mockReturnValue(new Promise((resolve) => (finish = resolve)));
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));
    expect(screen.getByRole('status', { name: 'Abfrage läuft' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Läuft …' })).toBeDisabled();

    finish(result);
    await waitFor(() => expect(screen.queryByRole('status', { name: 'Abfrage läuft' })).not.toBeInTheDocument());
  });

  it('zeigt Fehlermeldungen deutlich an', async () => {
    mocked.runQuery.mockRejectedValue(
      new ApiError('ERROR: column "gibts_nicht" does not exist', 'SQL', 400),
    );
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('SQL-Fehler');
    expect(alert).toHaveTextContent('column "gibts_nicht" does not exist');
  });

  it('führt die Abfrage per Strg+Enter aus', async () => {
    mocked.runQuery.mockResolvedValue(result);
    renderAt('/faelle/case-001');

    const editor = within(await screen.findByLabelText('SQL-Editor')).getByRole('textbox');
    await userEvent.click(editor);
    await userEvent.keyboard('{Control>}{Enter}{/Control}');

    await waitFor(() => expect(mocked.runQuery).toHaveBeenCalled());
  });

  it('geht bei abgelaufener Sitzung zum Login', async () => {
    mocked.runQuery.mockRejectedValue(new ApiError('Bitte melde dich zuerst an.', 'UNAUTHORIZED', 401));
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));
    expect(await screen.findByRole('heading', { name: 'Anmelden' })).toBeInTheDocument();
  });
});

describe('Autosave (SCRUM-36)', () => {
  const editorText = () => within(screen.getByLabelText('SQL-Editor')).getByRole('textbox');

  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('speichert den Editor-Text ohne Knopf und stellt ihn nach dem Neuladen wieder her', async () => {
    const first = renderAt('/faelle/case-001');
    const editor = within(await screen.findByLabelText('SQL-Editor')).getByRole('textbox');
    await userEvent.click(editor);
    await userEvent.keyboard('{Control>}{End}{/Control} -- Spur NB-042');

    await waitFor(() => expect(localStorage.getItem(draftKey(1, 'case-001'))).toContain('Spur NB-042'), {
      timeout: 2000,
    });
    first.unmount();

    renderAt('/faelle/case-001');
    await screen.findByLabelText('SQL-Editor');
    expect(editorText()).toHaveTextContent('SELECT * FROM persons; -- Spur NB-042');
  });

  it('trennt den Text nach Spieler und Fall, ohne gespeicherten Text kommt die Beispielabfrage', async () => {
    localStorage.setItem(draftKey(1, 'case-001'), 'SELECT name FROM devices;');
    localStorage.setItem(draftKey(2, 'case-001'), 'SELECT * FROM fremder_spieler;');
    const first = renderAt('/faelle/case-001');
    await screen.findByLabelText('SQL-Editor');
    expect(editorText()).toHaveTextContent('SELECT name FROM devices;');
    first.unmount();

    mocked.caseDetail.mockResolvedValue({ ...detail, id: 'case-002', number: '002' });
    renderAt('/faelle/case-002');
    await screen.findByLabelText('SQL-Editor');
    expect(editorText()).toHaveTextContent('SELECT * FROM persons;');
  });
});

describe('Hinweisstufen', () => {
  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('gibt Hinweise nur der Reihe nach und zeigt die erhaltenen untereinander', async () => {
    mocked.hints.mockResolvedValueOnce(noHints).mockResolvedValueOnce({
      ...noHints,
      hints: [{ level: 1, text: 'Welche Tabelle hält fest, wem ein Gerät gehört?' }],
      nextLevel: 2,
    });
    mocked.requestHint.mockResolvedValue({ level: 1, text: 'Welche Tabelle hält fest, wem ein Gerät gehört?' });
    renderAt('/faelle/case-001');

    const panel = await screen.findByRole('region', { name: 'Hinweise' });
    expect(panel).toHaveTextContent('0 von 4 erhalten');
    await userEvent.click(within(panel).getByRole('button', { name: 'Hinweis anfordern: Denkanstoß' }));

    expect(mocked.requestHint).toHaveBeenCalledWith('case-001');
    expect(await within(panel).findByText('Welche Tabelle hält fest, wem ein Gerät gehört?')).toBeInTheDocument();
    expect(within(panel).getByRole('button', { name: 'Hinweis anfordern: Konkrete Tabelle' })).toBeInTheDocument();
    expect(panel).toHaveTextContent('1 von 4 erhalten');
  });

  it('sagt nach allen Stufen, ab wann es die Lösung gibt', async () => {
    mocked.hints.mockResolvedValue({
      ...noHints,
      hints: [1, 2, 3, 4].map((level) => ({ level, text: `Hinweis ${level}` })),
      nextLevel: null,
      failedAttempts: 1,
    });
    renderAt('/faelle/case-001');

    const panel = await screen.findByRole('region', { name: 'Hinweise' });
    expect(await within(panel).findByText('Die Lösung gibt es nach 3 Fehlversuchen (bisher 1).')).toBeInTheDocument();
    expect(within(panel).queryByRole('button', { name: 'Lösung anzeigen' })).not.toBeInTheDocument();
  });

  it('zeigt die Lösung erst nach Rückfrage', async () => {
    const allHints = {
      ...noHints,
      hints: [1, 2, 3, 4].map((level) => ({ level, text: `Hinweis ${level}` })),
      nextLevel: null,
      failedAttempts: 3,
      solutionAvailable: true,
    };
    mocked.hints.mockResolvedValue(allHints);
    mocked.revealSolution.mockResolvedValue({
      ...allHints,
      solutionAvailable: false,
      revealedSolution: "SELECT first_name FROM persons WHERE id = 7",
    });
    const confirm = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true);
    renderAt('/faelle/case-001');

    const panel = await screen.findByRole('region', { name: 'Hinweise' });
    const button = await within(panel).findByRole('button', { name: 'Lösung anzeigen' });

    await userEvent.click(button);
    expect(mocked.revealSolution).not.toHaveBeenCalled();

    await userEvent.click(button);
    expect(mocked.revealSolution).toHaveBeenCalledWith('case-001');
    expect(await within(panel).findByText('SELECT first_name FROM persons WHERE id = 7')).toBeInTheDocument();
    confirm.mockRestore();
  });

  it('zeigt, wie viele XP die Mission noch bringt und wie viele nach dem nächsten Hinweis (SCRUM-62)', async () => {
    mocked.hints.mockResolvedValue({ ...noHints, xpNow: 100, xpAfterNext: 90, xpWithSolution: 20 });
    renderAt('/faelle/case-001');

    const panel = await screen.findByRole('region', { name: 'Hinweise' });
    expect(await within(panel).findByText('Diese Mission bringt dir noch 100 XP.')).toBeInTheDocument();
    expect(
      within(panel).getByRole('button', { name: 'Hinweis anfordern: Denkanstoß – danach noch 90 XP' }),
    ).toBeInTheDocument();
  });

  it('lädt den Stand nach jeder Abfrage neu, weil Fehlversuche zählen', async () => {
    mocked.runQuery.mockResolvedValue({
      columns: ['x'],
      rows: [],
      rowCount: 0,
      truncated: false,
      durationMs: 1,
      mission: { missionId: 'm1', solved: false, nextMissionId: null, allSolved: false },
    });
    renderAt('/faelle/case-001');

    await screen.findByRole('region', { name: 'Hinweise' });
    await userEvent.click(screen.getByRole('button', { name: 'Ausführen' }));
    await waitFor(() => expect(mocked.hints).toHaveBeenCalledTimes(2));
  });
});

describe('KI-Detektiv', () => {
  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('zeigt den bisherigen Verlauf des Falls', async () => {
    mocked.chat.mockResolvedValue({
      messages: [
        { role: 'user', content: 'Wo fange ich an?', createdAt: '2026-11-19T10:00:00' },
        { role: 'assistant', content: 'Welche Tabelle kennt die Geräte?', createdAt: '2026-11-19T10:00:05' },
      ],
      dailyLimit: 50,
      remainingToday: 49,
      available: true,
    });
    renderAt('/faelle/case-001');

    const chat = await screen.findByRole('region', { name: 'KI-Detektiv' });
    expect(await within(chat).findByText('Welche Tabelle kennt die Geräte?')).toBeInTheDocument();
    expect(within(chat).getByText('Wo fange ich an?')).toBeInTheDocument();
    expect(chat).toHaveTextContent('Noch 49 von 50 Nachrichten heute');
    expect(mocked.chat).toHaveBeenCalledWith('case-001');
  });

  it('schickt eine Nachricht, zeigt währenddessen einen Ladezustand und dann die Antwort', async () => {
    let answer: (value: Awaited<ReturnType<typeof api.sendChat>>) => void = () => {};
    mocked.sendChat.mockReturnValue(new Promise((resolve) => (answer = resolve)));
    renderAt('/faelle/case-001');

    const chat = await screen.findByRole('region', { name: 'KI-Detektiv' });
    await userEvent.type(await within(chat).findByLabelText('Nachricht an den KI-Detektiv'), 'Was ist ein JOIN?');
    await userEvent.click(within(chat).getByRole('button', { name: 'Senden' }));

    expect(mocked.sendChat).toHaveBeenCalledWith('case-001', 'Was ist ein JOIN?');
    expect(within(chat).getByRole('status', { name: 'Der Detektiv denkt nach' })).toBeInTheDocument();
    expect(within(chat).getByText('Was ist ein JOIN?')).toBeInTheDocument();

    answer({
      reply: { role: 'assistant', content: 'Ein JOIN verbindet zwei Tabellen.', createdAt: '2026-11-19T10:00:05' },
      remainingToday: 49,
    });
    expect(await within(chat).findByText('Ein JOIN verbindet zwei Tabellen.')).toBeInTheDocument();
    expect(within(chat).queryByRole('status', { name: 'Der Detektiv denkt nach' })).not.toBeInTheDocument();
    expect(chat).toHaveTextContent('Noch 49 von 50 Nachrichten heute');
  });

  it('schickt per Knopf „Ich komme nicht weiter“', async () => {
    mocked.sendChat.mockResolvedValue({
      reply: { role: 'assistant', content: 'Wer war nach 16:30 noch da?', createdAt: '2026-11-19T10:00:05' },
      remainingToday: 49,
    });
    renderAt('/faelle/case-001');

    const chat = await screen.findByRole('region', { name: 'KI-Detektiv' });
    await userEvent.click(await within(chat).findByRole('button', { name: 'Ich komme nicht weiter' }));

    expect(mocked.sendChat).toHaveBeenCalledWith('case-001', 'Ich komme nicht weiter.');
    expect(await within(chat).findByText('Wer war nach 16:30 noch da?')).toBeInTheDocument();
  });

  it('zeigt bei Ausfall eine klare Meldung, behält den Text und das Spiel bleibt bedienbar', async () => {
    mocked.sendChat.mockRejectedValue(new ApiError('Der KI-Detektiv ist gerade nicht erreichbar.', 'KI_UNAVAILABLE', 503));
    mocked.runQuery.mockResolvedValue({ columns: ['x'], rows: [['1']], rowCount: 1, truncated: false, durationMs: 1 });
    renderAt('/faelle/case-001');

    const chat = await screen.findByRole('region', { name: 'KI-Detektiv' });
    const input = await within(chat).findByLabelText('Nachricht an den KI-Detektiv');
    await userEvent.type(input, 'Hallo?');
    await userEvent.click(within(chat).getByRole('button', { name: 'Senden' }));

    expect(await within(chat).findByRole('alert')).toHaveTextContent('Der KI-Detektiv ist gerade nicht erreichbar.');
    expect(input).toHaveValue('Hallo?');

    await userEvent.click(screen.getByRole('button', { name: 'Ausführen' }));
    await waitFor(() => expect(mocked.runQuery).toHaveBeenCalled());
  });

  it('meldet, wenn der Detektiv nicht eingerichtet ist, und bietet kein Eingabefeld an', async () => {
    mocked.chat.mockResolvedValue({ messages: [], dailyLimit: 50, remainingToday: 50, available: false });
    renderAt('/faelle/case-001');

    const chat = await screen.findByRole('region', { name: 'KI-Detektiv' });
    expect(await within(chat).findByText(/gerade nicht erreichbar/)).toBeInTheDocument();
    expect(within(chat).queryByLabelText('Nachricht an den KI-Detektiv')).not.toBeInTheDocument();
  });
});

describe('AI SQL Error Coach', () => {
  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
    mocked.runQuery.mockRejectedValue(new ApiError('ERROR: syntax error at or near "WHERE"', 'SQL', 400));
  });

  it('erklärt einen SQL-Fehler auf Knopfdruck, die Meldung bleibt stehen, der Chat lädt neu', async () => {
    mocked.explainError.mockResolvedValue({
      reply: {
        role: 'assistant',
        content: 'Nach dem JOIN fehlt die Bedingung, wie die beiden Tabellen zusammenhängen. Wo gehört sie hin?',
        createdAt: '2026-11-19T10:00:00',
      },
      remainingToday: 49,
      errorCategory: 'JOIN_OHNE_ON',
    });
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));
    const alert = await screen.findByRole('alert');
    await userEvent.click(within(alert).getByRole('button', { name: 'Fehler erklären lassen' }));

    expect(mocked.explainError).toHaveBeenCalledWith('case-001');
    expect(await within(alert).findByText(/Nach dem JOIN fehlt die Bedingung/)).toBeInTheDocument();
    expect(alert).toHaveTextContent('syntax error at or near "WHERE"');
    await waitFor(() => expect(mocked.chat).toHaveBeenCalledTimes(2));
  });

  it('zeigt ohne KI-Dienst nur einen kurzen Hinweis, die Fehlermeldung bleibt', async () => {
    mocked.explainError.mockRejectedValue(
      new ApiError('Der KI-Detektiv ist gerade nicht erreichbar.', 'KI_UNAVAILABLE', 503),
    );
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));
    const alert = await screen.findByRole('alert');
    await userEvent.click(within(alert).getByRole('button', { name: 'Fehler erklären lassen' }));

    expect(await within(alert).findByText('Der KI-Detektiv ist gerade nicht erreichbar.')).toBeInTheDocument();
    expect(alert).toHaveTextContent('syntax error at or near "WHERE"');
  });

  it('bietet bei einem Verbindungsfehler keine Erklärung an', async () => {
    mocked.runQuery.mockRejectedValue(new ApiError('Der Server ist nicht erreichbar.', 'NETWORK', 0));
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));
    const alert = await screen.findByRole('alert');
    expect(within(alert).queryByRole('button', { name: 'Fehler erklären lassen' })).not.toBeInTheDocument();
  });
});

describe('KI-Detektiv finden', () => {
  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('springt per Knopf im Fallkopf zum Chat und setzt den Cursor ins Eingabefeld', async () => {
    renderAt('/faelle/case-001');

    const input = await screen.findByLabelText('Nachricht an den KI-Detektiv');
    await userEvent.click(screen.getByRole('button', { name: 'KI-Detektiv fragen' }));

    expect(input).toHaveFocus();
  });

  it('zeigt Tabellen- und Spaltennamen in Antworten als Code', async () => {
    mocked.chat.mockResolvedValue({
      messages: [{ role: 'assistant', content: 'Schau dir `schedule_changes` an.', createdAt: '2026-11-19T10:00:00' }],
      dailyLimit: 50,
      remainingToday: 50,
      available: true,
    });
    renderAt('/faelle/case-001');

    const chat = await screen.findByRole('region', { name: 'KI-Detektiv' });
    const code = await within(chat).findByText('schedule_changes');
    expect(code.tagName).toBe('CODE');
    expect(chat).not.toHaveTextContent('`');
  });
});

describe('Notizbuch (SCRUM-53)', () => {
  const older = { id: 1, text: 'Max war Freitag im Labor.', createdAt: '2026-12-18T09:00:00' };
  const newer = { id: 2, text: 'NB-042 gehört Frau Berger.', createdAt: '2026-12-18T09:30:00' };

  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('zeigt die Notizen neueste zuerst und legt eine neue oben an', async () => {
    mocked.notes.mockResolvedValue([newer, older]);
    mocked.createNote.mockResolvedValue({ id: 3, text: 'Kamera 2 prüfen', createdAt: '2026-12-18T10:00:00' });
    renderAt('/faelle/case-001');

    const notebook = await screen.findByRole('region', { name: 'Notizbuch' });
    await within(notebook).findByText(newer.text);
    expect(within(notebook).getAllByRole('listitem').map((li) => li.textContent)).toEqual([
      expect.stringContaining(newer.text),
      expect.stringContaining(older.text),
    ]);

    await userEvent.type(within(notebook).getByLabelText('Neue Notiz'), 'Kamera 2 prüfen');
    await userEvent.click(within(notebook).getByRole('button', { name: 'Notiz speichern' }));

    expect(mocked.createNote).toHaveBeenCalledWith('case-001', { text: 'Kamera 2 prüfen' });
    await waitFor(() => expect(within(notebook).getAllByRole('listitem')[0]).toHaveTextContent('Kamera 2 prüfen'));
    expect(within(notebook).getByLabelText('Neue Notiz')).toHaveValue('');
  });

  it('löscht eine Notiz erst nach Rückfrage', async () => {
    mocked.notes.mockResolvedValue([newer, older]);
    mocked.deleteNote.mockResolvedValue(undefined);
    const confirm = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true);
    renderAt('/faelle/case-001');

    const notebook = await screen.findByRole('region', { name: 'Notizbuch' });
    const button = await within(notebook).findByRole('button', { name: `Notiz löschen: ${older.text}` });
    await userEvent.click(button);
    expect(mocked.deleteNote).not.toHaveBeenCalled();
    expect(within(notebook).getByText(older.text)).toBeInTheDocument();

    await userEvent.click(button);
    expect(mocked.deleteNote).toHaveBeenCalledWith('case-001', 1);
    await waitFor(() => expect(within(notebook).queryByText(older.text)).not.toBeInTheDocument());
    expect(within(notebook).getByText(newer.text)).toBeInTheDocument();
    confirm.mockRestore();
  });

  it('zeigt die Meldung des Backends, wenn eine Notiz abgewiesen wird', async () => {
    mocked.createNote.mockRejectedValue(new ApiError('Die Notiz ist zu lang (höchstens 2.000 Zeichen).', 'VALIDATION', 400));
    renderAt('/faelle/case-001');

    const notebook = await screen.findByRole('region', { name: 'Notizbuch' });
    await within(notebook).findByText('Noch keine Notizen.');
    await userEvent.type(within(notebook).getByLabelText('Neue Notiz'), 'zu lang');
    await userEvent.click(within(notebook).getByRole('button', { name: 'Notiz speichern' }));

    expect(await within(notebook).findByText('Die Notiz ist zu lang (höchstens 2.000 Zeichen).')).toBeInTheDocument();
    expect(within(notebook).getByLabelText('Neue Notiz')).toHaveValue('zu lang');
  });
});

describe('Ergebnis als Notiz (SCRUM-54)', () => {
  const result: QueryResult = {
    columns: ['first_name', 'last_name'],
    rows: [['Anna', 'Berger']],
    rowCount: 1,
    truncated: false,
    durationMs: 3,
  };

  beforeEach(() => {
    mocked.me.mockResolvedValue(user);
  });

  it('speichert Abfrage und Ergebnis mit Text im Notizbuch', async () => {
    mocked.runQuery.mockResolvedValue(result);
    mocked.createNote.mockResolvedValue({ id: 5, text: 'Besitzerin', createdAt: '2026-12-18T10:00:00' });
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Als Notiz speichern' }));
    await userEvent.type(screen.getByLabelText('Notiz zum Ergebnis (optional)'), 'Besitzerin');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(mocked.createNote).toHaveBeenCalledWith('case-001', {
      text: 'Besitzerin',
      linkedQuery: 'SELECT * FROM persons;',
      linkedResult: { columns: ['first_name', 'last_name'], rows: [['Anna', 'Berger']], truncated: false },
    });
    expect(await screen.findByText('Im Notizbuch gespeichert.')).toBeInTheDocument();
    await waitFor(() => expect(mocked.notes).toHaveBeenCalledTimes(2));
  });

  it('nimmt höchstens 20 Zeilen mit und markiert das Ergebnis als gekürzt', async () => {
    const rows = Array.from({ length: 25 }, (_, i) => [i]);
    mocked.runQuery.mockResolvedValue({ columns: ['id'], rows, rowCount: 25, truncated: false, durationMs: 2 });
    mocked.createNote.mockResolvedValue({ id: 6, text: '', createdAt: '2026-12-18T10:00:00' });
    renderAt('/faelle/case-001');

    await userEvent.click(await screen.findByRole('button', { name: 'Ausführen' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Als Notiz speichern' }));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    const input = mocked.createNote.mock.calls[0][1];
    expect(input.linkedResult?.rows).toHaveLength(20);
    expect(input.linkedResult?.truncated).toBe(true);
  });

  it('zeigt Abfrage und Tabelle im Notizbuch, „Abfrage übernehmen“ setzt sie in den Editor', async () => {
    mocked.notes.mockResolvedValue([
      {
        id: 7,
        text: 'Login am Montag',
        linkedQuery: 'SELECT * FROM access_logs WHERE device = 7;',
        linkedResult: { columns: ['user_id', 'note'], rows: [[3, null]], truncated: true },
        createdAt: '2026-12-18T10:00:00',
      },
    ]);
    renderAt('/faelle/case-001');

    const notebook = await screen.findByRole('region', { name: 'Notizbuch' });
    expect(await within(notebook).findByText('SELECT * FROM access_logs WHERE device = 7;')).toBeInTheDocument();
    expect(within(notebook).getByRole('columnheader', { name: 'user_id' })).toBeInTheDocument();
    expect(within(notebook).getByText('NULL')).toBeInTheDocument();
    expect(within(notebook).getByText(/gekürzt/)).toBeInTheDocument();

    await userEvent.click(within(notebook).getByRole('button', { name: 'Abfrage übernehmen' }));
    expect(within(screen.getByLabelText('SQL-Editor')).getByRole('textbox')).toHaveTextContent(
      'SELECT * FROM access_logs WHERE device = 7;',
    );
  });
});
