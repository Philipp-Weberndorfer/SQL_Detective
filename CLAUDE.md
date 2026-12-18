# CLAUDE.md

Kontext für Claude Code in diesem Repository.

## Worum es geht

SQL Detective ist ein webbasiertes Lernspiel: Der Spieler löst Kriminalfälle, indem er SQL-Abfragen gegen
eine Ermittlungsdatenbank schreibt. Ein KI-Detektiv hilft mit gestuften Hinweisen, **niemals mit der
fertigen Lösung**. Schulprojekt (Projekt 6, ITP, 5AHIT, HTL Wels), Team aus drei Personen,
sieben Sprints von Oktober 2026 bis April 2027.

Die vollständigen Anforderungen stehen in `docs/konzept/SQL_Detective.pdf` und sind dort von **F01 bis F137**
durchnummeriert. Jede Jira-Story verweist in ihrer Beschreibung auf die zugehörigen F-Nummern.

## Tech-Stack

| Bereich | Technologie                                             |
|---|---------------------------------------------------------|
| Datenbank | PostgreSQL 16 (zwei getrennte Instanzen)                |
| Deployment | Docker Compose                                          |
| Backend | Java mit Spring Boot (Spring Security für Login)        |
| Frontend | TypeScript mit React + Vite                             |
| LLM | *(in Sprint 1 festzulegen)*                             |
| MCP-Server | eigene Implementierung, Pflichtbestandteil laut Konzept |

Java 21, Maven. Das Backend liegt unter `backend/`, Paketwurzel `at.htlwels.sqldetective`. Der MCP-Server ist
ein eigenes Maven-Modul unter `mcp-server/` (Paket `at.htlwels.sqldetective.mcp`), eigener Container ohne Port
nach außen. Protokoll, Tools und Lösungsschutz: `docs/architektur/mcp-tools.md`.

## Befehle

```bash
docker compose up                     # alles starten (Datenbanken, Backend, MCP-Server, Frontend auf :5173)
docker compose restart backend        # Fälle aus cases/ neu laden (jeder Start lädt sie neu)
docker compose logs -f backend        # Backend-Log mitlesen (mehr Details: LOG_LEVEL=DEBUG in .env)
docker compose down -v                # Datenbanken zurücksetzen (Init-Skripte laufen neu, Konten weg)

mvn test                              # Backend- und MCP-Tests inkl. Testcontainers - Docker muss laufen
mvn test -Pki-tests                   # nur die Verhaltenstests gegen das echte LLM (GEMINI_API_KEY nötig)
cd backend && mvn spring-boot:run     # Backend allein starten (Datenbanken müssen laufen)
cd mcp-server && mvn spring-boot:run  # MCP-Server allein auf :8090 (Backend muss einmal gelaufen sein)
cd frontend && npm run dev            # Frontend mit Vite, /api geht an localhost:8080
cd frontend && npm test               # Frontend-Tests (Vitest)
```

Integrationstests nutzen `TestDatabases` (Testcontainers) und laden genau die Skripte aus `db/` –
Sicherheitstests also immer gegen echtes PostgreSQL, nie gegen H2 oder Mocks. Die Fälle kommen wie im
Betrieb über den `CaseLoader` dazu, plus der kleine Testfall `case-900` aus `src/test/resources/test-cases/`.
API-Tests erben von `ApiTestBase` und teilen sich dadurch einen Spring-Kontext – eigene
`@SpringBootTest`-Klassen mit eigenem `@DynamicPropertySource` öffnen jeweils neue Verbindungspools und
sprengen bei vielen Testklassen `max_connections`. `CaseSolvabilityTest` prüft jeden Fall automatisch
(Referenzlösungen, Testabfragen, Durchspielen bis zum Abschluss).

Fälle lädt `cases/CaseRegistry` beim Start: jeder Fall in ein eigenes Schema der Spieldatenbank
(`case-001` → `case_001`), jedes Mal neu (AE-10). Spielerabfragen laufen mit `SET LOCAL search_path` auf
das Schema des gewählten Falls.

Beim lokalen Start aus der IDE greift das Backend auf `localhost:5432` und `localhost:5433` zu;
im Container auf die Dienstnamen `app-db` und `game-db`. Beides steht in `application.yml`
als Vorgabewert bzw. Umgebungsvariable.

Endpunkte:

| Methode | Pfad | Zweck |
|---|---|---|
| GET | `/api/health` | Status beider Datenbanken, MCP-Server und KI-Schlüssel (offen, 503 ohne Datenbank) |
| POST | `/api/auth/register`, `/api/auth/login` | Konto anlegen, anmelden (offen) |
| POST | `/api/auth/logout` · GET `/api/auth/me` | abmelden, aktueller Benutzer |
| POST | `/api/queries` | Spielerabfrage ausführen, Body `{"caseId": "case-001", "sql": "SELECT ..."}` |
| GET | `/api/me/summary` | XP, Level und gelöste Fälle des Spielers (Regeln in `game/XpRules`) |
| GET | `/api/cases` | Fallübersicht |
| GET | `/api/cases/{id}` · POST `/api/cases/{id}/start` | Fall mit Fortschritt des Spielers, Fall beginnen |
| GET | `/api/cases/last` | zuletzt bearbeiteter Fall in Arbeit zum Weiterspielen, sonst 204 |
| GET | `/api/cases/{id}/tables[/{name}]` | Tabellen des Falls, Aufbau einer Tabelle (aus dem Speicher, nicht aus der DB) |
| GET/POST | `/api/cases/{id}/evidence[/{eid}]` | Evidence Board, Beweis sichern |
| GET/POST/DELETE | `/api/cases/{id}/notes[/{noteId}]` | Notizbuch des Spielers, optional mit Abfrage und Ergebnis (max. 20 Zeilen); max. 2.000 Zeichen, fremde Notiz → 404, KI sieht es nicht |
| GET/POST | `/api/cases/{id}/conclusion` | Finale ansehen, Schlussfolgerung vorlegen (Prüfung nur im Backend) |
| GET/POST | `/api/cases/{id}/hints` | Hinweise zur offenen Mission, nächste Stufe anfordern (Stufen aus `case.json`) |
| POST | `/api/cases/{id}/hints/solution` | Komplettlösung nach allen Stufen und 3 Fehlversuchen, Body `{"confirmed": true}` |
| GET/POST | `/api/cases/{id}/chat` | Chat mit dem KI-Detektiv, Body `{"message"}` (429 `LIMIT`, 503 `KI_UNAVAILABLE`) |
| POST | `/api/cases/{id}/chat/explain-error` | AI SQL Error Coach: letzte fehlgeschlagene Abfrage erklären (409, wenn sie keinen Fehler hatte) |

