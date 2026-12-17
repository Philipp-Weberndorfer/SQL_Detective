# Sprint 4 – Planung

**Zeitraum:** 10.12.2026 – 14.01.2027 (5 Wochen, wegen Weihnachtsferien effektiv etwa 3)
**Ziel:** Wir können das Projekt live vorführen.
**Interner Feature Freeze:** 07.01.2027 – danach nur Bugfixing und Demo-Proben

Jira ist die führende Quelle. Diese Datei ist der Entwurf, aus dem Beschreibungen und Akzeptanzkriterien in die
Jira-Vorgänge übernommen werden. Eine Story ist erst erledigt, wenn alle Kriterien erfüllt sind und die
Definition of Done gilt (Tests grün, läuft in `docker compose up`, auf `main`).

## Umfang

**Commitment:** 73 SP · Weberndorfer 25 · Anzengruber 25 · Wieser 23 (Aufteilung vom 17.12.)

| Vorgang | Titel | SP | Zuständig |
|---|---|---|---|
| SCRUM-51 | Zugriff auf Systemtabellen einschränken | 3 | Weberndorfer |
| SCRUM-52 | Rate Limiting für Abfragen | 3 | Weberndorfer |
| SCRUM-41 | Fälle freischalten | 3 | Weberndorfer |
| SCRUM-61 | Punkte für gelöste Missionen | 3 | Weberndorfer |
| SCRUM-62 | Hint Penalty | 3 | Weberndorfer |
| SCRUM-75 | XP und Level | 3 | Weberndorfer |
| SCRUM-76 | Detective Rank | 2 | Weberndorfer |
| SCRUM-37 | Fall zurücksetzen | 2 | Weberndorfer |
| SCRUM-49 | Query History | 3 | Weberndorfer |
| SCRUM-34 | Persönliches Dashboard | 5 | Anzengruber |
| SCRUM-35 | Letzten Fall fortsetzen | 3 | Anzengruber |
| SCRUM-31 | Benutzerprofil anzeigen | 3 | Anzengruber |
| SCRUM-63 | Abschlussbilanz nach gelöstem Fall | 3 | Anzengruber |
| SCRUM-53 | Detective Notebook | 3 | Anzengruber |
| SCRUM-54 | Abfrageergebnis mit Notiz verknüpfen | 5 | Anzengruber |
| SCRUM-36 | Autosave des Spielstands | 3 | Anzengruber |
| SCRUM-97 | Deployment vervollständigen | 5 | Wieser |
| SCRUM-92 | REST API dokumentieren | 5 | Wieser |
| SCRUM-94 | Unit-Tests für Spiellogik | 8 | Wieser |
| SCRUM-95 | API-Tests | 5 | Wieser |

**Abhängigkeiten:**

- Das Punktesystem kommt zuerst: SCRUM-61 → 62 → 75 → 76. Dashboard (34), Profil (31), Abschlussbilanz (63) und
  die Unit-Tests (94) bauen darauf auf.
- SCRUM-54 baut auf SCRUM-53 auf, SCRUM-35 nutzt SCRUM-36 (zuletzt geschriebenes SQL).
- SCRUM-92 und SCRUM-95 decken auch die neuen Endpunkte der anderen ab – deshalb am Ende des Sprints.

**Fällt zuerst weg, wenn es eng wird:** SCRUM-76, SCRUM-52, SCRUM-63 (zusammen 8 SP)

---

## Festlegungen für das Punktesystem

Gelten für SCRUM-61, 62, 75, 76, 37 und 63. Werte aus dem Konzept (F81, F84), wo es keine gibt, hier
festgelegt – **im Planning bestätigen**.

**XP je Mission** – maßgeblich ist die höchste Hinweisstufe, die der Spieler vor dem Lösen angefordert hat:

