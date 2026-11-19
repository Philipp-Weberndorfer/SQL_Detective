-- Ermittlungsdaten fuer Fall #002 "Der manipulierte Stundenplan".
--
-- Schulwoche Montag, 12.10.2026, bis Freitag, 16.10.2026. Die Mathematik-Schularbeit
-- der 3AHIT war fuer Donnerstag, 15.10., 08:00 Uhr angesetzt. In der Nacht davor
-- wurde sie im Stundenplansystem auf Dienstag, 20.10., verschoben.
--
-- IDs der wichtigen Zeilen sind fest vergeben, der normale Schulbetrieb wird mit
-- generate_series erzeugt - deterministisch.
--
-- Loesungen stehen NICHT hier, sondern nur in case.json (fall-format.md, Regel 1).

-- ------------------------------------------------------------------ Personen

INSERT INTO persons (id, first_name, last_name, role, class_name) VALUES
    ( 1, 'Andrea',    'Koller',        'teacher', NULL),
    ( 2, 'Gerhard',   'Fuchs',         'teacher', NULL),
    ( 3, 'Thomas',    'Weiß',          'teacher', NULL),
    ( 4, 'Katharina', 'Reisinger',     'teacher', NULL),
    ( 5, 'Sabine',    'Moser',         'teacher', NULL),
    ( 6, 'Herbert',   'Lindner',       'teacher', NULL),
    ( 7, 'Peter',     'Wimmer',        'staff',   NULL),
    ( 8, 'Martina',   'Schmid',        'staff',   NULL),
    (10, 'Lukas',     'Berger',        'student', '3AHIT'),
    (11, 'Sarah',     'Novak',         'student', '3AHIT'),
    (12, 'Max',       'Leitner',       'student', '3AHIT'),
    (13, 'Anna',      'Hofmann',       'student', '3AHIT'),
    (14, 'David',     'Ecker',         'student', '3AHIT'),
    (15, 'Laura',     'Gruber',        'student', '3AHIT'),
    (16, 'Fabian',    'Kern',          'student', '3AHIT'),
    (17, 'Nina',      'Pfeiffer',      'student', '3AHIT'),
    (18, 'Tobias',    'Rauch',         'student', '3AHIT'),
    (19, 'Lea',       'Sommer',        'student', '3AHIT'),
    (20, 'Moritz',    'Huemer',        'student', '3AHIT'),
    (21, 'Julia',     'Kaltenböck',    'student', '3AHIT'),
    (22, 'Simon',     'Ortner',        'student', '3AHIT'),
    (23, 'Hannah',    'Zauner',        'student', '3AHIT'),
    (24, 'Elias',     'Bachmayr',      'student', '3AHIT'),
    (25, 'Sophie',    'Lechner',       'student', '3AHIT'),
    (26, 'Jonas',     'Mayrhofer',     'student', '3AHIT'),
    (27, 'Lena',      'Aichinger',     'student', '3AHIT'),
    (28, 'Paul',      'Hinterberger',  'student', '3AHIT'),
    (29, 'Marie',     'Wolfsgruber',   'student', '3AHIT'),
    (30, 'Jakob',     'Berger',        'student', '1BHIT'),
    (31, 'Emma',      'Steiner',       'student', '1BHIT'),
    (32, 'Felix',     'Brandstätter',  'student', '1BHIT'),
    (33, 'Clara',     'Neubauer',      'student', '1BHIT'),
    (34, 'Luis',      'Hager',         'student', '1BHIT'),
    (35, 'Mia',       'Kogler',        'student', '1BHIT'),
    (36, 'Noah',      'Hölzl',         'student', '1BHIT');

-- -------------------------------------------------------------------- Raeume

INSERT INTO rooms (id, name, floor) VALUES
    (1, 'Lehrerzimmer', 1),
    (2, 'Sekretariat',  0),
    (3, 'Bibliothek',   1),
    (4, 'EDV-Saal 1',   2),
    (5, 'R 2.12',       2),
    (6, 'R 2.14',       2),
    (7, 'Haupteingang', 0),
    (8, 'Klasse 3AHIT', 1),
    (9, 'Klasse 1BHIT', 1);

