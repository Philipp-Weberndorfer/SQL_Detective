# SQL Detective

> „Learn SQL by Crime" – ein webbasiertes Lernspiel, in dem man SQL lernt, indem man Kriminalfälle löst.

Der Spieler ist Ermittler und bekommt keine Aufgabenstellung wie „Schreibe einen INNER JOIN", sondern eine
Geschichte und eine Ermittlungsdatenbank. Er muss selbst herausfinden, welche Information er braucht, in
welchen Tabellen sie steht und wie er sie verknüpft. Unterstützt wird er dabei von einem KI-Detektiv, der
über einen selbst entwickelten MCP-Server den Spielstand kennt – und bewusst Hinweise gibt statt Lösungen.

**Projekt 6 · ITP · 5AHIT · HTL Wels · Schuljahr 2026/27**

| | |
|---|---|
| Team | Anzengruber, Weberndorfer, Wieser |
| Jira-Board | https://louchovibes.atlassian.net/jira/software/projects/SCRUM/summary |
| Pflichtenheft | [`docs/konzept/SQL_Detective.pdf`](docs/konzept/SQL_Detective.pdf) (F01–F137) |
| Sprintplan | [`docs/sprintplan.md`](docs/sprintplan.md) |

---

## Schnellstart

Voraussetzung: Docker Desktop.

```bash
git clone https://github.com/Philipp-Weberndorfer/SQL_Detective.git
cd SQL_Detective
cp .env.example .env
docker compose up
```

| Dienst | URL |
|---|---|
| Frontend | http://localhost:5173 – Konto anlegen, dann landet man im SQL-Editor |
| Backend API | http://localhost:8080 |
| API-Dokumentation | http://localhost:8080/swagger-ui.html |
| Anwendungsdatenbank | `localhost:5432` |
| Spieldatenbank | `localhost:5433` |

Alle Werte (Ports, Passwörter, Zeitlimit, Zeilenlimit) stehen in `.env`, Vorlage ist `.env.example`.
Der erste Start dauert einige Minuten, weil Maven- und npm-Abhängigkeiten geladen werden.

**KI-Detektiv einrichten.** Den eigenen Gemini-API-Schlüssel in `.env` bei `GEMINI_API_KEY` eintragen und
`docker compose up` neu starten. Ohne Schlüssel läuft alles außer dem Chat. Das kostenlose Gemini-Kontingent ist
laut den Nutzungsbedingungen nur für das Team zum Entwickeln und Testen gedacht (AE-06).

**Frontend ohne Docker entwickeln.** Datenbanken und Backend per `docker compose up app-db game-db backend`
starten, dann `cd frontend && npm install && npm run dev`. Vite leitet `/api` an `localhost:8080` weiter.

**Fälle ändern.** Das Backend lädt beim Start alle Fälle aus `cases/` neu in die Spieldatenbank, jeden in ein
eigenes Schema. Nach einer Änderung an einem Fall oder für einen neuen Fall-Ordner reicht:

```bash
docker compose restart backend
```

**Tabellen der Anwendungsdatenbank ändern.** Neue Tabellen und Spalten kommen als Flyway-Migration nach
`backend/src/main/resources/db/migration/` (`V3__beschreibung.sql` usw.). Das Backend spielt sie beim Start
selbst ein, Konten und Spielstände bleiben erhalten (AE-11). `db/app/01_schema.sql` wird nicht mehr geändert.

**Datenbank zurücksetzen.** Die Init-Skripte unter `db/` laufen nur, wenn das Volume leer ist. Wer ganz von vorn
beginnen will, setzt so zurück – dabei gehen alle Konten und Spielstände verloren:

```bash
docker compose down -v && docker compose up
```

**Mit einer Schulklasse ausprobieren.** Dafür gibt es eine eigene Konfiguration (`docker-compose.classroom.yml`,
Umgebung `.env.classroom`): nur das Frontend ist im Netz erreichbar, die Datenbanken nicht, und der KI-Detektiv
ist aus. Anleitung für Lehrkräfte: [`docs/klassenraum.md`](docs/klassenraum.md).

## Tests

```bash
mvn test                      # aus der Projektwurzel, testet Backend und MCP-Server
cd frontend && npm test       # Frontend-Tests (Vitest)
mvn test -Pki-tests           # Verhalten des KI-Detektivs gegen das echte LLM (GEMINI_API_KEY nötig)
```

`mvn test` ruft nie einen echten KI-Dienst auf und braucht keinen API-Schlüssel. Die Verhaltenstests
(`-Pki-tests`) schicken echte Anfragen und werden deshalb gezielt vor dem Review ausgeführt.

Die Backend-Tests starten über Testcontainers eigene PostgreSQL-Container mit den Skripten aus `db/` und laden
alle Fälle aus `cases/` sowie den Testfall unter `backend/src/test/resources/test-cases/`.
**Docker muss dafür laufen.** Ohne lokales JDK/Maven geht es auch komplett im Container:

```bash
docker run --rm -v "$PWD:/src" -w /src -v /var/run/docker.sock:/var/run/docker.sock \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal maven:3.9-eclipse-temurin-21 mvn -B test
```

## API

Vollständig und ausprobierbar unter http://localhost:8080/swagger-ui.html.