| Hinweise | XP |
|---|---|
| keiner | 100 |
| Stufe 1 – Denkanstoß | 90 |
| Stufe 2 – Konkrete Tabelle | 75 |
| Stufe 3 – SQL-Konzept | 50 |
| Stufe 4 – Abfragegerüst | 35 *(neu, das Konzept kennt nur drei Stufen)* |
| Komplettlösung (Stufe 5) | 20 |

- Fehlversuche und Bearbeitungszeit kosten nichts – laut F80 ist korrektes Lernen wichtiger als Geschwindigkeit.
- Die richtige Schlussfolgerung bringt einmalig **+50 XP**. Höchstens 550 XP je Fall, 2.200 XP für die Fälle 001–004.
- Hilfe im Chat mit dem KI-Detektiv kostet keine XP. Er darf ohnehin nur eine Stufe über die erhaltenen
  Hinweise hinausgehen (Systemprompt), und das Tageslimit begrenzt ihn.

**Level:** Level = 1 + ⌊XP / 150⌋, höchstens 20

**Rang** (F84):

| Level | ab XP | Rang |
|---|---|---|
| 1–4 | 0 | Rookie |
| 5–9 | 600 | Investigator |
| 10–14 | 1.350 | Detective |
| 15–19 | 2.100 | Senior Detective |
| 20 | 2.850 | SQL Inspector |

Die Regeln stehen in einer Klasse ohne Datenbankzugriff (z. B. `game/XpRules`), damit SCRUM-94 sie ohne
Testcontainers testen kann.

## Neue Endpunkte

Damit drei Personen parallel arbeiten können, ohne aufeinander zu warten. Alle verlangen eine Anmeldung,
liefern nur Daten des angemeldeten Spielers und antworten im Fehlerfall mit `{"message", "type"}`.

| Methode | Pfad | Inhalt | baut |
|---|---|---|---|
| GET | `/api/me/summary` | Benutzername, Anzeigename, Mitglied seit, XP, Level, XP-Grenzen des aktuellen und nächsten Levels, Rang, nächster Rang, gelöste Fälle (Titel, Datum, XP), Anzahl aller Fälle | Weberndorfer (75, 76) |
| GET | `/api/cases/{id}/queries` | eigene Abfragen im Fall, neueste zuerst, ohne Ergebniszeilen | Weberndorfer (49) |
| POST | `/api/cases/{id}/reset` | Fall zurücksetzen | Weberndorfer (37) |
| GET | `/api/cases/last` | zuletzt bearbeiteter Fall in Arbeit, sonst 204 | Anzengruber (35) |
| GET/POST/DELETE | `/api/cases/{id}/notes[/{noteId}]` | Notizbuch | Anzengruber (53, 54) |
| GET | `/api/cases/{id}/summary` | Abschlussbilanz, 409 wenn der Fall nicht gelöst ist | Anzengruber (63) |

Die Antwort von `POST /api/queries` bekommt im Missionsergebnis zusätzlich `xpEarned`, `levelUp` und `newRank`
(SCRUM-61, 75, 76).

**Flyway-Versionen:** Weberndorfer `V6` (XP nachtragen, SCRUM-62), bei Bedarf Anzengruber `V7`, Wieser `V8`.
Zwei Branches mit derselben Nummer lassen das Backend beim Start abbrechen.

---

## Beschreibungen und Akzeptanzkriterien

### SCRUM-51 · Zugriff auf Systemtabellen einschränken · 3 SP · Weberndorfer

Als Betreiber möchte ich, dass Spieler-SQL nur die Tabellen des aktuellen Falls erreicht, damit niemand über
Systemfunktionen die Lösungen späterer Fälle ausliest.

Akzeptanzkriterien:
- Abfragen auf `pg_catalog`, `information_schema` und die `pg_*`-Systemsichten werden mit verständlicher Meldung
  abgewiesen (`VALIDATION`)
- Funktionen, die SQL aus einer Zeichenkette ausführen (`query_to_xml`, `query_to_xml_and_xmlschema`,
  `table_to_xml`, `cursor_to_xml`, `schema_to_xml`, `database_to_xml` und ähnliche), werden abgewiesen
