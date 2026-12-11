# Sprint 3 – Burndown

**Zeitraum:** 19.11. – 10.12.2026 · **Commitment:** 66 SP · **Arbeitstage:** 15 (Montag bis Freitag, ohne den
Feiertag am 08.12.)

**Stand:** 10.12.2026. „Erledigt am“ ist der Tag des letzten Commits der Story auf `feature/SCRUM-sprint3`.
Der Merge auf `main` steht noch aus – streng nach Definition of Done zählen die Stories erst ab dem Merge.

```mermaid
xychart-beta
    title "Sprint 3 – offene Story Points"
    x-axis ["19.11", "20.11", "23.11", "24.11", "25.11", "26.11", "27.11", "30.11", "01.12", "02.12", "03.12", "04.12", "07.12", "09.12", "10.12"]
    y-axis "Offene Story Points" 0 --> 70
    bar [8, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]
    line [66, 61.3, 56.6, 51.9, 47.1, 42.4, 37.7, 33, 28.3, 23.6, 18.9, 14.1, 9.4, 4.7, 0]
```

**Linie:** Ideallinie – so viel dürfte am Ende jedes Arbeitstages noch offen sein, wenn gleichmäßig gearbeitet
wird. **Balken:** tatsächlich offene Story Points am Ende des Tages. Tage in der Zukunft stehen auf 0 und sind
deshalb leer. Liegen die Balken über der Linie, ist das Team hinter dem Plan.

Wo das Chart nicht als Grafik erscheint (manche Markdown-Vorschauen kennen Mermaid nicht), gilt die Tabelle
„Verlauf" unten. Sie ist ohnehin die Quelle.

## So wird es aktualisiert

Am besten beim Weekly jeden Donnerstag, bei Bedarf öfter:

1. Eine Story zählt erst als erledigt, wenn sie die **Definition of Done** erfüllt – also auch auf `main` ist und
   in Jira auf Done steht. Halb fertige Stories zählen nicht.
2. In der Tabelle **Stories** das Datum eintragen, an dem die Story fertig wurde.
3. In der Tabelle **Verlauf** für jeden vergangenen Arbeitstag „Offen" eintragen:
   66 minus alle Story Points, die bis einschließlich diesem Tag erledigt waren.
4. Dieselben Zahlen in die `bar`-Zeile des Charts übernehmen, in derselben Reihenfolge wie die Tage.
5. Kommt eine Story während des Sprints dazu oder fällt eine raus, unter **Änderungen am Umfang** festhalten und
   „Offen" ab diesem Tag entsprechend erhöhen oder senken. Die Ideallinie bleibt, wie sie ist.

## Stories

| Vorgang | Titel | SP | Erledigt am |
|---|---|---|---|
| SCRUM-80 | Query Logging | 5 | 19.11. |
| SCRUM-72 | MCP-Server mit Lesetools | 13 | 19.11. |
| SCRUM-73 | Lösungsschutz der KI | 8 | 19.11. |
| SCRUM-66 | Mit dem KI-Detektiv chatten | 8 | 20.11. |
| SCRUM-67 | Gestuftes Hinweissystem | 8 | 19.11. |
| SCRUM-99 | Fall 002 Der manipulierte Stundenplan | 8 | 19.11. |
| SCRUM-100 | Fall 003 Das verschwundene Preisgeld | 8 | 19.11. |
| SCRUM-101 | Fall 004 Der geheimnisvolle Login | 8 | 19.11. |
| **Summe** | | **66** | |
| SCRUM-68 | AI SQL Error Coach *(Stretch, nicht im Commitment)* | 5 | 19.11. |

## Verlauf

| Tag | Ideal | Offen |
|---|---|---|
| Do 19.11. | 66,0 | 8 |
| Fr 20.11. | 61,3 | 0 |
| Mo 23.11. | 56,6 | 0 |
| Di 24.11. | 51,9 | 0 |
| Mi 25.11. | 47,1 | 0 |
| Do 26.11. | 42,4 | 0 |
| Fr 27.11. | 37,7 | 0 |
| Mo 30.11. | 33,0 | 0 |
| Di 01.12. | 28,3 | 0 |
| Mi 02.12. | 23,6 | 0 |
| Do 03.12. | 18,9 | 0 |
| Fr 04.12. | 14,1 | 0 |
| Mo 07.12. | 9,4 | 0 |
| Mi 09.12. | 4,7 | 0 |
| Do 10.12. | 0,0 | 0 |

## Änderungen am Umfang

- **19.11.:** SCRUM-68 AI SQL Error Coach (5 SP, Stretch) hereingenommen und am selben Tag erledigt – „Offen“
  ändert sich dadurch nicht.

---

## Burndown in Jira

Jira zeichnet das Burndown-Chart selbst, sobald der Sprint dort läuft. Dafür ist keine Programmierung und kein
API-Schlüssel nötig. Die Menünamen können je nach Projektart (team-managed oder company-managed) leicht abweichen.

1. **Story Points als Schätzung einstellen.**
   Company-managed: Board → **Board-Einstellungen** → **Schätzung** → „Story Points".
   Team-managed: **Projekteinstellungen** → **Funktionen** → „Schätzung" einschalten und Story Points wählen.
2. **Story Points eintragen.** Jede Story des Sprints braucht ihre Punkte *vor* dem Sprintstart, sonst fehlen sie
   in der Ausgangshöhe.
3. **Sprint anlegen.** Im **Backlog** auf „Sprint erstellen", die acht Stories hineinziehen (SCRUM-68 nur, wenn
   der Stretch fest eingeplant werden soll – sonst später nachziehen, das erscheint dann als Umfangsänderung).
4. **Sprint starten.** „Sprint starten" mit Name „Sprint 3", Beginn 19.11., Ende 10.12. und dem Sprintziel.
5. **Arbeitsfreie Tage** (nur company-managed): Board-Einstellungen → **Arbeitstage** → den 08.12. als
   arbeitsfrei eintragen, damit die Ideallinie stimmt.
6. **Chart öffnen.** In der Seitenleiste **Berichte** → **Burndown-Diagramm** → Sprint 3 und „Story Points"
   wählen.

Was Jira dabei zählt:

- Eine Story gilt als erledigt, sobald sie in der **letzten Spalte** des Boards liegt (Done). Deshalb erst dorthin
  schieben, wenn die Definition of Done erfüllt ist.
- Stories, die nach dem Start dazukommen oder herausfallen, zeigt Jira als **Umfangsänderung** – die Linie springt
  dann nach oben oder unten.
- Wird eine Story zurück in eine frühere Spalte geschoben, steigt die Linie wieder.
- Am Sprintende fragt Jira, wohin offene Stories wandern (Backlog oder nächster Sprint).

Das Jira-Chart ist die führende Quelle. Diese Datei hält den Verlauf zusätzlich im Repository fest, damit er neben
Planung und Review nachlesbar bleibt.
