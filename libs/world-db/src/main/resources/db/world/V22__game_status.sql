-- Game status (#503, docs/resources.md "Game status"). last_intent_at is the wall time of the area's
-- last intent that counts as someone acting (not an intelligence service's); null: none since this
-- column was added. A game's activity is the latest of its areas', or its own created_at.
ALTER TABLE area_log_head ADD COLUMN last_intent_at timestamptz NULL;

-- Every game says its status, so the turn feed can list the playable ones by an equality filter.
UPDATE resources
   SET state = state || '{"status": "open"}'::jsonb,
       version = version + 1,
       updated_at = clock_timestamp()
 WHERE type = 'game' AND NOT state ? 'status';
