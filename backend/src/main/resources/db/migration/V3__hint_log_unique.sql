-- SCRUM-67: Gestuftes Hinweissystem (F58-F62)
--
-- Jede Hinweisstufe gibt es je Spieler und Mission genau einmal. Ein doppelter
-- Klick legt damit keinen zweiten Eintrag an. Stufe 5 = Komplettloesung.

CREATE UNIQUE INDEX uq_hint_log_level ON hint_log(user_id, case_id, mission_id, hint_level);