| Methode | Pfad | Anmeldung | Zweck |
|---|---|---|---|
| GET | `/api/health` | nein | Status und Erreichbarkeit beider Datenbanken |
| POST | `/api/auth/register` | nein | Konto anlegen, Body `{"username", "email", "password"}` |
| POST | `/api/auth/login` | nein | Anmelden, erzeugt eine Sitzung (Cookie) |
| POST | `/api/auth/logout` | ja | Sitzung beenden |
| GET | `/api/auth/me` | ja | angemeldeter Benutzer |
| POST | `/api/queries` | ja | Spielerabfrage gegen die Tabellen eines Falls, Body `{"caseId": "case-001", "sql": "SELECT ..."}`; die Antwort enthält unter `mission` das Ergebnis der Missionsprüfung |
| GET | `/api/cases` | ja | alle Fälle mit Nummer, Titel, Schwierigkeit und Schwerpunkt |
| GET | `/api/cases/{id}` | ja | ein Fall mit dem Fortschritt des Spielers |
| POST | `/api/cases/{id}/start` | ja | Fall beginnen (beim ersten Mal AVAILABLE → IN_PROGRESS) |
| GET | `/api/cases/{id}/tables` | ja | Tabellen des Falls mit Zeilenanzahl (Database Explorer) |
| GET | `/api/cases/{id}/tables/{name}` | ja | Spalten einer Tabelle mit Typ, Primär- und Fremdschlüsseln |
| GET | `/api/cases/{id}/evidence` | ja | Evidence Board: gesicherte und gefundene Beweise mit Text, offene nur mit Titel |
| POST | `/api/cases/{id}/evidence/{eid}` | ja | gefundenes Beweisstück sichern (409 `RULE`, wenn noch nicht gefunden) |
| GET | `/api/cases/{id}/conclusion` | ja | Finale: Frage und Antworten (erst nach allen Missionen) |
| POST | `/api/cases/{id}/conclusion` | ja | Schlussfolgerung vorlegen, Body `{"answer", "evidenceIds"}` |
| GET | `/api/cases/{id}/hints` | ja | Hinweise zur offenen Mission und was als Nächstes möglich ist |
| POST | `/api/cases/{id}/hints` | ja | nächste Hinweisstufe anfordern (409 `RULE`, wenn alle erhalten) |
| POST | `/api/cases/{id}/hints/solution` | ja | Komplettlösung nach allen Stufen und drei Fehlversuchen, Body `{"confirmed": true}` |
| GET | `/api/cases/{id}/chat` | ja | Chatverlauf mit dem KI-Detektiv, Tageslimit und ob er erreichbar ist |
| POST | `/api/cases/{id}/chat` | ja | Nachricht an den KI-Detektiv, Body `{"message"}` (429 `LIMIT`, 503 `KI_UNAVAILABLE`) |
| POST | `/api/cases/{id}/chat/explain-error` | ja | AI SQL Error Coach: erklärt die letzte fehlgeschlagene Abfrage, ohne die Korrektur zu verraten |

Der MCP-Server hat keine öffentliche API. Er ist nur im Compose-Netz für das Backend erreichbar, seine Tools
stehen in [`docs/architektur/mcp-tools.md`](docs/architektur/mcp-tools.md).

Fehler kommen immer als `{"message": "...", "type": "..."}` zurück. `type` ist z. B. `VALIDATION`
(abgewiesen), `SQL` (PostgreSQL-Fehler), `TIMEOUT`, `UNAUTHORIZED`, `NOT_FOUND`, `RULE` (Spielregel) oder `CONFLICT`.

Schreibende Aufrufe brauchen das CSRF-Token: Das Backend setzt das Cookie `XSRF-TOKEN`, der Wert muss im
Header `X-XSRF-TOKEN` mitgeschickt werden. Das Frontend erledigt das automatisch.

## Ordnerstruktur

```
.
├─ docs/           Konzept, Sprintplan, Architekturentscheidungen, Sprint-Protokolle
├─ db/             Init-Skripte: app/ = Anwendungsdatenbank, game/ = Nur-Lese-Benutzer der Spieldatenbank
├─ cases/          Die Kriminalfälle als Daten (Briefing, Schema, Seed, Missionen, Hints), beim Start geladen
├─ backend/        REST API + Spiellogik + sichere SQL-Ausführung
├─ frontend/       Weboberfläche
└─ mcp-server/     MCP-Server, über den der KI-Detektiv den Spielstand liest
```

Warum `cases/` ganz oben und nicht in `backend/`: Fälle sind **Daten, kein Code**. Ein neuer Fall darf keine
Codeänderung erfordern – das ist die Grundlage für den späteren Case Editor. Siehe
[`docs/architektur/fall-format.md`](docs/architektur/fall-format.md).

## Sicherheit

Spieler geben beliebiges SQL ein. Der Schutz liegt bewusst auf mehreren Schichten:

1. **Validierung in der Anwendung** – nur lesende Statements, keine Mehrfach-Statements, keine Kommentar-Tricks
2. **Read-only-Datenbankbenutzer** – `game_readonly` besitzt ausschließlich `SELECT`
3. **Getrennte Datenbanken** – Spieler-SQL erreicht die Anwendungsdatenbank nie
4. **Limits** – Zeitlimit je Abfrage, maximal 500 Ergebniszeilen, Rate Limiting

`DROP TABLE persons;` muss zuverlässig scheitern und ist als automatisierter Test hinterlegt.

## Mitarbeiten

- Branch pro Vorgang: `feature/SCRUM-23-kurzbeschreibung`
- Die Jira-Nummer gehört in die Commit-Nachricht (`SCRUM-23: Docker-Grundgerüst`)
- Was „fertig" bedeutet, steht in [`docs/definition-of-done.md`](docs/definition-of-done.md)

Geheimnisse (Datenbankpasswörter, LLM-API-Schlüssel) gehören ausschließlich in die lokale `.env` –
niemals ins Repository.