- Zweite Schicht: `game_readonly` darf diese Funktionen auch in der Datenbank nicht ausführen – wirkt auf
  bestehenden Datenbanken ohne `docker compose down -v`
- Tabellen anderer Fälle bleiben unerreichbar, auch mit Schema in Anführungszeichen oder über eine
  Zeichenkette – für jeden Umgehungsweg ein Test gegen echtes PostgreSQL
- Normale Abfragen funktionieren weiter: `CaseSolvabilityTest` bleibt grün, `get_case_schema` des MCP-Servers
  liefert weiter den Tabellenaufbau
- AE-10 in `docs/architektur/entscheidungen.md` beschreibt, was eingeschränkt ist und warum

Konzept: F109, F115

### SCRUM-52 · Rate Limiting für Abfragen · 3 SP · Weberndorfer

Als Betreiber möchte ich die Zahl der Abfragen pro Spieler begrenzen, damit ein Einzelner oder ein Skript das
System nicht für die ganze Klasse ausbremst.

Akzeptanzkriterien:
- Je Spieler höchstens 30 Abfragen pro Minute, einstellbar über `QUERY_RATE_LIMIT` (in `.env.example`)
- Darüber antwortet `POST /api/queries` mit 429, `type` `LIMIT` und „Zu viele Abfragen – warte kurz.“; die
  Abfrage wird nicht ausgeführt und zählt nicht als Fehlversuch
- Gezählt wird je Spieler, nicht je IP-Adresse – eine Klasse sitzt hinter einer Adresse
- Das Frontend zeigt die Meldung im Fehlerkasten, der Editor bleibt bedienbar
- Test: die 31. Abfrage in derselben Minute wird abgewiesen, ein zweiter Spieler ist nicht betroffen

Konzept: F116

### SCRUM-41 · Fälle freischalten · 3 SP · Weberndorfer

Als Spieler möchte ich schwierigere Fälle erst nach den leichteren spielen, damit ich SQL in einer sinnvollen
Reihenfolge lerne.

Akzeptanzkriterien:
- Ein Fall ist `LOCKED`, solange nicht alle Fälle aus `requires` gelöst sind; ein Fall ohne `requires` ist immer
  offen
- Die Fallübersicht zeigt gesperrte Fälle mit Schloss und dem Hinweis, welcher Fall vorher gelöst sein muss
- Ein gesperrter Fall lässt sich nicht öffnen; Start, Abfragen, Hinweise, Beweise, Chat und Schlussfolgerung
  antworten mit 409 `RULE`
- Ein Fall, den der Spieler schon begonnen oder gelöst hat, wird nie wieder gesperrt – auch nicht, wenn er
  einen Vorgänger zurücksetzt (SCRUM-37)
- Nach dem Lösen eines Falls ist der Nachfolger sofort offen, ohne Neuladen
- Tests: Kette 001 → 002 → 003 → 004, zwei Spieler getrennt, Testfall `case-900` bleibt offen

Konzept: F10, F11

### SCRUM-61 · Punkte für gelöste Missionen · 3 SP · Weberndorfer

Als Spieler möchte ich für jede gelöste Mission XP bekommen, damit sich eigenständiges Lösen lohnt.

Akzeptanzkriterien:
- Beim ersten Lösen einer Mission gibt es XP (Grundwert 100, Abzüge mit SCRUM-62)
- Jede Mission bringt nur einmal XP – weitere richtige Abfragen danach nicht
- Die richtige Schlussfolgerung bringt einmalig +50 XP
- Fehlversuche und Zeit ziehen nichts ab
- XP stehen in `users.xp` und `case_progress.xp_earned` und überstehen Neustart und Neuladen
- Das Missionsergebnis enthält `xpEarned`, die Rückmeldung unter dem Editor zeigt z. B. „+100 XP“
- Tests: einmalige Vergabe, Bonus für die Schlussfolgerung, zwei Spieler getrennt

Konzept: F79, F80

### SCRUM-62 · Hint Penalty · 3 SP · Weberndorfer

