-- SCRUM-62: XP fuer Missionen nachtragen, die vor Sprint 4 geloest wurden (F79-F81)
--
-- Seit SCRUM-61 gibt es XP beim Loesen. Wer vorher schon Missionen geloest hat,
-- bekommt sie hier einmalig nach derselben Tabelle wie XpRules: hoechste
-- Hinweisstufe vor dem Loesen 0 -> 100, 1 -> 90, 2 -> 75, 3 -> 50, 4 -> 35,
-- Komplettloesung (5) -> 20. Ein geloester Fall bringt zusaetzlich 50.
--
-- Die Werte werden neu berechnet, nicht addiert - ein zweiter Lauf aendert
-- nichts. Hinweise gibt es nur zur offenen Mission, max_hint_level gilt also
-- immer fuer die Zeit vor dem Loesen.

UPDATE case_progress cp
SET xp_earned = COALESCE((
        SELECT SUM(CASE LEAST(GREATEST(mp.max_hint_level, 0), 5)
                       WHEN 0 THEN 100 WHEN 1 THEN 90 WHEN 2 THEN 75
                       WHEN 3 THEN 50 WHEN 4 THEN 35 ELSE 20 END)
        FROM mission_progress mp
        WHERE mp.user_id = cp.user_id AND mp.case_id = cp.case_id AND mp.solved
    ), 0) + CASE WHEN cp.status = 'SOLVED' THEN 50 ELSE 0 END;

UPDATE users u
SET xp = COALESCE((SELECT SUM(cp.xp_earned) FROM case_progress cp WHERE cp.user_id = u.id), 0);

-- SCRUM-75: Level = 1 + abgerundet(XP / 150), hoechstens 20 - wie XpRules.level
UPDATE users SET level = LEAST(20, 1 + xp / 150);
