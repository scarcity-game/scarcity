-- Only descents are played now: dive games are deleted with all that hangs on them, archived ones too. A game's name is
-- the server's and never changes: `Dive game`.
CREATE TEMPORARY TABLE gone_game ON COMMIT DROP AS
SELECT id FROM resources WHERE type = 'game' AND state->>'name' = 'Dive game';

CREATE TEMPORARY TABLE gone_area ON COMMIT DROP AS
SELECT id FROM resources WHERE type = 'area' AND parent_id IN (SELECT id FROM gone_game);

DELETE FROM turn_outbox WHERE area_id IN (SELECT id FROM gone_area);
DELETE FROM area_log WHERE area_id IN (SELECT id FROM gone_area);
DELETE FROM area_log_head WHERE area_id IN (SELECT id FROM gone_area);
-- One statement, so the parent_id foreign key is checked once all of it is gone. What is seen and remembered, and the
-- games' totals and events, go with these rows (ON DELETE CASCADE).
DELETE FROM resources
WHERE id IN (SELECT id FROM gone_game)
   OR area_id IN (SELECT id FROM gone_area);
