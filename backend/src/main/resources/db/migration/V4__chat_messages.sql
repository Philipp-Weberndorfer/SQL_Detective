-- SCRUM-66: Chat mit dem KI-Detektiv (F55-F57)
--
-- Der Verlauf je Spieler und Fall. Gespeichert werden nur die Texte von Spieler
-- und Detektiv, keine Tool-Aufrufe - die fragt der Detektiv bei jeder Nachricht
-- neu ab, damit er immer den aktuellen Stand kennt.

CREATE TABLE chat_messages (
    id          SERIAL PRIMARY KEY,
    user_id     INTEGER     NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    case_id     VARCHAR(50) NOT NULL,
    role        VARCHAR(10) NOT NULL CHECK (role IN ('user', 'assistant')),
    content     TEXT        NOT NULL,
    created_at  TIMESTAMP   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_chat_messages_user_case ON chat_messages(user_id, case_id, id);
