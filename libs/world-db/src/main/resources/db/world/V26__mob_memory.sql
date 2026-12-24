-- What the mobs of intelligence services remember (docs/actions.md, "Memory"; #1552): whom each last saw, where and
-- when. Written by the transaction that commits the advance. Not in `resources`, whose rows clients can read. A row
-- goes with its mob.
CREATE TABLE mob_memory (
    entity text PRIMARY KEY REFERENCES resources (id) ON DELETE CASCADE,
    memory jsonb NOT NULL
);
