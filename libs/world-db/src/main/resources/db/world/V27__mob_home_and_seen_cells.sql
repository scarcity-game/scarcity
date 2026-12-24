-- Which cells a mob away from home has seen (docs/actions.md, "Memory"; #1552). A mob knows the level it was made in.
-- The level each mob that has taken stairs was made in: one with no row is still there. Kept while the mob is between
-- areas, when it is no resource, so it goes with its game.
CREATE TABLE mob_home (
    entity text PRIMARY KEY,
    game   text NOT NULL REFERENCES resources (id) ON DELETE CASCADE,
    home   text NOT NULL
);
CREATE INDEX mob_home_game_idx ON mob_home (game);
-- A row goes with its mob (dead, or gone to another area) and with its cell (dug, filled or split).
CREATE TABLE mob_seen_cell (
    entity text NOT NULL REFERENCES resources (id) ON DELETE CASCADE,
    cell   text NOT NULL REFERENCES resources (id) ON DELETE CASCADE,
    PRIMARY KEY (entity, cell)
);
CREATE INDEX mob_seen_cell_cell_idx ON mob_seen_cell (cell);
