-- SCRUM-80: Query Logging (F120, F121, F122)
--
-- query_log gibt es seit dem Grundschema. Dazu kommen die Spalten des Ergebnisses
-- (nie die Zeilen) und der SQL-State von PostgreSQL, aus dem der AI SQL Error
-- Coach spaeter die Art des Fehlers ableitet.

ALTER TABLE query_log ADD COLUMN result_columns JSONB;
ALTER TABLE query_log ADD COLUMN sql_state      VARCHAR(5);

-- Verlauf eines Spielers in einem Fall, neueste zuerst (MCP-Tool get_query_history)
CREATE INDEX idx_query_log_user_case ON query_log(user_id, case_id, executed_at DESC);
