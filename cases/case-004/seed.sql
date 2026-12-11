-- Ermittlungsdaten fuer Fall #004 "Der geheimnisvolle Login".
--
-- Schulwoche Montag, 02.11.2026, bis Freitag, 06.11.2026. In der Nacht auf
-- Samstag, 07.11., meldete sich jemand mit dem Konto von Frau Reiter im
-- Notensystem an und aenderte drei Noten der 4BHIT.
--
-- IDs der wichtigen Zeilen sind fest vergeben, der Alltag (Noten, WLAN,
-- Anmeldungen) wird mit generate_series erzeugt - deterministisch.
--
-- Loesungen stehen NICHT hier, sondern nur in case.json (fall-format.md, Regel 1).

-- ------------------------------------------------------------------ Personen

INSERT INTO persons (id, first_name, last_name, role, class_name) VALUES
    ( 1, 'Monika',    'Reiter',      'teacher', NULL),
    ( 2, 'Harald',    'Bauer',       'teacher', NULL),
    ( 3, 'Christine', 'Wolf',        'teacher', NULL),
    ( 4, 'Gerhard',   'Fuchs',       'teacher', NULL),
    ( 5, 'Johann',    'Rammer',      'staff',   NULL),
    ( 6, 'Martina',   'Schmid',      'staff',   NULL),
    (10, 'Florian',   'Pichler',     'student', '4BHIT'),
    (11, 'Elias',     'Haider',      'student', '4BHIT'),
    (12, 'Jana',      'Wimmer',      'student', '4BHIT'),
    (13, 'Moritz',    'Zehetner',    'student', '4BHIT'),
    (14, 'Leonie',    'Aigner',      'student', '4BHIT'),
    (15, 'Samuel',    'Riedl',       'student', '4BHIT'),
    (16, 'Theresa',   'Brandl',      'student', '4BHIT'),
    (17, 'Paul',      'Gruber',      'student', '4BHIT'),
    (18, 'Anna',      'Lindorfer',   'student', '4BHIT'),
    (19, 'Jonas',     'Aichhorn',    'student', '4BHIT'),
    (20, 'Lena',      'Stadler',     'student', '4BHIT'),
    (21, 'Tobias',    'Hauser',      'student', '4BHIT'),
    (22, 'Sarah',     'Kirchmair',   'student', '4BHIT'),
    (23, 'Niklas',    'Ebner',       'student', '4BHIT'),
    (24, 'Valentina', 'Huber',       'student', '4BHIT'),
    (25, 'Matthias',  'Brunmayr',    'student', '4BHIT'),
    (26, 'Laura',     'Mairinger',   'student', '4BHIT'),
    (27, 'Fabian',    'Edlinger',    'student', '4BHIT'),
    (28, 'Hannah',    'Pointner',    'student', '4BHIT'),
    (29, 'David',     'Starzer',     'student', '4BHIT'),
    (30, 'Kilian',    'Ortner',      'student', '2AHIT'),
    (31, 'Mira',      'Lehner',      'student', '3BHIT'),
    (32, 'Jakob',     'Wiesinger',   'student', '1AHIT'),
    (33, 'Selina',    'Hametner',    'student', '2BHIT');

-- ------------------------------------------------------------------- Konten

INSERT INTO accounts (id, person_id, username, role) VALUES
    (1, 1,    'mreiter',    'teacher'),
    (2, 2,    'hbauer',     'teacher'),
    (3, 3,    'cwolf',      'teacher'),
    (4, 4,    'gfuchs',     'teacher'),
    (5, 5,    'jrammer',    'staff'),
    (6, 6,    'mschmid',    'staff'),
    (7, NULL, 'svc-backup', 'service');

-- Schuelerkonten: Konto-ID = 100 + Personen-ID
INSERT INTO accounts (id, person_id, username, role)
SELECT 100 + id, id, lower(left(first_name, 1)) || lower(translate(last_name, 'äöüÄÖÜß', 'aouAOUs')), 'student'
FROM persons
WHERE role = 'student';

-- --------------------------------------------------------------- Schuelerheim

INSERT INTO dorm_residents (person_id, dorm_room) VALUES
    (10, 'H-204'), (11, 'H-204'),
    (13, 'H-201'), (17, 'H-201'),
    (14, 'H-110'),
    (15, 'H-203'), (19, 'H-203'),
    (16, 'H-112'),
    (21, 'H-202'), (23, 'H-202'),
    (30, 'H-205'), (32, 'H-205'),
    (31, 'H-111'), (33, 'H-111');

