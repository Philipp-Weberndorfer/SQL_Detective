# Architekturentscheidungen

Jede größere Entscheidung bekommt hier einen Eintrag – mit **Begründung**, nicht nur mit Ergebnis.
Bei der Präsentation wird genau danach gefragt, und in einem halben Jahr weiß sonst niemand mehr, warum
etwas so gebaut wurde.

Format je Eintrag: Entscheidung · Alternativen · Begründung · Konsequenz · Datum

---

## AE-01 · PostgreSQL als Datenbanksystem

**Entscheidung:** PostgreSQL 16 für beide Datenbanken.
**Alternativen:** MySQL/MariaDB, SQLite.
**Begründung:** Im Konzept als F15 vorgegeben. Fachlich passt es ohnehin am besten, weil der Lernpfad bis
zu CTEs und Window Functions führt – die beherrscht PostgreSQL vollständig. Außerdem lassen sich
Benutzerrechte fein genug einstellen, um den Nur-Lese-Benutzer sauber umzusetzen.
**Konsequenz:** Die Fehlermeldungen, die Spieler sehen, sind PostgreSQL-Meldungen. Das Fallformat darf keine
Syntax enthalten, die nur PostgreSQL versteht, falls später ein Wechsel nötig würde.
**Datum:** 01.10.2026

---

## AE-02 · Zwei getrennte Datenbanken

**Entscheidung:** Anwendungsdatenbank und Spieldatenbank laufen als **getrennte PostgreSQL-Container**.
Spielerabfragen gehen ausschließlich über den Benutzer `game_readonly` gegen die Spieldatenbank.
**Alternativen:** Eine Datenbank mit getrennten Schemata und Rechten.
**Begründung:** Spieler geben beliebiges SQL ein. Mit einer einzigen Datenbank hinge die Trennung allein an
korrekt gesetzten Rechten – ein Fehler dort legt Benutzerdaten offen. Zwei Instanzen bedeuten, dass selbst
bei vollständig falsch konfigurierten Rechten keine Verbindung zu den Benutzerdaten besteht
(F108, F109, Defense in Depth).
**Konsequenz:** Das Backend hält zwei Verbindungen. Daten aus beiden Welten (z. B. Fortschritt und
Falldaten) müssen in der Anwendung zusammengeführt werden, nicht per JOIN.
**Datum:** 01.10.2026

---

## AE-03 · Fälle sind Daten, kein Code

**Entscheidung:** Ein Fall liegt vollständig als Dateien unter `cases/` – Briefing, Schema, Seed-Daten,
Missionen, Referenzlösungen, Hinweise. Siehe `fall-format.md`.
**Alternativen:** Fälle fest im Backend-Code hinterlegen.
**Begründung:** Sechs Fälle sind Pflicht (F19). Hart codiert müsste jeder einzeln entwickelt werden, und der
Case Editor für Lehrpersonen (F88–F94) wäre nachträglich kaum noch umsetzbar. Als Daten lässt sich ein neuer
Fall ohne Codeänderung hinzufügen.
**Konsequenz:** Das Fallformat muss früh stabil sein. Änderungen daran betreffen alle bereits gebauten Fälle.
**Datum:** 01.10.2026

---

## AE-04 · Backend-Framework

**Entscheidung:** Spring Boot (Java) mit Spring Security für Registrierung und Login.
**Alternativen:** Quarkus, Javalin.
**Begründung:** Spring Boot ist der verbreitetste Java-Standard, mit Abstand am besten dokumentiert und im
Unterricht bekannt. Spring Security liefert Passwort-Hashing (BCrypt) und Sitzungsverwaltung fertig, statt
dass wir sicherheitskritischen Code selbst schreiben (F01, F02). Zwei getrennte DataSources für
Anwendungs- und Spieldatenbank (AE-02) lassen sich sauber konfigurieren, ebenso Query-Timeout und
Zeilenlimit über JDBC (F34, F35). Quarkus wäre schlanker, hat aber weniger Lernmaterial; mit Javalin
müssten Security und Datenbankzugriff von Hand gebaut werden.
**Konsequenz:** Zwei DataSources müssen explizit konfiguriert werden – die Spieldatenbank ausschließlich mit
dem Benutzer `game_readonly`. Spring Boot startet langsamer und braucht mehr Speicher als die Alternativen,
was für das Projekt keine Rolle spielt.
**Datum:** 01.10.2026

