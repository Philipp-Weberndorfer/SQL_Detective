-- Spieldatenbank fuer Fall #002 "Der manipulierte Stundenplan" (Schwerpunkt JOIN).
--
-- Hier liegen KEINE Loesungen und KEINE Benutzerdaten des Spiels. Was ein Spieler
-- hier sieht, darf er sehen - die Herausforderung besteht darin, die richtigen
-- Tabellen zu verbinden.

-- ------------------------------------------------------------------ Personen

CREATE TABLE persons (
    id          SERIAL PRIMARY KEY,
    first_name  VARCHAR(50) NOT NULL,
    last_name   VARCHAR(50) NOT NULL,
    role        VARCHAR(20) NOT NULL,       -- student | teacher | staff
    class_name  VARCHAR(20)                 -- nur bei Schuelerinnen und Schuelern
);

-- -------------------------------------------------------------------- Raeume

CREATE TABLE rooms (
    id      SERIAL PRIMARY KEY,
    name    VARCHAR(50) NOT NULL UNIQUE,
    floor   INTEGER     NOT NULL
);

-- ------------------------------------------------------------- Schulrechner

-- Jeder Rechner im Schulnetz hat eine feste IP-Adresse.
CREATE TABLE workstations (
    id          SERIAL PRIMARY KEY,
    name        VARCHAR(30) NOT NULL UNIQUE,
    room_id     INTEGER     NOT NULL REFERENCES rooms(id),
    ip_address  VARCHAR(15) NOT NULL UNIQUE
);

-- ------------------------------------------------------- Stundenplansystem

-- Ein Konto je Person. Lehrkraefte duerfen den Stundenplan ihrer Stunden aendern.
CREATE TABLE user_accounts (
    id          SERIAL PRIMARY KEY,
    person_id   INTEGER     NOT NULL UNIQUE REFERENCES persons(id),
    username    VARCHAR(30) NOT NULL UNIQUE,
    created_at  DATE        NOT NULL
);

-- Der aktuelle Stand jeder Stunde - nach allen Aenderungen.
CREATE TABLE lessons (
    id          SERIAL PRIMARY KEY,
    class_name  VARCHAR(20) NOT NULL,
    subject     VARCHAR(50) NOT NULL,
    teacher_id  INTEGER     NOT NULL REFERENCES persons(id),
    room_id     INTEGER     NOT NULL REFERENCES rooms(id),
    starts_at   TIMESTAMP   NOT NULL,
    ends_at     TIMESTAMP   NOT NULL,
    lesson_type VARCHAR(20) NOT NULL        -- Unterricht | Schularbeit
);

-- Jede Aenderung am Stundenplan: welche Stunde, welches Konto, was vorher und nachher.
CREATE TABLE schedule_changes (
    id          SERIAL PRIMARY KEY,
    lesson_id   INTEGER     NOT NULL REFERENCES lessons(id),
    changed_by  INTEGER     NOT NULL REFERENCES user_accounts(id),
    changed_at  TIMESTAMP   NOT NULL,
    field       VARCHAR(20) NOT NULL,       -- termin | raum | lehrkraft
    old_value   VARCHAR(50),
    new_value   VARCHAR(50)
);

-- Jede Anmeldung am Stundenplansystem mit der IP-Adresse, von der sie kam.
CREATE TABLE logins (
    id          SERIAL PRIMARY KEY,
    account_id  INTEGER     NOT NULL REFERENCES user_accounts(id),
    login_time  TIMESTAMP   NOT NULL,
    ip_address  VARCHAR(15) NOT NULL
);

CREATE INDEX idx_logins_ip ON logins(ip_address);

-- ----------------------------------------------------------- Zutrittssystem

CREATE TABLE access_logs (
    id          SERIAL PRIMARY KEY,
    person_id   INTEGER   NOT NULL REFERENCES persons(id),
    room_id     INTEGER   NOT NULL REFERENCES rooms(id),
    access_time TIMESTAMP NOT NULL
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