INSERT INTO dorm_signouts (person_id, leave_at, return_at, destination) VALUES
    (10, '2026-11-02 16:00', '2026-11-02 19:00', 'Zahnarzt'),
    (16, '2026-11-03 17:00', '2026-11-03 21:30', 'Volleyballtraining'),
    (15, '2026-11-04 15:00', '2026-11-05 07:30', 'Arzttermin zu Hause'),
    (11, '2026-11-06 14:00', '2026-11-08 19:00', 'Steyr'),
    (17, '2026-11-06 13:45', '2026-11-08 18:30', 'Wels'),
    (19, '2026-11-06 14:10', '2026-11-08 19:15', 'Linz'),
    (21, '2026-11-06 13:30', '2026-11-08 18:00', 'Vöcklabruck'),
    (23, '2026-11-06 15:20', '2026-11-08 20:00', 'Ried im Innkreis'),
    (30, '2026-11-06 14:05', '2026-11-08 18:45', 'Gmunden'),
    (31, '2026-11-06 13:50', '2026-11-08 19:30', 'Grieskirchen'),
    (32, '2026-11-06 14:30', '2026-11-08 18:10', 'Eferding'),
    (33, '2026-11-06 15:00', '2026-11-08 19:45', 'Schärding');

-- ------------------------------------------------------------------- Geraete

INSERT INTO devices (id, label, device_type, owner_id) VALUES
    ( 1, 'NB-0410', 'notebook', 10),
    ( 2, 'PH-1010', 'phone',    10),
    ( 3, 'NB-0417', 'notebook', 11),
    ( 4, 'PH-1011', 'phone',    11),
    ( 5, 'PH-1013', 'phone',    13),
    ( 6, 'NB-0413', 'notebook', 13),
    ( 7, 'PH-1014', 'phone',    14),
    ( 8, 'PH-1015', 'phone',    15),
    ( 9, 'PH-1016', 'phone',    16),
    (10, 'PH-1017', 'phone',    17),
    (11, 'NB-0419', 'notebook', 19),
    (12, 'PH-1021', 'phone',    21),
    (13, 'PH-1023', 'phone',    23),
    (14, 'PH-1030', 'phone',    30),
    (15, 'PH-1031', 'phone',    31),
    (16, 'PH-1032', 'phone',    32),
    (17, 'NB-0418', 'notebook', 17),
    (18, 'PH-1033', 'phone',    33),
    (19, 'NB-0412', 'notebook', 12),
    (20, 'NB-0420', 'notebook', 20);

-- ---------------------------------------------------------------------- WLAN

-- Abends im Schuelerheim, Montag bis Donnerstag - nur wer laut Abmeldebuch da war.
-- Jedes Geraet bekommt dabei immer dieselbe Adresse 10.30.4.(20 + Geraete-ID).
INSERT INTO wlan_sessions (device_id, network, ip_address, started_at, ended_at)
SELECT d.id, 'Schülerheim', '10.30.4.' || (20 + d.id),
       day + interval '18 hours' + d.id * interval '1 minute',
       day + interval '31 hours'
FROM devices d
JOIN dorm_residents r ON r.person_id = d.owner_id
CROSS JOIN generate_series(timestamp '2026-11-02', timestamp '2026-11-05', interval '1 day') AS day
WHERE NOT EXISTS (
    SELECT 1 FROM dorm_signouts s
    WHERE s.person_id = d.owner_id
      AND s.leave_at <= day + interval '22 hours' AND s.return_at >= day + interval '22 hours');

-- Freitagnacht: nur die Geraete derer, die im Heim geblieben sind
INSERT INTO wlan_sessions (device_id, network, ip_address, started_at, ended_at)
SELECT d.id, 'Schülerheim', '10.30.4.' || (20 + d.id),
       timestamp '2026-11-06 18:00' + d.id * interval '1 minute',
       timestamp '2026-11-07 07:30'
FROM devices d
JOIN dorm_residents r ON r.person_id = d.owner_id
WHERE NOT EXISTS (
    SELECT 1 FROM dorm_signouts s
    WHERE s.person_id = d.owner_id
      AND s.leave_at <= timestamp '2026-11-07 02:00' AND s.return_at >= timestamp '2026-11-07 02:00');

-- Ein Notebook, das in dieser Nacht nicht haette online sein duerfen
INSERT INTO wlan_sessions (device_id, network, ip_address, started_at, ended_at) VALUES
    (3, 'Schülerheim', '10.30.4.37', '2026-11-06 21:40', '2026-11-07 02:40');

-- Tagsueber im Schul-WLAN: Notebooks der 4BHIT
INSERT INTO wlan_sessions (device_id, network, ip_address, started_at, ended_at)
SELECT d.id, 'Schule', '10.20.7.' || (40 + d.id),
       day + interval '7 hours 50 minutes',
       day + interval '13 hours 30 minutes'
