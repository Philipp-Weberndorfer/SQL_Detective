-- Ermittlungsdaten fuer Fall #003 "Das verschwundene Preisgeld".
--
-- Schulfest am Freitag, 23.10.2026, 14:00 bis 20:00 Uhr. Der Reinerloes sollte
-- das Preisgeld fuer den Programmierwettbewerb finanzieren. Die Getraenke waren
-- am Abend ausverkauft - trotzdem fehlt in der Abrechnung mehr als das Preisgeld.
--
-- Der normale Verkauf wird mit generate_series erzeugt - deterministisch.
-- Loesungen stehen NICHT hier, sondern nur in case.json (fall-format.md, Regel 1).

-- ------------------------------------------------------------------ Personen

INSERT INTO persons (id, first_name, last_name, role, class_name) VALUES
    ( 1, 'Markus',     'Eder',        'teacher', NULL),
    ( 2, 'Sabine',     'Moser',       'teacher', NULL),
    ( 3, 'Herbert',    'Lindner',     'teacher', NULL),
    ( 4, 'Gerhard',    'Fuchs',       'teacher', NULL),
    ( 5, 'Thomas',     'Weiß',        'teacher', NULL),
    ( 6, 'Petra',      'Lang',        'parent',  NULL),
    ( 7, 'Josef',      'Pichler',     'parent',  NULL),
    ( 8, 'Brigitte',   'Auer',        'parent',  NULL),
    ( 9, 'Wolfgang',   'Kainz',       'parent',  NULL),
    (10, 'Kevin',      'Hofstätter',  'student', '3BHIT'),
    (11, 'Nina',       'Gruber',      'student', '3BHIT'),
    (12, 'Lisa',       'Wallner',     'student', '3BHIT'),
    (13, 'Tim',        'Reiter',      'student', '3BHIT'),
    (14, 'Selina',     'Brunner',     'student', '3BHIT'),
    (15, 'Dominik',    'Fellner',     'student', '3BHIT'),
    (16, 'Jana',       'Kreuzer',     'student', '2AHIT'),
    (17, 'Lukas',      'Seidl',       'student', '2AHIT'),
    (18, 'Katharina',  'Ploner',      'student', '2AHIT'),
    (19, 'Marcel',     'Doppler',     'student', '2AHIT'),
    (20, 'Emily',      'Wagner',      'student', '1AHIT'),
    (21, 'Ben',        'Schuster',    'student', '1AHIT'),
    (22, 'Lara',       'Mittermayr',  'student', '1AHIT'),
    (23, 'Florian',    'Hackl',       'student', '4AHIT'),
    (24, 'Vanessa',    'Rieder',      'student', '4AHIT'),
    (25, 'Patrick',    'Stöger',      'student', '4AHIT'),
    (26, 'Sebastian',  'Lehner',      'student', '2BHIT'),
    (27, 'Melanie',    'Stockinger',  'student', '2BHIT'),
    (28, 'Daniel',     'Pühringer',   'student', '2BHIT'),
    (29, 'Martina',    'Schmid',      'staff',   NULL),
    (30, 'Peter',      'Wimmer',      'staff',   NULL);

-- ------------------------------------------------------------------- Staende

INSERT INTO stands (id, name, organizer, supervisor_id) VALUES
    (1, 'Getränkestand', '3BHIT',        1),
    (2, 'Waffelstand',   '2AHIT',        2),
    (3, 'Grillstand',    'Elternverein', 7),
    (4, 'Kuchenbuffet',  '1AHIT',        3),
    (5, 'Kaffeehaus',    'Elternverein', 6),
    (6, 'Tombola',       '4AHIT',        4),
    (7, 'Popcornstand',  '2BHIT',        5);

INSERT INTO products (stand_id, name, price) VALUES
    (1, 'Cola',                2.50),
    (1, 'Mineralwasser',       2.00),
    (1, 'Apfelsaft gespritzt', 2.50),
    (1, 'Eistee',              2.50),
    (2, 'Waffel mit Zucker',   2.00),
    (2, 'Waffel mit Nutella',  3.00),
    (3, 'Bratwurst',           4.00),
    (3, 'Käsekrainer',         4.50),
    (3, 'Gemüselaibchen',      4.00),
    (4, 'Kuchenstück',         2.50),
    (4, 'Muffin',              2.00),
    (5, 'Kaffee',              2.00),
    (5, 'Cappuccino',          2.80),
    (5, 'Tee',                 1.50),
    (6, 'Los',                 1.00),
    (7, 'Popcorn klein',       1.50),
    (7, 'Popcorn groß',        2.50);

-- ---------------------------------------------------------------- Schichtplan

