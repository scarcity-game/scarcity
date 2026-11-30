-- A projectile lands at once (docs/decisions.md 2026-11-28, #533): the `fly` action is gone, so a
-- pebble left mid-flight could never end. Only orbital throws, in the test game, so this deletes the
-- test game alone as V20 did (game …0001 and its one area …0002: everything in the area, its log and
-- its owed turn): at startup libs/world-seed sees no test game and seeds it afresh. The dive game and
-- the arenas are left as they are.
DELETE FROM turn_outbox WHERE area_id = 'area:00000000-0000-4000-8000-000000000002';
DELETE FROM area_log WHERE area_id = 'area:00000000-0000-4000-8000-000000000002';
DELETE FROM area_log_head WHERE area_id = 'area:00000000-0000-4000-8000-000000000002';
-- One statement, so the parent_id foreign key is checked once all of it is gone.
DELETE FROM resources
WHERE id = 'game:00000000-0000-4000-8000-000000000001'
   OR area_id = 'area:00000000-0000-4000-8000-000000000002';