---

## AE-05 · Frontend-Framework

**Entscheidung:** React mit TypeScript, gebaut mit Vite.
**Alternativen:** Vue, Angular.
**Begründung:** React hat das größte Ökosystem. Für die zentralen Bausteine – SQL-Editor mit
Syntaxhervorhebung (Monaco oder CodeMirror), Ergebnistabelle, Evidence Board – gibt es ausgereifte
Komponenten. Vite liefert schnellen Entwicklungsserver und einfachen Build. Vue wäre einsteigerfreundlicher,
hat aber weniger passende Komponenten; Angular bringt für ein Team von drei Personen zu viel Struktur und
Einarbeitung mit.
**Konsequenz:** Routing, Formularvalidierung und Zustandsverwaltung sind in React nicht eingebaut und müssen
bewusst gewählt werden (z. B. React Router). Der Entwicklungsserver läuft auf Port 5173.
**Datum:** 01.10.2026

---

## AE-06 · LLM-Anbieter und Modell

**Entscheidung:** Für Entwicklung und Tests im Schulprojekt nutzen wir die **Gemini-API von Google** im
kostenlosen Kontingent. Das Backend spricht sie direkt über REST an (`generateContent`), ohne SDK. Das Modell
ist über `GEMINI_MODEL` einstellbar, Standard ist `gemini-3.5-flash-lite`. Der Schlüssel steht nur in der lokalen
`.env` (`GEMINI_API_KEY`).
**Alternativen:** Claude über die Anthropic-API (kostenpflichtig), ein lokales Modell über Ollama.
**Begründung:** Kostet im Team nichts und reicht zum Entwickeln und Testen. Die Anbindung über REST hält die
Abhängigkeit klein: Ein Wechsel des Anbieters betrifft nur die Klasse `GeminiDetectiveModel`, nicht den
MCP-Server und nicht die Spiellogik (AE-07).
**Konsequenz:** Laut den Nutzungsbedingungen der Gemini-API (Stand 23.03.2026) gilt: Nutzung erst ab 18 Jahren,
keine Anwendungen, die sich an Minderjährige richten, und für Nutzer im EWR nur die kostenpflichtigen Dienste.
Das Gratiskontingent ist damit **nur für das Team** zulässig. Bevor Schülerinnen und Schüler das Spiel mit
KI-Detektiv nutzen, muss diese Entscheidung neu getroffen werden (bezahlter Zugang oder anderer Anbieter).
Jeder Spieler hat ein Tageslimit für Chatnachrichten (`CHAT_DAILY_LIMIT`). Ohne Schlüssel oder bei Ausfall
bleibt das Spiel bedienbar, nur der KI-Detektiv antwortet nicht.
**Datum:** 19.11.2026

---

## AE-07 · Anbindung des MCP-Servers