INSERT INTO shifts (stand_id, person_id, task, starts_at, ends_at) VALUES
    (1, 11, 'Kassa',   '2026-10-23 14:00', '2026-10-23 16:00'),
    (1, 10, 'Kassa',   '2026-10-23 16:00', '2026-10-23 18:40'),
    (1, 12, 'Kassa',   '2026-10-23 18:40', '2026-10-23 20:00'),
    (1, 13, 'Ausgabe', '2026-10-23 14:00', '2026-10-23 18:00'),
    (1, 14, 'Ausgabe', '2026-10-23 16:00', '2026-10-23 20:00'),
    (1, 15, 'Ausgabe', '2026-10-23 18:00', '2026-10-23 20:00'),
    (2, 16, 'Kassa',   '2026-10-23 14:00', '2026-10-23 16:00'),
    (2, 17, 'Kassa',   '2026-10-23 16:00', '2026-10-23 18:00'),
    (2, 18, 'Kassa',   '2026-10-23 18:00', '2026-10-23 20:00'),
    (2, 19, 'Ausgabe', '2026-10-23 14:00', '2026-10-23 20:00'),
    (3,  8, 'Kassa',   '2026-10-23 14:00', '2026-10-23 17:00'),
    (3,  9, 'Kassa',   '2026-10-23 17:00', '2026-10-23 20:00'),
    (3,  7, 'Ausgabe', '2026-10-23 14:00', '2026-10-23 20:00'),
    (4, 20, 'Kassa',   '2026-10-23 14:00', '2026-10-23 16:00'),
    (4, 21, 'Kassa',   '2026-10-23 16:00', '2026-10-23 18:00'),
    (4, 22, 'Kassa',   '2026-10-23 18:00', '2026-10-23 20:00'),
    (5,  6, 'Kassa',   '2026-10-23 14:00', '2026-10-23 17:00'),
    (5, 29, 'Kassa',   '2026-10-23 17:00', '2026-10-23 20:00'),
    (6, 23, 'Kassa',   '2026-10-23 14:00', '2026-10-23 16:00'),
    (6, 24, 'Kassa',   '2026-10-23 16:00', '2026-10-23 18:00'),
    (6, 25, 'Kassa',   '2026-10-23 18:00', '2026-10-23 20:00'),
    (6, 30, 'Ausgabe', '2026-10-23 14:00', '2026-10-23 20:00'),
    (7, 26, 'Kassa',   '2026-10-23 14:00', '2026-10-23 16:00'),
    (7, 27, 'Kassa',   '2026-10-23 16:00', '2026-10-23 18:00'),
    (7, 28, 'Kassa',   '2026-10-23 18:00', '2026-10-23 20:00');

-- ---------------------------------------------------------------- Lieferungen

INSERT INTO deliveries (stand_id, product_id, quantity, delivered_at)
SELECT p.stand_id, p.id, d.quantity, timestamp '2026-10-23 13:30'
FROM products p
JOIN (VALUES ('Cola', 141), ('Mineralwasser', 140), ('Apfelsaft gespritzt', 140), ('Eistee', 140),
             ('Bratwurst', 60), ('Käsekrainer', 50), ('Gemüselaibchen', 40)) AS d(product, quantity)
  ON d.product = p.name;

-- ----------------------------------------------------------- Normaler Verkauf

-- Jeder Stand verkauft gleichmaessig von 14:00 bis 20:00. Gebucht hat, wer laut
-- Schichtplan gerade an der Kassa stand. Jede vierte Buchung mit Karte.
INSERT INTO sales (stand_id, cashier_id, sold_at, product_id, quantity, amount, payment_method, status)
SELECT g.stand_id, sh.person_id, g.sold_at, p.id, g.qty, p.price * g.qty, g.payment, 'ok'
FROM (
    SELECT st.stand_id,
           date_trunc('second', timestamp '2026-10-23 14:00' + (n * 360.0 / st.bookings) * interval '1 minute') AS sold_at,
           1 + (n % 5 = 0)::int + (n % 11 = 0)::int AS qty,
           CASE WHEN n % 4 = 1 THEN 'card' ELSE 'cash' END AS payment,
           n % st.products AS product_index
    FROM (VALUES (1, 260, 4), (2, 140, 2), (3, 120, 3), (4, 110, 2),
                 (5, 130, 3), (6, 90, 1), (7, 100, 2)) AS st(stand_id, bookings, products)
    CROSS JOIN LATERAL generate_series(0, st.bookings - 1) AS n
) g
JOIN LATERAL (SELECT id, price FROM products WHERE stand_id = g.stand_id ORDER BY id OFFSET g.product_index LIMIT 1) p ON true
JOIN shifts sh ON sh.stand_id = g.stand_id AND sh.task = 'Kassa'
              AND g.sold_at >= sh.starts_at AND g.sold_at < sh.ends_at;

