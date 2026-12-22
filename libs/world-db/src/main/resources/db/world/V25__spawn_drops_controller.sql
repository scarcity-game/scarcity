-- #1514: a mob's controller is the intelligence its species names, kept from its prototype, so a den's
-- `spawn` params have no `controller` any more. The model rejects unknown keys, so strip it from every
-- stored den: its behaviour's action and the cycle it is in. The version stays, as in V23: the key no
-- longer changes what the den does. Mobs already made keep the controller they were given.
UPDATE resources
   SET state = jsonb_set(state, '{behaviour,actionSpec,params}',
                         (state #> '{behaviour,actionSpec,params}') - 'controller')
 WHERE state #>> '{behaviour,actionSpec,type}' = 'spawn'
   AND state #> '{behaviour,actionSpec,params}' ? 'controller';

UPDATE resources
   SET state = jsonb_set(state, '{actionInProgress,params}', (state #> '{actionInProgress,params}') - 'controller')
 WHERE state #>> '{actionInProgress,type}' = 'spawn'
   AND state #> '{actionInProgress,params}' ? 'controller';