-- ------------------------------------------------------------- Schulrechner

INSERT INTO workstations (name, room_id, ip_address) VALUES
    ('PC-LZ-01',    1, '10.10.1.11'),
    ('PC-LZ-02',    1, '10.10.1.12'),
    ('PC-LZ-03',    1, '10.10.1.13'),
    ('PC-SEK-01',   2, '10.10.1.20'),
    ('PC-BIB-01',   3, '10.10.2.31'),
    ('PC-BIB-02',   3, '10.10.2.32'),
    ('PC-R212',     5, '10.10.2.12'),
    ('PC-R214',     6, '10.10.2.14'),
    ('PC-EDV1-01',  4, '10.10.3.41'),
    ('PC-EDV1-02',  4, '10.10.3.42'),
    ('PC-EDV1-03',  4, '10.10.3.43'),
    ('PC-EDV1-04',  4, '10.10.3.44'),
    ('PC-EDV1-05',  4, '10.10.3.45'),
    ('PC-EDV1-06',  4, '10.10.3.46');

-- ------------------------------------------------------------------- Konten

INSERT INTO user_accounts (id, person_id, username, created_at) VALUES
    (1, 1, 'akoller',    '2019-09-02'),
    (2, 2, 'gfuchs',     '2012-09-03'),
    (3, 3, 'tweiss',     '2016-09-05'),
    (4, 4, 'kreisinger', '2021-09-06'),
    (5, 5, 'smoser',     '2014-09-01'),
    (6, 6, 'hlindner',   '2010-09-06'),
    (7, 7, 'pwimmer',    '2018-03-01'),
    (8, 8, 'mschmid',    '2015-09-07');

-- Schuelerkonten: erster Buchstabe des Vornamens und Nachname, ohne Umlaute
INSERT INTO user_accounts (id, person_id, username, created_at)
SELECT id, id,
       lower(left(first_name, 1)) || lower(translate(last_name, 'äöüÄÖÜß', 'aouAOUs')),
       CASE class_name WHEN '3AHIT' THEN date '2024-09-09' ELSE date '2026-09-07' END
FROM persons
WHERE role = 'student';

-- -------------------------------------------------------------- Stundenplan

-- Die Schularbeiten mit festen IDs - so stehen sie NACH allen Aenderungen im System.
INSERT INTO lessons (id, class_name, subject, teacher_id, room_id, starts_at, ends_at, lesson_type) VALUES
    (100, '3AHIT', 'Mathematik', 1, 6, '2026-10-20 08:00', '2026-10-20 09:40', 'Schularbeit'),
    (101, '3AHIT', 'Englisch',   3, 5, '2026-10-14 09:50', '2026-10-14 11:30', 'Schularbeit'),
    (102, '1BHIT', 'Mathematik', 1, 6, '2026-10-16 08:00', '2026-10-16 09:40', 'Schularbeit');

-- Der normale Unterricht der Woche (Wochentag 1 = Montag, 12.10.)
INSERT INTO lessons (class_name, subject, teacher_id, room_id, starts_at, ends_at, lesson_type)
SELECT t.class_name, t.subject, t.teacher_id, t.room_id,
       (date '2026-10-12' + (t.weekday - 1)) + t.starts::time,
       (date '2026-10-12' + (t.weekday - 1)) + t.ends::time,
       'Unterricht'