Als Spieler möchte ich, dass genutzte Hinweise die XP einer Mission senken, damit ich überlege, ob ich den
nächsten Hinweis wirklich brauche.

Akzeptanzkriterien:
- Die XP einer Mission richten sich nach der höchsten Hinweisstufe vor dem Lösen (Tabelle oben, 100 bis 20)
- Hinweise, die nach dem Lösen angefordert werden, ändern nichts mehr
- Das Hinweis-Panel zeigt, wie viel die Mission noch bringt, und auf dem Knopf, wie viel danach
  („Hinweis anfordern – danach noch 75 XP“)
- Missionen, die vor Sprint 4 gelöst wurden, bekommen ihre XP einmalig nach dieser Tabelle nachgetragen,
  gelöste Fälle zusätzlich +50 (Flyway-Migration `V6`)
- Tests: jede Stufe einschließlich Komplettlösung ergibt den richtigen Wert

Konzept: F81

### SCRUM-75 · XP und Level · 3 SP · Weberndorfer

Als Spieler möchte ich mit XP im Level aufsteigen, damit ich meinen Fortschritt über alle Fälle hinweg sehe.

Akzeptanzkriterien:
- Level = 1 + ⌊XP / 150⌋, höchstens 20; `users.level` passt immer zu `users.xp`
- `GET /api/me/summary` liefert XP, Level und die XP-Grenzen des aktuellen und des nächsten Levels
- Nach einem Levelaufstieg zeigt die Rückmeldung unter dem Editor „Level 5 erreicht!“
- Tests an den Grenzen: 149/150 XP, 2.849/2.850 XP, kein Level über 20

Konzept: F83

### SCRUM-76 · Detective Rank · 2 SP · Weberndorfer

Als Spieler möchte ich einen Rang vom Rookie bis zum SQL Inspector tragen, damit mein Fortschritt einen Namen
hat.

Akzeptanzkriterien:
- Der Rang ergibt sich aus dem Level (Tabelle oben)
- `GET /api/me/summary` liefert den Rang und den nächsten Rang mit dem nötigen Level
- Nach einem Rangaufstieg zeigt die Rückmeldung „Neuer Rang: Investigator“
- Tests an allen Grenzen: Level 4/5, 9/10, 14/15, 19/20

Konzept: F84

### SCRUM-37 · Fall zurücksetzen · 2 SP · Weberndorfer

Als Spieler möchte ich einen Fall neu beginnen können, damit ich ihn noch einmal ohne Hinweise üben kann.

Akzeptanzkriterien:
- Im Fall gibt es „Fall zurücksetzen“ mit einer Rückfrage, die sagt, was verloren geht
- `POST /api/cases/{id}/reset` entfernt für diesen Spieler und Fall Fortschritt, Missionen, Hinweise und
  gesicherte Beweise; der Fall ist danach `AVAILABLE`
- Die XP dieses Falls werden abgezogen, Level und Rang neu berechnet; beim erneuten Lösen gibt es sie wieder
- Erhalten bleiben Notizen, Chatverlauf und das Abfrageprotokoll (`query_log` dient der Auswertung)
- Andere Fälle und andere Spieler sind nicht betroffen (Test)

Konzept: F107

### SCRUM-49 · Query History · 3 SP · Weberndorfer

Als Spieler möchte ich meine bisherigen Abfragen im Fall wieder aufrufen, damit ich eine frühere Idee nicht neu
tippen muss.

Akzeptanzkriterien:
- Der Arbeitsbereich hat eine Liste „Verlauf“ mit den eigenen Abfragen dieses Falls, neueste zuerst, höchstens
  50
- Je Eintrag: Uhrzeit, Erfolg oder Fehler mit Fehlerart, Zeilenanzahl
- Ein Klick übernimmt den SQL-Text in den Editor, ohne ihn auszuführen
- Daten kommen aus `query_log` über `GET /api/cases/{id}/queries` – nie Ergebniszeilen
- Neue Abfragen erscheinen sofort; die Liste bleibt nach Neuladen und erneutem Login erhalten
- Test: ein zweiter Spieler sieht die Abfragen nicht

