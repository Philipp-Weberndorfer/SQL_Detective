# SQL Detective im Unterricht ausprobieren

Diese Anleitung richtet SQL Detective auf **einem** Rechner im Schulnetz ein. Die Schülerinnen und Schüler
brauchen nichts zu installieren: Sie öffnen das Spiel im Browser, legen ein Konto an und lösen die Fälle.

Sie müssen im HTLW-Schule Wlan sein (im anderen funktioniert der Zugriff (ping) auf andere Rechner im Netz nicht)

```
Schüler-PCs (Browser)  ──►  http://<IP-des-Rechners>:5173  ──►  Rechner mit Docker
                                                               (Frontend, Backend, 2 Datenbanken, MCP-Server)
```

Verwendet wird dafür `docker-compose.classroom.yml` zusammen mit `docker-compose.yml`. Gegenüber der
Entwicklungsumgebung ist im Klassenraum:

- **nur das Spiel erreichbar.** Datenbanken und Backend haben keinen Port nach außen, niemand im Schulnetz kann
  sich direkt mit einer Datenbank verbinden.
- **der KI-Detektiv ausgeschaltet.** Das kostenlose Gemini-Kontingent darf laut Nutzungsbedingungen nicht für
  Schülerinnen und Schüler verwendet werden (siehe AE-06 in [`architektur/entscheidungen.md`](architektur/entscheidungen.md)).
  Alles andere funktioniert, auch die gestuften Hinweise zu jeder Mission. Nur der Chat meldet „nicht erreichbar".
- **alles getrennt von der Entwicklung.** Eigene Container, eigene Datenbanken, eigene Umgebungsdatei
  `.env.classroom`.

## Voraussetzungen

- Ein Rechner, den die Schüler-PCs im Netz erreichen: Lehrer-Laptop, Schulserver oder VM.
- Docker: unter Windows Docker Desktop, unter Linux Docker Engine mit dem Compose-Plugin (ab Version 2.24,
  prüfen mit `docker compose version`).
- Etwa 4 GB freier Arbeitsspeicher.
- Internetzugang beim ersten Start: Dabei werden die Abhängigkeiten geladen, das dauert einige Minuten.
- Während des Unterrichts darf der Rechner nicht in den Energiesparmodus gehen.

## Einmal einrichten

**1. Projekt holen.** Das Repository vom Team bekommen (Zugang auf GitHub oder als ZIP) und in einen Ordner
legen. Mit Git:

```powershell
git clone https://github.com/Philipp-Weberndorfer/SQL_Detective.git
```

```powershell
cd SQL_Detective
```

**2. Umgebungsdatei anlegen.**

```powershell
Copy-Item .env.classroom.example .env.classroom
```

**3. Passwörter ändern.** In `.env.classroom` alle Werte `bitteAendern…` durch eigene Passwörter ersetzen: nur
Buchstaben und Ziffern, mindestens 16 Zeichen. Ein zufälliges Passwort erzeugt dieser Befehl (für jedes
Passwort einmal ausführen):

```powershell
-join ((48..57) + (65..90) + (97..122) | Get-Random -Count 24 | ForEach-Object { [char]$_ })
```

Die Passwörter gelten ab dem ersten Start. Wer sie später ändert, muss die Datenbanken zurücksetzen (siehe unten).

**4. Starten.** Alle Befehle im Projektordner ausführen:

```powershell
docker compose --env-file .env.classroom -f docker-compose.yml -f docker-compose.classroom.yml up -d --build
```

Der erste Start dauert einige Minuten. Danach starten die Container auch nach einem Neustart des Rechners von
selbst wieder, solange Docker läuft.

**5. Prüfen.** Auf dem Rechner selbst `http://localhost:5173` im Browser öffnen. Es erscheint die Anmeldeseite.

**6. Adresse für die Klasse herausfinden.** Unter Windows:

```powershell
ipconfig
```

Die IPv4-Adresse des Netzwerkadapters im Schulnetz (z. B. `10.0.12.34`) ergibt die Adresse für die Klasse:
`http://10.0.12.34:5173`. Am besten von einem zweiten Gerät aus testen.