FROM (VALUES
    ('3AHIT', 1, 'Englisch',        3, 8, '08:00', '09:40'),
    ('3AHIT', 1, 'Mathematik',      1, 8, '09:50', '11:30'),
    ('3AHIT', 1, 'Programmieren',   4, 4, '12:30', '14:10'),
    ('3AHIT', 2, 'Deutsch',         5, 8, '08:00', '09:40'),
    ('3AHIT', 2, 'Netzwerktechnik', 2, 8, '09:50', '11:30'),
    ('3AHIT', 2, 'Mathematik',      1, 8, '12:30', '14:10'),
    ('3AHIT', 3, 'Programmieren',   4, 4, '08:00', '09:40'),
    ('3AHIT', 3, 'Geschichte',      6, 8, '12:30', '14:10'),
    ('3AHIT', 4, 'Deutsch',         5, 8, '09:50', '11:30'),
    ('3AHIT', 4, 'Netzwerktechnik', 2, 8, '12:30', '14:10'),
    ('3AHIT', 5, 'Datenbanken',     4, 4, '08:00', '09:40'),
    ('3AHIT', 5, 'Mathematik',      1, 8, '09:50', '11:30'),
    ('1BHIT', 1, 'Mathematik',      1, 9, '08:00', '09:40'),
    ('1BHIT', 1, 'Deutsch',         5, 9, '09:50', '11:30'),
    ('1BHIT', 1, 'Turnen',          6, 9, '12:30', '14:10'),
    ('1BHIT', 2, 'Englisch',        3, 9, '08:00', '09:40'),
    ('1BHIT', 2, 'Programmieren',   4, 4, '09:50', '11:30'),
    ('1BHIT', 3, 'Deutsch',         5, 9, '08:00', '09:40'),
    ('1BHIT', 3, 'Mathematik',      1, 9, '09:50', '11:30'),
    ('1BHIT', 3, 'Physik',          2, 9, '12:30', '14:10'),
    ('1BHIT', 4, 'Englisch',        3, 9, '08:00', '09:40'),
    ('1BHIT', 4, 'Geschichte',      6, 9, '09:50', '11:30'),
    ('1BHIT', 4, 'Programmieren',   4, 4, '12:30', '14:10'),
    ('1BHIT', 5, 'Englisch',        3, 9, '09:50', '11:30')
) AS t(class_name, weekday, subject, teacher_id, room_id, starts, ends);

-- --------------------------------------------------------- Aenderungsprotokoll

INSERT INTO schedule_changes (lesson_id, changed_by, changed_at, field, old_value, new_value) VALUES
    (100, 1, '2026-10-01 09:12', 'raum',   'R 2.12',          'R 2.14'),
    (101, 3, '2026-10-05 11:40', 'raum',   'Klasse 3AHIT',    'R 2.12'),
    (102, 1, '2026-10-07 10:02', 'raum',   'Klasse 1BHIT',    'R 2.14'),
    (100, 1, '2026-10-14 22:47', 'termin', 'Do 15.10. 08:00', 'Di 20.10. 08:00');

-- Alltag: Supplierungen, Raumtausch, verschobene Stunden
INSERT INTO schedule_changes (lesson_id, changed_by, changed_at, field, old_value, new_value)
SELECT l.id, c.changed_by, c.changed_at::timestamp, c.field, c.old_value, c.new_value
FROM (VALUES
    ('1BHIT', 'Turnen',        '2026-10-12 12:30', 8, '2026-10-12 07:52', 'lehrkraft', 'Lindner',         'Fuchs'),
    ('1BHIT', 'Mathematik',    '2026-10-12 08:00', 1, '2026-10-12 07:35', 'raum',      'Klasse 1BHIT',    'R 2.14'),
    ('3AHIT', 'Programmieren', '2026-10-12 12:30', 4, '2026-10-08 13:00', 'raum',      'EDV-Saal 1',      'Bibliothek'),
    ('1BHIT', 'Physik',        '2026-10-14 12:30', 2, '2026-10-09 10:15', 'raum',      'Klasse 1BHIT',    'R 2.12'),
    ('3AHIT', 'Geschichte',    '2026-10-14 12:30', 8, '2026-10-13 14:20', 'raum',      'Klasse 3AHIT',    'Bibliothek'),
    ('1BHIT', 'Englisch',      '2026-10-16 09:50', 3, '2026-10-14 13:30', 'termin',    'Fr 16.10. 09:50', 'Fr 16.10. 12:30'),
    ('3AHIT', 'Datenbanken',   '2026-10-16 08:00', 4, '2026-10-14 15:10', 'termin',    'Fr 16.10. 08:00', 'Fr 16.10. 12:30'),
    ('3AHIT', 'Deutsch',       '2026-10-15 09:50', 8, '2026-10-15 07:40', 'lehrkraft', 'Moser',           'Weiß')
) AS c(class_name, subject, lesson_start, changed_by, changed_at, field, old_value, new_value)
JOIN lessons l ON l.class_name = c.class_name AND l.subject = c.subject AND l.starts_at = c.lesson_start::timestamp;