FROM devices d
JOIN persons p ON p.id = d.owner_id
CROSS JOIN generate_series(timestamp '2026-11-02', timestamp '2026-11-06', interval '1 day') AS day
WHERE d.device_type = 'notebook' AND p.class_name = '4BHIT';

-- ---------------------------------------------------------------- Anmeldungen

-- Lehrkraefte jeden Morgen vom eigenen Rechner im Lehrerzimmer
INSERT INTO login_events (account_id, login_at, ip_address)
SELECT a.id, day + interval '7 hours 40 minutes' + a.id * interval '1 minute', '10.10.1.' || (10 + a.id)
FROM accounts a
CROSS JOIN generate_series(timestamp '2026-11-02', timestamp '2026-11-06', interval '1 day') AS day
WHERE a.role = 'teacher';

-- Sekretariat und Heimleitung
INSERT INTO login_events (account_id, login_at, ip_address)
SELECT x.account_id, day + x.at, x.ip
FROM generate_series(timestamp '2026-11-02', timestamp '2026-11-06', interval '1 day') AS day
CROSS JOIN (VALUES (6, interval '7 hours 50 minutes', '10.10.1.20'),
                   (5, interval '16 hours',           '10.30.0.2')) AS x(account_id, at, ip);

-- Die Datensicherung meldet sich jede Nacht um 02:00 an
INSERT INTO login_events (account_id, login_at, ip_address)
SELECT 7, night + interval '2 hours', '10.10.0.5'
FROM generate_series(timestamp '2026-11-03', timestamp '2026-11-07', interval '1 day') AS night;

-- Heimbewohner schauen abends vom Handy aus ihre Noten an
INSERT INTO login_events (account_id, login_at, ip_address)
SELECT 100 + d.owner_id, w.started_at + interval '2 hours', w.ip_address
FROM wlan_sessions w
JOIN devices d ON d.id = w.device_id
WHERE w.network = 'Schülerheim' AND d.device_type = 'phone'
  AND w.started_at < timestamp '2026-11-06'
  AND (w.device_id + extract(day FROM w.started_at)::int) % 2 = 0;

-- Alle anderen von zu Hause
INSERT INTO login_events (account_id, login_at, ip_address)
SELECT 100 + p.id, day + interval '19 hours' + (p.id % 40) * interval '1 minute',
       '83.164.' || p.id || '.' || (p.id * 3 % 200 + 20)
FROM persons p
CROSS JOIN generate_series(timestamp '2026-11-02', timestamp '2026-11-05', interval '1 day') AS day
WHERE p.role = 'student'
  AND p.id NOT IN (SELECT person_id FROM dorm_residents)
  AND (p.id + extract(day FROM day)::int) % 3 = 0;

-- Anmeldungen ausserhalb des Alltags
INSERT INTO login_events (account_id, login_at, ip_address) VALUES
    (  1, '2026-11-03 10:12:00', '10.20.7.43'),   -- im Unterricht, Lehrer-PC defekt
    (  1, '2026-11-07 02:13:05', '10.30.4.37'),
    (110, '2026-11-07 02:26:40', '10.30.4.22');

-- ---------------------------------------------------------------------- Noten

-- Alle Noten der 4BHIT in Mathematik, Englisch und Deutsch - ausser den drei
-- Faechern, die unten von Hand stehen.
INSERT INTO grade_entries (student_id, subject, title, grade, entered_at, entered_by)
SELECT p.id, t.subject, t.title,
       1 + (p.id * 7 + t.subject_no * 3 + t.title_no * 5) % 4,
       t.entered::timestamp, t.teacher_account
FROM persons p
CROSS JOIN (VALUES
    ('Mathematik', 1, '1. Test',        1, '2026-09-25 15:00', 1),
    ('Mathematik', 1, '1. Schularbeit', 2, '2026-10-09 15:00', 1),
    ('Mathematik', 1, '2. Test',        3, '2026-10-23 15:00', 1),
    ('Mathematik', 1, '2. Schularbeit', 4, '2026-11-04 15:00', 1),
    ('Englisch',   2, '1. Schularbeit', 1, '2026-10-02 15:00', 1),
    ('Englisch',   2, '1. Test',        2, '2026-10-16 15:00', 1),
    ('Englisch',   2, '2. Schularbeit', 3, '2026-11-03 15:00', 1),
    ('Deutsch',    3, '1. Schularbeit', 1, '2026-10-07 15:00', 2),
    ('Deutsch',    3, '2. Schularbeit', 2, '2026-11-05 15:00', 2)
) AS t(subject, subject_no, title, title_no, entered, teacher_account)
WHERE p.class_name = '4BHIT'
  AND (p.id, t.subject) NOT IN ((10, 'Mathematik'), (11, 'Mathematik'), (12, 'Englisch'));

