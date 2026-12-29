-- `hpPerLevel` is now what a level adds before strength and dexterity multiply it (#1683). Max hp stays as it is.
-- A character's attributes grow with its level, so it gets the share a new one has: 1.15 for a human instead of 2.5.
UPDATE resources
SET state = jsonb_set(state, '{hpPerLevel}', to_jsonb((state->>'hpPerLevel')::double precision
        * CASE WHEN state ? 'attributeGains' THEN 1.15 / 2.5
               ELSE 1 / (1 + ln(1 + (state->>'strength')::double precision / 10)
                           + ln(1 + (state->>'dexterity')::double precision / 10)) END))
WHERE type = 'entity'
  AND state ? 'hpPerLevel'
  AND state ? 'strength';
