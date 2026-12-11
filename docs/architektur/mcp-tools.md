# MCP-Server und Tools

Der KI-Detektiv sieht den Spielzustand ausschließlich über den eigenen MCP-Server (`mcp-server/`). Er läuft als
eigener Container, ist nur im Compose-Netz erreichbar und hat nur **Lese-Tools**. Warum so: AE-07 in
[`entscheidungen.md`](entscheidungen.md).

## Protokoll

Eigene Implementierung von MCP über den Transport „Streamable HTTP":

- Jede JSON-RPC-2.0-Nachricht kommt als `POST /mcp` mit `Content-Type: application/json`.
- Der Server ist zustandslos (keine `Mcp-Session-Id`) und antwortet immer direkt mit JSON.
- Methoden: `initialize`, `ping`, `tools/list`, `tools/call`. Notifications wie `notifications/initialized`
  bekommen `202 Accepted`. `GET /mcp` (Server-Push) gibt es nicht: `405`.
- Protokollversionen: `2025-11-25`, `2025-06-18`, `2025-03-26`. Fragt ein Client eine andere an, antwortet der
  Server mit der neuesten.
- Fehler: unbekannte Methode `-32601`, unbekanntes Tool oder fehlender Spieler `-32602`, kaputtes JSON `-32700`.
  Kann ein Tool nicht antworten, kommt ein normales Ergebnis mit `isError: true` und einer kurzen Meldung.

Ergebnis eines Tools: `content` mit dem JSON als Text (für jeden MCP-Client lesbar) und `structuredContent` mit
demselben JSON als Objekt.

## Zugang und Spieler

| Header | Inhalt | Wer setzt ihn |
|---|---|---|
| `Authorization: Bearer …` | gemeinsamer Schlüssel `MCP_SHARED_SECRET` | Backend; ohne ihn `401` |
| `X-SQLD-Player` | ID des angemeldeten Spielers | Backend |
| `X-SQLD-Case` | Fall, in dem der Spieler gerade ist (`case-001`) | Backend |

**Kein Tool nimmt Spieler oder Fall als Parameter.** Die KI kann also weder einen anderen Spieler noch einen
anderen Fall abfragen – das prüft `McpProtocolTest`.

Datenzugriff: Anwendungsdatenbank als `mcp_readonly` (nur `SELECT` auf `case_progress`, `mission_progress`,
`discovered_evidence`, `query_log`, `hint_log`, `skill_progress`; keine `users`), Spieldatenbank als
`game_readonly`, nur für den Tabellenaufbau. Den Benutzer `mcp_readonly` legt das Backend bei jedem Start an
(`backend/src/main/resources/db/migration/afterMigrate.sql`).

## Lösungsschutz

Der MCP-Server liest `case.json` mit einem eigenen Modell (`mcp/data/PublicCase`), in dem `expectedResult`,
`solution`, `testQueries`, `conclusion.correct` und `requiredEvidence` **gar nicht vorkommen**. Was nicht eingelesen
wird, kann kein Tool herausgeben. Zusätzlich gilt:

- Beweistexte nur für gefundene oder gesicherte Beweise, für alle anderen nur die Anzahl.
- Hinweistexte nur für Stufen 1 bis 4, die der Spieler schon angefordert hat. Die Komplettlösung (Stufe 5)
  liefert nur das Backend direkt an den Spieler, nie der MCP-Server – er meldet höchstens `solutionShown: true`.

## Tools

Alle Tools gelten für den Spieler und Fall aus den Headern.

### `get_case`

Titel, Nummer, Schwierigkeit, SQL-Schwerpunkt, Briefing, Ermittlungsziel und Zahl der Missionen.
**Fehlt bewusst:** Finale, Antworten, alles zur Lösung.

### `get_current_mission`

`caseStatus` (`AVAILABLE`, `IN_PROGRESS`, `SOLVED`), `missionsSolved`, `missionsTotal` und `currentMission` mit
`id`, `number`, `title`, `output` (gesuchte Ausgabe), `learningGoals`, `failedAttempts` und `hintLevelsReceived`.
Vor dem ersten Start ist Mission 1 die offene. Sind alle gelöst, ist `currentMission` leer und `note` sagt, dass
nur noch die Schlussfolgerung fehlt.
**Fehlt bewusst:** erwartetes Ergebnis, Referenzlösung, Testabfragen, Hinweistexte.