INSERT INTO grade_entries (student_id, subject, title, grade, entered_at, entered_by) VALUES
    (10, 'Mathematik', '1. Test',        5, '2026-09-25 15:00', 1),
    (10, 'Mathematik', '1. Schularbeit', 4, '2026-10-09 15:00', 1),
    (10, 'Mathematik', '2. Test',        5, '2026-10-23 15:00', 1),
    (10, 'Mathematik', '2. Schularbeit', 5, '2026-11-04 15:00', 1),
    (11, 'Mathematik', '1. Test',        3, '2026-09-25 15:00', 1),
    (11, 'Mathematik', '1. Schularbeit', 4, '2026-10-09 15:00', 1),
    (11, 'Mathematik', '2. Test',        3, '2026-10-23 15:00', 1),
    (11, 'Mathematik', '2. Schularbeit', 4, '2026-11-04 15:00', 1),
    (12, 'Englisch',   '1. Schularbeit', 1, '2026-10-02 15:00', 1),
    (12, 'Englisch',   '1. Test',        2, '2026-10-16 15:00', 1),
    (12, 'Englisch',   '2. Schularbeit', 2, '2026-11-03 15:00', 1);

-- Nachtraegliche Aenderungen
INSERT INTO grade_changes (entry_id, old_grade, new_grade, changed_at, changed_by, reason)
SELECT e.id, c.old_grade, c.new_grade, c.changed_at::timestamp, c.changed_by, c.reason
FROM (VALUES
    (23, 'Deutsch',    '1. Schularbeit', 5, 4, '2026-11-02 09:15:00', 2, 'Rechenfehler bei der Punkteauswertung'),
    (20, 'Deutsch',    '2. Schularbeit', 3, 2, '2026-11-06 10:20:00', 2, 'Zweitkorrektur'),
    (21, 'Mathematik', '2. Test',        4, 3, '2026-11-06 11:05:00', 1, 'Nachkorrektur'),
    (10, 'Mathematik', '2. Schularbeit', 5, 2, '2026-11-07 02:14:30', 1, NULL),
    (12, 'Englisch',   '2. Schularbeit', 2, 1, '2026-11-07 02:17:10', 1, NULL),
    (11, 'Mathematik', '2. Schularbeit', 4, 3, '2026-11-07 02:20:45', 1, NULL)
) AS c(student_id, subject, title, old_grade, new_grade, changed_at, changed_by, reason)
JOIN grade_entries e ON e.student_id = c.student_id AND e.subject = c.subject AND e.title = c.title;

-- grade_entries zeigt den Stand NACH den Aenderungen
UPDATE grade_entries e SET grade = c.new_grade
FROM grade_changes c
WHERE c.entry_id = e.id;

-- ------------------------------------------------------------- Zeugenaussagen

INSERT INTO witness_statements (person_id, statement, recorded_at) VALUES
    ( 1, 'In der Nacht auf Samstag habe ich geschlafen, mein Laptop war zu. Am Dienstag war im Unterricht der '
         || 'Lehrer-PC kaputt, da habe ich die Noten kurz auf dem Notebook von Elias Haider eingetragen. Ob der '
         || 'Browser dabei mein Passwort gespeichert hat, weiß ich nicht.',
     '2026-11-09 08:30'),
    (11, 'Ich bin am Freitag um 14 Uhr zu meinen Eltern nach Steyr gefahren und war bis Sonntagabend dort. Mein '
         || 'Notebook lag im Zimmer, gesperrt war es nicht.',
     '2026-11-09 09:15'),
    (10, 'Um 22 Uhr war Licht aus, ich habe die ganze Nacht durchgeschlafen. Mit dem Notebook von Elias habe ich '
         || 'nichts zu tun.',
     '2026-11-09 09:40'),
    (12, 'Ich wohne nicht im Heim, ich war am Wochenende mit meinen Eltern in Wels. Dass meine Englischnote '
         || 'geändert wurde, wusste ich nicht.',
     '2026-11-09 10:05'),
    ( 5, 'Laut Abmeldebuch waren in der Nacht auf Samstag nur fünf Bewohner im Heim. Um 22 Uhr habe ich meine '
         || 'Runde gemacht, da war es ruhig. Die Zimmer sperren die Bewohner selbst ab.',
     '2026-11-09 10:30');