Konzept: F29

### SCRUM-34 · Persönliches Dashboard · 5 SP · Anzengruber

Als Spieler möchte ich nach dem Login auf einen Blick sehen, wo ich stehe, damit ich weiß, womit ich
weitermache.

Akzeptanzkriterien:
- Angemeldete Spieler sehen auf der Startseite das Dashboard statt der Begrüßung
- Inhalt: Name, Level, XP mit Balken bis zum nächsten Level, Rang, „Gelöste Fälle 1 / 4“
- Knopf „Weiterspielen“ zum zuletzt bearbeiteten Fall (SCRUM-35), ohne Fall in Arbeit „Ersten Fall starten“
- Die Fälle in Arbeit sind mit Titel und Status aufgelistet
- Daten aus `GET /api/me/summary` und `GET /api/cases`
- SQL-Skills gehören nicht zu dieser Story, sie kommen mit SCRUM-81
- Frontend-Tests: Spieler mit Fortschritt, neuer Spieler mit 0 XP

Konzept: F06

### SCRUM-35 · Letzten Fall fortsetzen · 3 SP · Anzengruber

Als Spieler möchte ich meinen zuletzt bearbeiteten Fall mit einem Klick fortsetzen, damit ich nach einer Pause
sofort weiterarbeiten kann.

Akzeptanzkriterien:
- `GET /api/cases/last` liefert den Fall in Arbeit, in dem der Spieler zuletzt aktiv war (letzte Abfrage oder
  Missionsänderung), sonst 204
- „Weiterspielen“ öffnet direkt den Arbeitsbereich bei der offenen Mission, ohne Briefing, mit dem zuletzt
  geschriebenen SQL (SCRUM-36)
- Gelöste Fälle werden nicht angeboten
- Tests: zwei Fälle in Arbeit → der zuletzt benutzte; kein Fall in Arbeit → 204

Konzept: F07, F106

### SCRUM-31 · Benutzerprofil anzeigen · 3 SP · Anzengruber

Als Spieler möchte ich mein Profil mit Level, XP und gelösten Fällen sehen, damit ich meinen Lernstand
nachvollziehen kann.

Akzeptanzkriterien:
- Die Seite „Profil“ ist über die Navigation erreichbar, nur angemeldet
- Sie zeigt Benutzername, Anzeigename, Mitglied seit, Level, XP und Rang
- Gelöste Fälle stehen mit Datum und XP je Fall in einer Liste
- Abgrenzung: Das Dashboard ist der Einstieg zum Weiterspielen, das Profil zeigt die Details
- Achievements (SCRUM-77) und SQL-Fortschritt (SCRUM-81) gehören nicht dazu, auch keine leeren Platzhalter
- Frontend-Test mit und ohne gelöste Fälle

Konzept: F03

### SCRUM-63 · Abschlussbilanz nach gelöstem Fall · 3 SP · Anzengruber

Als Spieler möchte ich nach dem Lösen eines Falls eine Bilanz sehen, damit ich weiß, wie gut ich ermittelt habe.

Akzeptanzkriterien:
- Nach der richtigen Schlussfolgerung erscheint „Fall gelöst!“ mit: Zahl der Abfragen (davon fehlerhaft),
  genutzte Hinweise, gesicherte Beweise x / y, XP für den Fall
- Gezählt wird ab dem letzten Start des Falls – nach einem Zurücksetzen nur der neue Durchgang
- Die Bilanz lässt sich beim gelösten Fall später wieder aufrufen (`GET /api/cases/{id}/summary`)
- „Nächster Fall“ führt zum freigeschalteten Nachfolger (SCRUM-41)
- API-Test: die Zahlen stimmen mit `query_log`, `hint_log`, gesicherten Beweisen und `xp_earned` überein

Konzept: Kapitel 43 (Abnahmeszenario „CASE SOLVED“)