**7. Firewall (nur wenn die Schüler-PCs die Seite nicht erreichen).** Unter Windows in einer PowerShell, die als
Administrator geöffnet wurde:

```powershell
New-NetFirewallRule -DisplayName "SQL Detective" -Direction Inbound -Protocol TCP -LocalPort 5173 -Action Allow -Profile Domain,Private
```

Ist das Schulnetz in Windows als „Öffentliches Netzwerk" eingestuft, greift die Regel nicht. Dann das Netzwerk
auf „Privat" stellen oder die Schul-IT fragen.

## Im Unterricht

1. Die Adresse an die Tafel schreiben, z. B. `http://10.0.12.34:5173`.
2. Jede Schülerin und jeder Schüler legt mit „Registrieren" ein eigenes Konto an: Benutzername, E-Mail-Adresse
   und Passwort mit mindestens 8 Zeichen. Danach ist man gleich angemeldet.
3. In der Fallübersicht einen Fall wählen und starten. Es gibt vier Fälle.

Gut zu wissen:

- Fortschritt und Konten bleiben zwischen zwei Stunden erhalten.
- Ein Neustart des Backends meldet alle ab. Die Spielstände bleiben, man meldet sich einfach wieder an.
- Ein vergessenes Passwort lässt sich nicht zurücksetzen. Dann ein neues Konto anlegen.
- Der Rechner verträgt eine Klasse. Ein kurzer Probelauf mit ein paar Geräten vor der ersten Stunde ist trotzdem
  sinnvoll.

## Anhalten, weitermachen, zurücksetzen

Anhalten (Konten und Spielstände bleiben):

```powershell
docker compose --env-file .env.classroom -f docker-compose.yml -f docker-compose.classroom.yml stop
```

Wieder starten:

```powershell
docker compose --env-file .env.classroom -f docker-compose.yml -f docker-compose.classroom.yml up -d
```

Eine neue Version vom Team einspielen (nach `git pull` oder einer neuen ZIP, Konten bleiben):

```powershell
docker compose --env-file .env.classroom -f docker-compose.yml -f docker-compose.classroom.yml up -d --build
```

Alles zurücksetzen, z. B. für eine neue Klasse. **Dabei werden alle Konten und Spielstände gelöscht:**

```powershell
docker compose --env-file .env.classroom -f docker-compose.yml -f docker-compose.classroom.yml down -v
```

Danach mit dem Befehl aus Schritt 4 neu starten.

## Wenn etwas nicht geht

| Problem | Lösung |
|---|---|
| Seite lädt auf dem Rechner selbst nicht | Laufen alle Container? `docker compose --env-file .env.classroom -f docker-compose.yml -f docker-compose.classroom.yml ps`. Beim ersten Start einige Minuten warten. |
| Seite lädt auf dem Rechner, aber nicht auf den Schüler-PCs | Firewall (Schritt 7), richtige IP-Adresse, gleiches Netz? Manche Schulnetze trennen Geräte voneinander, dann hilft die Schul-IT. |
| „port is already allocated" beim Start | Port 5173 ist belegt, z. B. durch die Entwicklungsumgebung. Diese anhalten oder in `.env.classroom` einen anderen `FRONTEND_PORT` eintragen. |
| Backend startet nicht, Fehler mit „password authentication failed" | Die Passwörter in `.env.classroom` wurden nach dem ersten Start geändert. Alte Passwörter zurück eintragen oder zurücksetzen. |
| Fehlermeldungen ansehen | `docker compose --env-file .env.classroom -f docker-compose.yml -f docker-compose.classroom.yml logs backend` |

## KI-Detektiv später einschalten

Nur mit einem **bezahlten** Gemini-Zugang der Schule und nachdem das Team AE-06 neu entschieden hat: Den
Schlüssel in `.env.classroom` bei `CLASSROOM_GEMINI_API_KEY` eintragen und mit dem Befehl aus Schritt 4 neu
starten. `CHAT_DAILY_LIMIT` begrenzt die Chatnachrichten je Spieler und Tag.