-- Den aktuellen Stand der geaenderten Stunden nachziehen
UPDATE lessons l SET room_id = r.id
FROM schedule_changes c JOIN rooms r ON r.name = c.new_value
WHERE c.lesson_id = l.id AND c.field = 'raum' AND l.id < 100;

UPDATE lessons l SET teacher_id = p.id
FROM schedule_changes c JOIN persons p ON p.last_name = c.new_value AND p.role = 'teacher'
WHERE c.lesson_id = l.id AND c.field = 'lehrkraft';

UPDATE lessons SET starts_at = '2026-10-16 12:30', ends_at = '2026-10-16 14:10'
WHERE id IN (SELECT lesson_id FROM schedule_changes WHERE field = 'termin' AND lesson_id < 100);

-- ---------------------------------------------------------------- Anmeldungen

-- Lehrkraefte melden sich jeden Schultag am Rechner im Lehrerzimmer an.
INSERT INTO logins (account_id, login_time, ip_address)
SELECT a.id, d + interval '7 hours 30 minutes' + a.id * interval '1 minute', '10.10.1.1' || (a.id % 3 + 1)
FROM user_accounts a
JOIN persons p ON p.id = a.person_id
CROSS JOIN generate_series(timestamp '2026-10-12', timestamp '2026-10-16', interval '1 day') AS d
WHERE p.role = 'teacher';

-- Das Sekretariat traegt Supplierungen ein.
INSERT INTO logins (account_id, login_time, ip_address)
SELECT 8, d + interval '7 hours 45 minutes', '10.10.1.20'
FROM generate_series(timestamp '2026-10-12', timestamp '2026-10-16', interval '1 day') AS d;

-- Schuelerinnen und Schueler im EDV-Saal
INSERT INTO logins (account_id, login_time, ip_address)
SELECT a.id, s.day + s.at + (a.id % 6) * interval '1 minute', '10.10.3.4' || (a.id % 6 + 1)
FROM user_accounts a
JOIN persons p ON p.id = a.person_id
JOIN (VALUES
    ('3AHIT', timestamp '2026-10-12', interval '12 hours 35 minutes'),
    ('3AHIT', timestamp '2026-10-14', interval '8 hours 5 minutes'),
    ('3AHIT', timestamp '2026-10-16', interval '12 hours 35 minutes'),
    ('1BHIT', timestamp '2026-10-13', interval '9 hours 55 minutes'),
    ('1BHIT', timestamp '2026-10-15', interval '12 hours 35 minutes')
) AS s(class_name, day, at) ON s.class_name = p.class_name;

-- Schuelerinnen und Schueler schauen abends von zu Hause in den Stundenplan.
-- Jeder Haushalt hat seine eigene IP-Adresse.
INSERT INTO logins (account_id, login_time, ip_address)
SELECT a.id, d + interval '18 hours' + (a.id * 7 % 150) * interval '1 minute',
       '178.190.' || a.id || '.' || (a.id * 7 % 200 + 10)
FROM user_accounts a
JOIN persons p ON p.id = a.person_id
CROSS JOIN generate_series(timestamp '2026-10-11', timestamp '2026-10-15', interval '1 day') AS d
WHERE p.role = 'student'
  AND p.id NOT IN (10, 30)
  AND (p.id + extract(day FROM d)::int) % 3 = 0;

-- Anmeldungen ausserhalb des Alltags
INSERT INTO logins (account_id, login_time, ip_address) VALUES
    ( 1, '2026-10-11 19:05', '91.141.5.88'),     -- Frau Koller korrigiert zu Hause
    (30, '2026-10-11 17:02', '84.115.23.7'),
    (10, '2026-10-12 18:20', '84.115.23.7'),
    (10, '2026-10-14 22:31', '84.115.23.7'),
    ( 1, '2026-10-14 22:41', '84.115.23.7');

-- ----------------------------------------------------------- Zutrittssystem