### SCRUM-53 · Detective Notebook · 3 SP · Anzengruber

Als Spieler möchte ich eigene Notizen zum Fall anlegen und wiederfinden, damit ich Erkenntnisse nicht im Kopf
behalten muss.

Akzeptanzkriterien:
- Der Arbeitsbereich hat ein Notizbuch je Fall: Notiz schreiben, Liste neueste zuerst, Notiz löschen mit
  Rückfrage
- Notizen bleiben nach Neuladen, erneutem Login und nach dem Zurücksetzen des Falls erhalten
- Höchstens 2.000 Zeichen; eine leere Notiz ergibt 400 `VALIDATION`
- Endpunkte `GET/POST/DELETE /api/cases/{id}/notes`; eine fremde Notiz löschen ergibt 404
- Der KI-Detektiv sieht die Notizen nicht – `mcp_readonly` bekommt keine Rechte auf `notes`
- API-Test mit zwei Spielern, Frontend-Test für Anlegen und Löschen

Konzept: F36, F37

### SCRUM-54 · Abfrageergebnis mit Notiz verknüpfen · 5 SP · Anzengruber

Als Spieler möchte ich ein Abfrageergebnis in mein Notizbuch übernehmen, damit ich Belege samt Abfrage später
wiederfinde.

Akzeptanzkriterien:
- Unter einer erfolgreichen Ergebnistabelle gibt es „Als Notiz speichern“, dazu kann ein Text eingegeben
  werden
- Gespeichert werden der SQL-Text und eine Momentaufnahme des Ergebnisses – Spalten und höchstens 20 Zeilen,
  mit Hinweis „gekürzt“ (`notes.linked_query`, `notes.linked_result`)
- Das Notizbuch zeigt solche Notizen mit Abfrage und kleiner Tabelle; „Abfrage übernehmen“ setzt den SQL-Text
  in den Editor
- Die Momentaufnahme ändert sich später nicht mehr
- Test: Notiz mit Ergebnis anlegen und wieder lesen, zweiter Spieler sieht sie nicht

Konzept: F38

### SCRUM-36 · Autosave des Spielstands · 3 SP · Anzengruber

Als Spieler möchte ich, dass mein angefangenes SQL nicht verloren geht, damit ich nach Neuladen oder
Fallwechsel genau dort weitermache.

Akzeptanzkriterien:
- Der Editor-Text wird je Spieler und Fall automatisch gespeichert, spätestens eine Sekunde nach der letzten
  Eingabe, ohne Speichern-Knopf
- Nach Neuladen, Fallwechsel und erneutem Login am selben Gerät steht der zuletzt geschriebene Text wieder da
- Zwei Spieler am selben Rechner sehen nicht den Text des anderen
- Ohne gespeicherten Text startet der Fall mit der bisherigen Beispielabfrage
- Abgrenzung: Missionen, Hinweise und Beweise speichert das Backend schon (SCRUM-33) – diese Story betrifft nur
  den Editor
- Frontend-Test: Text eingeben, Komponente neu laden, Text ist wieder da

Konzept: F105

### SCRUM-97 · Deployment vervollständigen · 5 SP · Wieser

Als Team möchten wir das ganze System mit einem Befehl stabil starten und Fehler in den Logs schnell finden,
damit die Live-Vorführung nicht an der Technik scheitert.

Akzeptanzkriterien:
- `docker compose up` startet alle fünf Dienste ohne manuelle Schritte; Backend und MCP-Server haben einen
  Healthcheck, das Frontend wartet auf ein gesundes Backend
- `/api/health` meldet zusätzlich, ob der MCP-Server erreichbar und ein KI-Schlüssel eingerichtet ist – ohne
  Schlüssel ist das Spiel trotzdem „UP“
- Log-Level im Container standardmäßig `INFO`, umstellbar über `LOG_LEVEL` (in `.env.example`)
- Beim Start steht im Log: geladene Fälle, Erreichbarkeit beider Datenbanken, MCP-Verbindung, ob die KI aktiv
  ist
