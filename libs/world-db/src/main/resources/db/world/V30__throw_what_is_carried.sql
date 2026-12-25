-- A `throw` names an item its thrower carries and a target (#1547); its old params no longer read. Only orbiters
-- throw. One caught in the recovery of a throw waits it out: both do nothing at their end.
UPDATE resources
SET state = jsonb_set(state, '{actionInProgress}', state->'actionInProgress' || jsonb_build_object(
        'type', 'wait', 'timing', 'none', 'params', jsonb_build_object('duration',
            (state->'actionInProgress'->>'end')::double precision - (state->'actionInProgress'->>'start')::double precision)))
WHERE type = 'entity'
  AND state->'actionInProgress'->>'type' = 'throw';

-- Each orbiter gets the stack of pebbles a new one is made with (libs/world-seed, `seed/pebbles.json`).
INSERT INTO resources (id, type, parent_id, area_id, version, state)
SELECT 'item:' || gen_random_uuid(), 'item', id, area_id, 1,
       '{"prototype":"pebble","name":"pebble","measure":"count","count":500.0,"mass":15000.0,"throwable":true}'::jsonb
FROM resources
WHERE type = 'entity'
  AND state->>'prototype' = 'orbiter';

-- Characters made before now can throw too, in the area and in what their player is shown of it.
UPDATE resources
SET state = jsonb_set(state, '{actions}', state->'actions' || '["throw"]'::jsonb)
WHERE type = 'entity'
  AND state->>'entityKind' = 'player'
  AND NOT state->'actions' @> '["throw"]'::jsonb;

UPDATE seen_resource
SET state = jsonb_set(state, '{actions}', state->'actions' || '["throw"]'::jsonb)
WHERE type = 'entity'
  AND state->>'entityKind' = 'player'
  AND NOT state->'actions' @> '["throw"]'::jsonb;
