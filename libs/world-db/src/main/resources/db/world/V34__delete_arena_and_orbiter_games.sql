-- Only descents and dives are played now: arena and orbiter games, and the seeded test game, which was an orbiter's room,
-- are deleted with all that hangs on them, archived ones too. Their dens, orbiters and own faction relations no longer
-- read. A game's name is the server's and never changes: `Arena`, `Orbiter game`, `Test area`.
CREATE TEMPORARY TABLE gone_game ON COMMIT DROP AS
SELECT id FROM resources WHERE type = 'game' AND state->>'name' IN ('Arena', 'Orbiter game', 'Test area');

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