- In keinem Log stehen Passwörter, API-Schlüssel, Sitzungs-IDs oder Ergebniszeilen
- README: Starten, Logs ansehen (`docker compose logs -f backend`), häufige Fehler und ihre Lösung

Konzept: F133, F134, F137

### SCRUM-92 · REST API dokumentieren · 5 SP · Wieser

Als Entwickler möchte ich jeden Endpunkt in Swagger nachlesen können, damit Frontend, MCP-Server und neue
Teammitglieder anbinden können, ohne den Code zu lesen.

Akzeptanzkriterien:
- Jeder Endpunkt, auch die neuen aus Sprint 4, hat unter `/swagger-ui.html` Beschreibung, Parameter,
  Beispiel-Body und alle Fehlercodes
- Die Endpunkte sind nach Bereichen gruppiert: Anmeldung, Fälle, Abfragen, Hinweise, Beweise, Chat, Profil,
  Notizen
- Das Fehlerformat `{"message", "type"}` ist einmal mit allen `type`-Werten beschrieben
- Anmeldung mit Sitzung und CSRF-Header ist so erklärt, dass ein Aufruf aus Swagger heraus funktioniert
- Ein Test prüft, dass `/v3/api-docs` erreichbar ist und jeden Controller-Pfad enthält
- Die Endpunkt-Tabelle in `CLAUDE.md` ist aktuell, README verweist auf die Doku

Konzept: F130

### SCRUM-94 · Unit-Tests für Spiellogik · 8 SP · Wieser

Als Team möchten wir die Spielregeln ohne Datenbank testen, damit Änderungen am Punktesystem oder an den
Hinweisen nichts unbemerkt kaputt machen.

Akzeptanzkriterien:
- Für jede Regel aus den Festlegungen gibt es Unit-Tests mit Grenzwerten: XP je Hinweisstufe, einmalige Vergabe,
  Bonus für die Schlussfolgerung, Level, Rang
- Weitere Regeln mit Tests: Sperre über `requires`, Reihenfolge der Hinweisstufen, Bedingungen der
  Komplettlösung, welche Mission offen ist und wann ein Fall gelöst ist
- Die Tests brauchen weder Docker noch Datenbank
- Die bestehenden `ResultMatcherTest` bleiben und werden um NULL-Werte und doppelte Zeilen ergänzt, falls
  noch nicht abgedeckt

Konzept: F124

### SCRUM-95 · API-Tests · 5 SP · Wieser

Als Team möchten wir jeden Endpunkt automatisch testen, damit die Live-Vorführung nicht an einem kaputten Aufruf
scheitert.

Akzeptanzkriterien:
- Jeder Endpunkt hat mindestens einen Erfolgsfall, einen Aufruf ohne Anmeldung (401) und – wo es Eingaben gibt –
  eine ungültige Eingabe (400)
- Bei Endpunkten mit Spielerdaten sieht und ändert ein zweiter Spieler nichts vom ersten
- Die neuen Endpunkte aus Sprint 4 sind abgedeckt (`/api/me/summary`, Verlauf, Notizen, Zurücksetzen, letzter
  Fall, Abschlussbilanz)
- Alle Tests erben von `ApiTestBase` und laufen gegen echtes PostgreSQL

Konzept: F125

---

## Umsetzung

Ein Branch je Person von `main`: `feature/SCRUM-sprint4-weberndorfer`, `feature/SCRUM-sprint4-anzengruber`,
`feature/SCRUM-sprint4-wieser`. Jeder Commit beginnt mit seiner Story-Nummer. Nach jeder fertigen Story wird
gemergt (Pull Request, Review durch eine andere Person), danach geht es auf demselben Branch weiter – vorher
`origin/main` hereinholen.

Reihenfolge beim Mergen: Weberndorfer vor Anzengruber vor Wieser. Die API-Doku fasst alle Controller an und
dokumentiert am Ende auch die neuen Endpunkte der anderen.
