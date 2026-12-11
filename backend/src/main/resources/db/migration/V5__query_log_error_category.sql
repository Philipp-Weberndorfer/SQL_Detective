-- SCRUM-68: AI SQL Error Coach (F63, F64, F122)
--
-- Die genauere Art eines Fehlers, z. B. JOIN_OHNE_ON oder SPALTE_UNBEKANNT -
-- fuer die spaetere Auswertung, wo eine Klasse oder ein Spieler haengt.

ALTER TABLE query_log ADD COLUMN error_category VARCHAR(30);
