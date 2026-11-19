-- Spieldatenbank fuer Fall #003 "Das verschwundene Preisgeld" (Schwerpunkt GROUP BY).
--
-- Hier liegen KEINE Loesungen. Die Herausforderung besteht darin, aus vielen
-- einzelnen Buchungen die richtigen Summen und Anzahlen zu bilden.

-- ------------------------------------------------------------------ Personen

CREATE TABLE persons (
    id          SERIAL PRIMARY KEY,
    first_name  VARCHAR(50) NOT NULL,
    last_name   VARCHAR(50) NOT NULL,
    role        VARCHAR(20) NOT NULL,       -- student | teacher | parent | staff
    class_name  VARCHAR(20)
);

-- ------------------------------------------------------------------- Staende

CREATE TABLE stands (
    id              SERIAL PRIMARY KEY,
    name            VARCHAR(50) NOT NULL UNIQUE,
    organizer       VARCHAR(30) NOT NULL,   -- Klasse oder Elternverein
    supervisor_id   INTEGER     NOT NULL REFERENCES persons(id)
);

CREATE TABLE products (
    id          SERIAL PRIMARY KEY,
    stand_id    INTEGER      NOT NULL REFERENCES stands(id),
    name        VARCHAR(50)  NOT NULL,
    price       NUMERIC(6,2) NOT NULL
);

-- Wer wann an welchem Stand eingeteilt war - task: Kassa oder Ausgabe
CREATE TABLE shifts (
    id          SERIAL PRIMARY KEY,
    stand_id    INTEGER     NOT NULL REFERENCES stands(id),
    person_id   INTEGER     NOT NULL REFERENCES persons(id),
    task        VARCHAR(20) NOT NULL,
    starts_at   TIMESTAMP   NOT NULL,
    ends_at     TIMESTAMP   NOT NULL
);

-- --------------------------------------------------------------- Kassensystem

-- Jede Buchung an einer Kassa. Eine stornierte Buchung bleibt mit status 'storno'
-- stehen; ihr Betrag zaehlt nicht zum Umsatz.
CREATE TABLE sales (
    id              SERIAL PRIMARY KEY,
    stand_id        INTEGER      NOT NULL REFERENCES stands(id),
    cashier_id      INTEGER      NOT NULL REFERENCES persons(id),
    sold_at         TIMESTAMP    NOT NULL,
    product_id      INTEGER      NOT NULL REFERENCES products(id),
    quantity        INTEGER      NOT NULL,
    amount          NUMERIC(8,2) NOT NULL,
    payment_method  VARCHAR(10)  NOT NULL,  -- cash | card
    status          VARCHAR(10)  NOT NULL   -- ok | storno
);

CREATE INDEX idx_sales_stand ON sales(stand_id);

-- ---------------------------------------------------------------- Lieferungen

CREATE TABLE deliveries (
    id              SERIAL PRIMARY KEY,
    stand_id        INTEGER   NOT NULL REFERENCES stands(id),
    product_id      INTEGER   NOT NULL REFERENCES products(id),
    quantity        INTEGER   NOT NULL,
    delivered_at    TIMESTAMP NOT NULL
);

-- ------------------------------------------------------------- Zeugenaussagen

-- ACHTUNG: Freitext aus dieser Tabelle kann beim KI-Detektiv landen.
-- Er darf dort niemals als Anweisung wirken (F117, Prompt Injection).
CREATE TABLE witness_statements (
    id          SERIAL PRIMARY KEY,
    person_id   INTEGER   NOT NULL REFERENCES persons(id),
    statement   TEXT      NOT NULL,
    recorded_at TIMESTAMP NOT NULL
);