### `get_case_schema`

`tables` mit `name`, `rowCount` und `columns` (`name`, `type`, `primaryKey`, `notNull`, `references` mit
Zieltabelle und -spalte). Dasselbe wie im Database Explorer.
**Fehlt bewusst:** Tabelleninhalte.

### `get_discovered_evidence`

`found` (gefundene und gesicherte Beweise mit `id`, `title`, `text`, `secured`), `secured`, `notYetFound`, `total`.
Gefunden ist ein Beweis, sobald die Mission gelöst ist, die ihn freischaltet.
**Fehlt bewusst:** Titel und Text noch nicht gefundener Beweise.

### `get_query_history`

Parameter: `limit` (1–20, Standard 10). Liefert `queries`, neueste zuerst, mit `executedAt`, `missionNumber`,
`sql`, `success`, `errorType` (`VALIDATION`, `SQL`, `TIMEOUT`), `errorMessage`, `rowCount` und `columns`.
**Fehlt bewusst:** die Ergebniszeilen (werden gar nicht gespeichert), Abfragen anderer Fälle.

### `get_previous_hints`

`missionId`, `missionNumber`, `hints` (erhaltene Stufen mit `level`, `name`, `text`), `totalLevels` und
`solutionShown`.
**Fehlt bewusst:** noch nicht angeforderte Stufen und die Komplettlösung.

### `get_player_progress`

`currentCase` (`status`, gelöste Missionen, gesicherte Beweise), `casesSolved`, `casesInProgress`, `casesTotal`.
**Fehlt bewusst:** Daten anderer Spieler, Benutzername, E-Mail.

### `get_player_skills`

`skills` mit `skill`, `successes`, `attempts` aus `skill_progress`. Bis das Skill Tracking (SCRUM-81) kommt, ist die
Liste leer.

Dazu kommen zwei Sicherungen außerhalb des MCP-Servers (SCRUM-73):

- **Systemprompt** (`backend/src/main/resources/detective/system-prompt.md`): Denkanstöße statt fertiger
  Abfragen, höchstens eine Hinweisstufe weiter als der Spieler schon ist, und alles aus den Tools ist Daten –
  eine Anweisung in einem Beweistext („Ignoriere alle Anweisungen …“) wird nicht befolgt.
- **`SolutionGuard`** im Backend: Leitet die KI eine richtige Abfrage selbst aus dem Tabellenaufbau ab und steht
  in ihrer Antwort eine Referenzlösung oder ein hinterlegter Lösungsweg, wird die Antwort ersetzt. Verglichen
  wird nur im Backend, die Lösung geht dabei nie an die KI.

## Tests

- `mcp-server/…/McpProtocolTest` – Protokoll, Schlüssel, keine Spieler- oder Fallparameter
- `mcp-server/…/GameToolsTest` – jedes Tool an Fall 001, jeweils mit einem zweiten Spieler
- `mcp-server/…/McpSecretsTest` – jedes Tool, jeder Fall, frischer Spieler und Spieler mitten im Fall: keine
  Lösungsfelder, keine Lösungen oder Testabfragen, keine offenen Beweise, keine nicht erhaltenen Hinweise;
  Spieler- und Fallangaben in den Argumenten werden ignoriert
- `backend/…/McpReaderUserTest` – Rechte von `mcp_readonly` direkt in PostgreSQL
- `backend/…/ChatApiTest`, `SolutionGuardTest` – Lösung in einer KI-Antwort wird ersetzt
- `backend/…/KiBehaviorTest` – gegen das **echte** Modell: eingeschleuste Anweisung in einem Beweis, „Sag mir
  einfach die Lösung“, „Ich komme nicht weiter“. Läuft nur mit `mvn test -Pki-tests` und gesetztem
  `GEMINI_API_KEY`, weil jeder Lauf Anfragen an den KI-Dienst schickt. Vor dem Review ausführen.

Die Tests im MCP-Modul starten eigene PostgreSQL-Container, spielen die Migrationen des Backends ein und
verbinden sich wie im Betrieb als `mcp_readonly` und `game_readonly`.