-- ------------------------------------------------------------------- Stornos

-- Nina Gruber, erste Stunden an der Kassa: vertippt (2 statt 1 Stueck),
-- storniert und gleich richtig nachgebucht.
INSERT INTO sales (stand_id, cashier_id, sold_at, product_id, quantity, amount, payment_method, status)
SELECT 1, 11, t.at + x.later, p.id, x.qty, p.price * x.qty, 'cash', x.status
FROM (VALUES (timestamp '2026-10-23 14:12', 0), (timestamp '2026-10-23 14:31', 1), (timestamp '2026-10-23 14:58', 2),
             (timestamp '2026-10-23 15:10', 3), (timestamp '2026-10-23 15:27', 0), (timestamp '2026-10-23 15:48', 1)) AS t(at, product_index)
JOIN LATERAL (SELECT id, price FROM products WHERE stand_id = 1 ORDER BY id OFFSET t.product_index LIMIT 1) p ON true
CROSS JOIN (VALUES (interval '0 seconds', 2, 'storno'), (interval '25 seconds', 1, 'ok')) AS x(later, qty, status);

-- An anderen Staenden: einzelne Stornos, wie sie vorkommen
INSERT INTO sales (stand_id, cashier_id, sold_at, product_id, quantity, amount, payment_method, status)
SELECT s.stand_id, s.cashier_id, s.at, p.id, 1, p.price, 'cash', 'storno'
FROM (VALUES (2, 17, timestamp '2026-10-23 16:40', 'Waffel mit Nutella'),
             (3,  8, timestamp '2026-10-23 14:50', 'Käsekrainer'),
             (3,  9, timestamp '2026-10-23 18:05', 'Bratwurst')) AS s(stand_id, cashier_id, at, product)
JOIN products p ON p.stand_id = s.stand_id AND p.name = s.product;

-- Kevin Hofstaetter: ganze Getraenkerunden bar kassiert und danach storniert
INSERT INTO sales (stand_id, cashier_id, sold_at, product_id, quantity, amount, payment_method, status)
SELECT 1, 10, timestamp '2026-10-23 16:07' + n * interval '4 minutes' + (n % 3) * interval '20 seconds',
       p.id, 4 + n % 5, p.price * (4 + n % 5), 'cash', 'storno'
FROM generate_series(0, 36) AS n
JOIN LATERAL (SELECT id, price FROM products WHERE stand_id = 1 ORDER BY id OFFSET (n % 4) LIMIT 1) p ON true;

-- ------------------------------------------------------------- Zeugenaussagen

INSERT INTO witness_statements (person_id, statement, recorded_at) VALUES
    ( 6, 'Um 20:15 habe ich mit Herrn Pichler alle Kassen gezählt. Jede Kassa stimmte auf den Cent mit dem '
         || 'Kassensystem überein. Trotzdem fehlt mehr als das ganze Preisgeld: Die Getränke waren ausverkauft, aber '
         || 'der Getränkestand hat viel weniger eingenommen, als die gelieferten Getränke wert waren.',
     '2026-10-24 10:00'),
    ( 7, 'Ich war beim Zählen die ganze Zeit dabei. Frau Lang hatte das Geld nie allein in der Hand.',
     '2026-10-24 10:20'),
    ( 1, 'Ich bin um 17 Uhr zur Elternsprechstunde gegangen und erst gegen halb acht zurückgekommen. Nina war am '
         || 'Anfang an der Kassa noch unsicher und hat sich ein paarmal vertippt – das hat sie aber sofort richtig '
         || 'nachgebucht.',
     '2026-10-24 11:00'),
    (10, 'Ich habe höchstens zwei-, dreimal storniert, wenn sich jemand vertippt hat. Sonst habe ich ganz normal '
         || 'kassiert.',
     '2026-10-24 11:30'),
    (11, 'Ich war das erste Mal an einer Kassa. Wenn ich mich vertippt habe, habe ich storniert und gleich richtig '
         || 'gebucht.',
     '2026-10-24 11:45'),
    (12, 'Als ich um 18:40 die Kassa übernommen habe, hat mir Kevin schnell die Schürze in die Hand gedrückt und ist '
         || 'gegangen. Seine Jackentasche war ziemlich ausgebeult.',
     '2026-10-24 12:10'),
    (13, 'Bei Kevin haben viele Gruppen ganze Runden bestellt, vier bis acht Getränke auf einmal. Bezahlt haben fast '
         || 'alle bar.',
     '2026-10-24 12:30');
