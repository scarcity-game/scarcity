-- #515: a behaviour's random pick is no longer recorded on the action it started, and an entity's
-- actionInProgress has no `draw` key any more. The model rejects unknown keys, so strip it from every
-- stored action. The key never changed what the action does, so the version stays (no log entry is
-- owed). The area log keeps its old rows as they were: they are read as JSON, never as the model.
UPDATE resources
   SET state = jsonb_set(state, '{actionInProgress}', (state -> 'actionInProgress') - 'draw')
 WHERE state -> 'actionInProgress' ? 'draw';