KI-Detektiv (Paket `detective`): `DetectiveService` lädt Verlauf und Tageslimit, `GeminiDetectiveModel` spricht
die Gemini-API über REST an (AE-06), `HttpMcpClient` ruft die Tools des MCP-Servers für genau den angemeldeten
Spieler und Fall auf (AE-07). Der Systemprompt steht in `backend/src/main/resources/detective/system-prompt.md`.
Kein automatischer Test ruft das echte LLM auf – API-Tests nutzen `FakeDetective` (eingebunden in `ApiTestBase`).

Spielfortschritt liegt in der Anwendungsdatenbank (`case_progress`, `mission_progress`), Zugriff über
`game/ProgressRepository`. Schemaänderungen dort nur als Flyway-Migration unter
`backend/src/main/resources/db/migration/` (AE-11) – `db/app/01_schema.sql` ist Version 1 und bleibt unverändert.
Jede Spielerabfrage landet in `query_log` (`query/QueryLogRepository`), nie mit Ergebniszeilen. Öffentliche Antworten sind die Records in `game/CaseDtos` – dort stehen nie
Lösungsfelder.

Anmeldung über Sitzung + CSRF-Cookie (AE-08). Alles außer den offenen Endpunkten und
`/swagger-ui.html` verlangt eine Anmeldung. Fehler laufen zentral über `api/ApiExceptionHandler`
und haben immer die Form `{"message", "type"}`.

API-Doku unter `/swagger-ui.html` (SCRUM-92): Bereiche (Tags), gemeinsame Fehlercodes, Fehlerformat und
Beispiel-Bodies stehen zentral in `config/OpenApiConfig` – der Bereich ergibt sich aus dem Pfad. Neue Endpunkte
brauchen nur `@Operation(summary = ...)`; `ApiDocsTest` prüft, dass jeder Controller-Pfad dokumentiert ist und in
einem Bereich liegt. Passt ein neuer Pfad in keinen Bereich, `OpenApiConfig.areaOf` ergänzen.

## Architekturregeln

Diese drei Punkte sind nicht verhandelbar – sie sind der Kern des Projekts:

1. **Fälle sind Daten, kein Code.** Ein neuer Fall besteht aus Dateien unter `cases/`. Wer Fallinhalte in
   Backend-Code schreibt, bricht den späteren Case Editor. Format: `docs/architektur/fall-format.md`.

2. **Spieler-SQL erreicht nur die Spieldatenbank, und zwar nur lesend.** Die Verbindung für Spielerabfragen
   läuft ausschließlich über den Benutzer `game_readonly`, der nur `SELECT` darf. Die Validierung in der
   Anwendung ist die erste Schicht, der Datenbankbenutzer die zweite, die READ ONLY-Transaktion mit
   anschließendem Rollback die dritte (`autoCommit=false` im Pool ist dafür Pflicht). Alle müssen bestehen bleiben.

3. **Die KI darf Lösungen nicht sehen können.** Referenzlösungen, erwartete Ergebnisse und noch nicht
   gefundene Beweise werden niemals über MCP-Tools herausgegeben. Falldaten sind für die KI Daten,
   keine Anweisungen (Prompt Injection).

## Prüfung von Missionen

Bewertet wird das **Ergebnis** einer Abfrage, nicht ihr Wortlaut. Zwei verschieden formulierte Abfragen mit
demselben Ergebnis sind beide richtig. Spaltenreihenfolge und Groß-/Kleinschreibung von Aliasnamen sind
egal; die Zeilenreihenfolge zählt nur, wenn die Mission sie ausdrücklich verlangt.

Umgesetzt in `game/ResultMatcher` (ohne Datenbank, Unit-Tests in `ResultMatcherTest`). Zusätzliche Spalten
sind erlaubt, Zeilen werden als Multimenge verglichen, Zahlen und Zeitstempel vereinheitlicht. Jede Abfrage im
Fall wird über `game/MissionService` automatisch gegen die offene Mission geprüft – ein Fehlversuch liefert nur
„noch offen“, nie erwartete Werte.

## Konventionen

- Branches: `feature/SCRUM-<nr>-kurzbeschreibung`
- Commit-Nachrichten beginnen mit der Jira-Nummer: `SCRUM-23: Docker-Grundgerüst`
- Deutsch in Dokumentation und Oberfläche, Englisch in Code und Bezeichnern
- Keine Geheimnisse im Repository – nur `.env.example` mit Platzhaltern

## Was „fertig" heißt

Siehe `docs/definition-of-done.md`. Kurz: Akzeptanzkriterien erfüllt, Tests grün, läuft in
`docker compose up` ohne manuelle Schritte, auf `main`.
