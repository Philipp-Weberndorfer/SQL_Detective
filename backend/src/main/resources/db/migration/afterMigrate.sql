-- Laeuft nach JEDEM Start des Backends (Flyway-Callback), auch ohne neue Migration.
--
-- Nur-Lese-Benutzer fuer den MCP-Server (AE-07, SCRUM-72). Er sieht nur, was der
-- KI-Detektiv braucht: Fortschritt, Beweise, Abfrageprotokoll, Hinweise, Skills.
-- Keine Benutzerdaten (users), keine Klassen, keine Notizen.
--
-- Das Passwort wird bei jedem Start gesetzt - aendert es sich in der .env, gilt
-- nach einem Neustart des Backends der neue Wert. Es darf kein Hochkomma enthalten.

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${mcpUser}') THEN
        EXECUTE format('CREATE ROLE %I LOGIN', '${mcpUser}');
    END IF;
    EXECUTE format('ALTER ROLE %I WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE PASSWORD %L',
                   '${mcpUser}', '${mcpPassword}');
    -- auch eine versehentlich schreibende Abfrage scheitert
    EXECUTE format('ALTER ROLE %I SET default_transaction_read_only = on', '${mcpUser}');
END
$$;

GRANT SELECT ON case_progress, mission_progress, discovered_evidence, query_log, hint_log, skill_progress
    TO "${mcpUser}";