-- Lehrkraefte: morgens und nach der dritten Stunde ins Lehrerzimmer
INSERT INTO access_logs (person_id, room_id, access_time)
SELECT p.id, 1, d + v.t + p.id * interval '1 minute'
FROM persons p
CROSS JOIN generate_series(timestamp '2026-10-12', timestamp '2026-10-16', interval '1 day') AS d
CROSS JOIN (VALUES (interval '7 hours 25 minutes'), (interval '11 hours 35 minutes')) AS v(t)
WHERE p.role = 'teacher';

-- Schuelerinnen und Schueler kommen durch den Haupteingang
INSERT INTO access_logs (person_id, room_id, access_time)
SELECT p.id, 7, d + interval '7 hours 35 minutes' + (p.id % 15) * interval '1 minute'
FROM persons p
CROSS JOIN generate_series(timestamp '2026-10-12', timestamp '2026-10-16', interval '1 day') AS d
WHERE p.role = 'student';

-- Schulwart und Sekretariat
INSERT INTO access_logs (person_id, room_id, access_time)
SELECT s.person_id, s.room_id, d + s.t
FROM generate_series(timestamp '2026-10-12', timestamp '2026-10-16', interval '1 day') AS d
CROSS JOIN (VALUES (7, 7, interval '6 hours 30 minutes'), (8, 2, interval '7 hours 40 minutes')) AS s(person_id, room_id, t);

-- Geschichte der 3AHIT am Mittwoch in der Bibliothek
INSERT INTO access_logs (person_id, room_id, access_time)
SELECT id, 3, timestamp '2026-10-14 12:25' + (id % 5) * interval '1 minute'
FROM persons
WHERE class_name = '3AHIT';

-- Besuche im Lehrerzimmer, die nicht zum Alltag gehoeren
INSERT INTO access_logs (person_id, room_id, access_time) VALUES
    (10, 1, '2026-10-12 10:05'),
    (11, 1, '2026-10-13 11:50'),
    ( 7, 1, '2026-10-13 17:30'),
    (31, 1, '2026-10-14 09:30'),
    (12, 1, '2026-10-15 08:10');

-- ------------------------------------------------------------- Zeugenaussagen

INSERT INTO witness_statements (person_id, statement, recorded_at) VALUES
    ( 1, 'Am Mittwochabend war ich im Landestheater in Linz, mein Handy war aus. Am Donnerstag stand ich um 8 Uhr '
         || 'mit den Angaben in R 2.14 – und nur vier Schüler waren da. Den Termin habe ich sicher nicht verschoben. '
         || 'Am Montag in der Mathestunde wollte übrigens Lukas aufs WC und war eine Viertelstunde weg.',
     '2026-10-15 10:00'),
    ( 7, 'Beim Putzen im Lehrerzimmer ist mir aufgefallen, dass am Bildschirm von Frau Koller ein gelber Zettel klebt. '
         || 'Da steht ihr Benutzername drauf und darunter etwas, das wie ein Passwort aussieht.',
     '2026-10-15 11:30'),
    (10, 'Am Mittwoch war ich bis halb elf beim Fußballtraining in Thalheim und bin dann sofort ins Bett. '
         || 'Einen Computer hatte ich an dem Abend gar nicht in der Hand.',
     '2026-10-15 12:15'),
    (30, 'Am Mittwoch war ich bei meiner Oma in Gunskirchen und habe dort übernachtet. Am Sonntag habe ich am '
         || 'Familien-PC meinen Stundenplan angeschaut, sonst nicht.',
     '2026-10-15 12:40'),
    (11, 'Ich war am Dienstag im Lehrerzimmer, um bei Herrn Fuchs mein Referat abzugeben. Das hat zwei Minuten gedauert.',
     '2026-10-15 13:05'),
    ( 2, 'Sarah Novak hat mir am Dienstag in der großen Pause ihr Referat gebracht. Sie stand die ganze Zeit neben mir.',
     '2026-10-15 13:20'),
    (12, 'Ja, ich habe mich als Klassensprecher beschwert, dass zwei Schularbeiten in einer Woche zu viel sind. '
         || 'Aber verschoben habe ich nichts – ich wüsste gar nicht, wie das geht.',
     '2026-10-15 13:45'),
    (31, 'Ich habe am Mittwoch nur meine Entschuldigung ins Fach von Frau Moser gelegt.',
     '2026-10-16 09:10');
