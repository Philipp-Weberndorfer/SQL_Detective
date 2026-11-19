-- Spieldatenbank fuer Fall #004 "Der geheimnisvolle Login" (Schwerpunkt Subqueries).
--
-- Hier liegen KEINE Loesungen. Die Herausforderung besteht darin, Fragen
-- ineinander zu verschachteln: Das Ergebnis einer Abfrage ist die Bedingung
-- der naechsten.

-- ------------------------------------------------------------------ Personen

CREATE TABLE persons (
    id          SERIAL PRIMARY KEY,
    first_name  VARCHAR(50) NOT NULL,
    last_name   VARCHAR(50) NOT NULL,
    role        VARCHAR(20) NOT NULL,       -- student | teacher | staff
    class_name  VARCHAR(20)
);

-- -------------------------------------------------------------- Notensystem

-- Konten im Notensystem. Dienstkonten (z. B. die Datensicherung) gehoeren zu
-- keiner Person.
CREATE TABLE accounts (
    id          SERIAL PRIMARY KEY,
    person_id   INTEGER     REFERENCES persons(id),
    username    VARCHAR(30) NOT NULL UNIQUE,
    role        VARCHAR(20) NOT NULL        -- teacher | student | staff | service
);

CREATE TABLE login_events (
    id          SERIAL PRIMARY KEY,
    account_id  INTEGER     NOT NULL REFERENCES accounts(id),
    login_at    TIMESTAMP   NOT NULL,
    ip_address  VARCHAR(15) NOT NULL
);

-- Jede Note, so wie sie JETZT im System steht.
CREATE TABLE grade_entries (
    id          SERIAL PRIMARY KEY,
    student_id  INTEGER     NOT NULL REFERENCES persons(id),
    subject     VARCHAR(30) NOT NULL,
    title       VARCHAR(40) NOT NULL,       -- z. B. 1. Test, 2. Schularbeit
    grade       INTEGER     NOT NULL CHECK (grade BETWEEN 1 AND 5),
    entered_at  TIMESTAMP   NOT NULL,
    entered_by  INTEGER     NOT NULL REFERENCES accounts(id)
);

-- Jede nachtraegliche Aenderung einer Note.
CREATE TABLE grade_changes (
    id          SERIAL PRIMARY KEY,
    entry_id    INTEGER     NOT NULL REFERENCES grade_entries(id),
    old_grade   INTEGER     NOT NULL,
    new_grade   INTEGER     NOT NULL,
    changed_at  TIMESTAMP   NOT NULL,
    changed_by  INTEGER     NOT NULL REFERENCES accounts(id),
    reason      VARCHAR(100)
);

-- ------------------------------------------------------------- Geraete, WLAN

CREATE TABLE devices (
    id          SERIAL PRIMARY KEY,
    label       VARCHAR(20) NOT NULL UNIQUE,
    device_type VARCHAR(20) NOT NULL,       -- notebook | phone
    owner_id    INTEGER     REFERENCES persons(id)
);

-- Welches Geraet wann welche IP-Adresse hatte. Das WLAN vergibt die Adressen
-- immer wieder neu - dieselbe IP-Adresse kann zu verschiedenen Zeiten
-- verschiedenen Geraeten gehoeren.
CREATE TABLE wlan_sessions (
    id          SERIAL PRIMARY KEY,
    device_id   INTEGER     NOT NULL REFERENCES devices(id),
    network     VARCHAR(20) NOT NULL,       -- Schule | Schülerheim
    ip_address  VARCHAR(15) NOT NULL,
    started_at  TIMESTAMP   NOT NULL,
    ended_at    TIMESTAMP   NOT NULL
);

-- --------------------------------------------------------------- Schuelerheim

CREATE TABLE dorm_residents (
    person_id   INTEGER     PRIMARY KEY REFERENCES persons(id),
    dorm_room   VARCHAR(10) NOT NULL
);

-- Abmeldebuch: wer das Heim wann verlassen hat und wann er zurueckkam.
CREATE TABLE dorm_signouts (
    id          SERIAL PRIMARY KEY,
    person_id   INTEGER      NOT NULL REFERENCES persons(id),
    leave_at    TIMESTAMP    NOT NULL,
    return_at   TIMESTAMP    NOT NULL,
    destination VARCHAR(50)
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
