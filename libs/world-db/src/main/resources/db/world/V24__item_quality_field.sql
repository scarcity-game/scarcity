-- An item's quality is a field of its own now, and its prototype is the plain one (#1521): a stored
-- `fine-longsword` becomes a `longsword` with `"quality":"fine"`, and a creature that wears one lists the plain
-- prototype in `wearing`. Item classes are found by prototype, so the old names no longer read. The version
-- stays as it is, as in V17: the area log goes on from it, and keeps the old names (it is history, served as
-- stored).
UPDATE resources
SET state = jsonb_set(
        jsonb_set(state, '{prototype}', to_jsonb(substring(state->>'prototype' FROM '^(?:crude|fine|masterwork)-(.*)$'))),
        '{quality}', to_jsonb(substring(state->>'prototype' FROM '^(crude|fine|masterwork)-')))
WHERE type = 'item'
  AND state->>'prototype' ~ '^(crude|fine|masterwork)-';

UPDATE resources
SET state = jsonb_set(state, '{wearing}', (
        SELECT jsonb_agg(regexp_replace(worn, '^(crude|fine|masterwork)-', '') ORDER BY position)
        FROM jsonb_array_elements_text(state->'wearing') WITH ORDINALITY AS listed(worn, position)))
WHERE type = 'entity'
  AND jsonb_typeof(state->'wearing') = 'array'
  AND EXISTS (
        SELECT 1
        FROM jsonb_array_elements_text(state->'wearing') AS listed(worn)
        WHERE worn ~ '^(crude|fine|masterwork)-');