**Entscheidung:** Der MCP-Server läuft als eigener Container und ist nur im Compose-Netz erreichbar. Das
**Backend ist der MCP-Client**: Es holt die Tool-Liste vom Server, gibt sie dem LLM als Tool-Definitionen mit
und führt jeden Tool-Aufruf der KI selbst beim MCP-Server aus. Server und Client sind eine eigene
Implementierung des MCP-Protokolls (JSON-RPC 2.0 über „Streamable HTTP", Antworten als JSON).
**Alternativen:** Den MCP-Connector der LLM-API nutzen, der den MCP-Server direkt aufruft; ein MCP-SDK
verwenden.
**Begründung:** Für den Connector müsste der MCP-Server öffentlich über HTTPS erreichbar sein – im Docker
Compose auf dem Laptop und im Schulnetz ist er das nicht. Als Client behält das Backend die Kontrolle, **für
welchen Spieler** ein Tool läuft: Spieler-ID und Fall schickt das Backend als Header mit, kein Tool nimmt sie
als Parameter, die KI kann sie also nicht wählen. Eine eigene Implementierung ist im Konzept verlangt und bei
vier Methoden (`initialize`, `tools/list`, `tools/call`, `ping`) überschaubar.
**Konsequenz:** Der MCP-Server liest die Fälle mit einem eigenen, reduzierten Modell, in dem Lösungsfelder gar
nicht vorkommen. Er greift mit dem Nur-Lese-Benutzer `mcp_readonly` auf die Anwendungsdatenbank und mit
`game_readonly` auf die Spieldatenbank zu und nimmt nur Anfragen mit dem gemeinsamen Schlüssel
`MCP_SHARED_SECRET` an. Die Tools sind in `docs/architektur/mcp-tools.md` beschrieben.
**Datum:** 19.11.2026

---

## AE-08 · Login über Sitzung statt JWT

**Entscheidung:** Spring Security mit serverseitiger Sitzung (Cookie `JSESSIONID`, HttpOnly, SameSite=Lax)
und CSRF-Token im Cookie `XSRF-TOKEN`, das das Frontend im Header `X-XSRF-TOKEN` zurückschickt.
**Alternativen:** JWT im `Authorization`-Header oder im Cookie.
**Begründung:** Die Story verlangt ausdrücklich „Login erzeugt eine Sitzung, Logout beendet sie" (F02). Eine
Sitzung lässt sich serverseitig sofort beenden; ein JWT bleibt bis zum Ablauf gültig, wenn man keine
Sperrliste baut. Frontend und Backend laufen über denselben Ursprung (Vite-Proxy bzw. nginx), Cookies
funktionieren also ohne CORS. Weniger selbst geschriebener Sicherheitscode.
**Konsequenz:** Sitzungen liegen im Speicher des Backends – nach einem Neustart muss man sich neu
anmelden. Mehrere Backend-Instanzen bräuchten Spring Session; für das Projekt nicht nötig. Jeder
schreibende Aufruf braucht das CSRF-Token (`frontend/src/api.ts` erledigt das).
**Datum:** 15.10.2026

---

## AE-09 · Integrationstests mit Testcontainers

**Entscheidung:** Sicherheitsrelevante Tests laufen gegen echte PostgreSQL-16-Container, die mit genau den
Skripten aus `db/` initialisiert werden (`backend/src/test/.../TestDatabases.java`).
**Alternativen:** H2 im Speicher, Mocks.
**Begründung:** Der Kern von SCRUM-25 und SCRUM-28 ist, dass der *Datenbankbenutzer* Schreibbefehle
abweist. Das kann nur eine echte PostgreSQL-Instanz mit dem echten Rechte-Skript nachweisen; H2 kennt
weder die Rechte noch PostgreSQL-Fehlermeldungen oder `pg_sleep`.
**Konsequenz:** `mvn test` braucht ein laufendes Docker. Testcontainers muss mindestens Version 1.21.4 haben,
ältere Versionen scheitern an Docker Engine 29 („Could not find a valid Docker environment").
**Datum:** 15.10.2026

---

## AE-10 · Ein Schema pro Fall, geladen beim Start

**Entscheidung:** Das Backend lädt beim Start alle Fälle aus `cases/` und legt jeden in einem eigenen Schema der
Spieldatenbank an (`case-001` → `case_001`) – bei jedem Start neu. Spielerabfragen laufen mit
`SET LOCAL search_path` auf das Schema des gewählten Falls, der Validator weist Schema-Präfixe anderer Fälle ab.
**Alternativen:** Init-Skripte des Datenbank-Containers, eine Datenbank pro Fall, ein eigener Lade-Container.
**Begründung:** Fälle sind Daten (Architekturregel 1, F136): Ein neuer Fall-Ordner muss nach einem Neustart
spielbar sein, ohne Neukompilieren und ohne `docker compose down -v`. Init-Skripte laufen nur bei leerem
Volume, eine Datenbank pro Fall bräuchte je einen eigenen Verbindungspool. Schemas trennen die Fälle innerhalb
einer Datenbank ohne zusätzliche Infrastruktur.
**Konsequenz:** Zum Laden braucht das Backend den Eigentümer der Spieldatenbank (`GAME_DB_USER`). Diese
Verbindung gibt es nur im `CaseLoader` während des Starts, sie ist absichtlich keine Bean. Spieler-SQL läuft
weiter ausschließlich über `game_readonly`, der auf den Fall-Schemas nur `USAGE` und `SELECT` bekommt.
Die Trennung zwischen den Fällen schützt vor Spoilern, sie ist keine Sicherheitsgrenze. Lösungen liegen ohnehin
nie in der Datenbank.
**Nachtrag SCRUM-51 (17.12.2026):** Zwei Schichten verhindern, dass Spieler über das System an Tabellen anderer
Fälle kommen:
1. Der `SqlValidator` weist Systemkatalog und -funktionen ab: `pg_catalog`, `information_schema`, alle
   `pg_*`-Sichten und -Funktionen außer `pg_sleep` und `pg_typeof`, Funktionen, die SQL aus Text ausführen
   (`query_to_xml`, `table_to_xml` und Verwandte), sowie `dblink*` und `lo_*`. `set_config` und
   `current_setting` bleiben erlaubt – sie lesen keine Tabellen, und nur ein Statement je Abfrage ist erlaubt.
2. Der `CaseLoader` entzieht bei jedem Start `PUBLIC` das Ausführungsrecht für die `*_to_xml*`-Funktionen.
   `game_readonly` kann sie damit auch ohne Validator nicht mehr aufrufen. Dafür braucht der Eigentümer der
   Spieldatenbank Superuser-Rechte, im Docker Compose ist er das. Ohne diese Rechte bleibt es bei einer Warnung
   im Log.

Den Katalog selbst (`pg_catalog`) entziehen wir `game_readonly` nicht: Der MCP-Server liest darüber den
Tabellenaufbau (`get_case_schema`). Spieler erreichen ihn nur über den Validator nicht.
**Datum:** 05.11.2026, ergänzt 17.12.2026

---

## AE-11 · Schemaänderungen der Anwendungsdatenbank mit Flyway

**Entscheidung:** Neue Tabellen und Spalten der Anwendungsdatenbank kommen als Flyway-Migration nach
`backend/src/main/resources/db/migration/`. Das Backend spielt sie beim Start ein. `db/app/01_schema.sql` bleibt
das Grundschema (Version 1) und wird nicht mehr geändert.
**Alternativen:** Weiter nur Init-Skripte mit `docker compose down -v` nach jeder Änderung; `CREATE TABLE IF NOT
EXISTS` beim Start; Liquibase.
**Begründung:** Init-Skripte laufen nur bei leerem Volume. Jede Schemaänderung hätte bei allen im Team die Konten
und Spielstände gelöscht und die Definition of Done verletzt („läuft ohne manuelle Zusatzschritte"). Flyway führt
Buch, welche Migration schon gelaufen ist, und kommt mit bestehenden Datenbanken klar (`baselineOnMigrate`:
eine Datenbank aus dem Grundschema gilt als Version 1). Liquibase kann dasselbe, ist für reine SQL-Migrationen
aber umständlicher.
**Konsequenz:** Flyway hängt von Hand an der `appDataSource` (`config/MigrationConfig`), weil es zwei
Datenquellen gibt. Die Spieldatenbank bekommt nie Migrationen – dort legt der `CaseLoader` alles an. Eine einmal
eingespielte Migration wird nie mehr geändert, Korrekturen kommen als neue Migration.
**Datum:** 19.11.2026
