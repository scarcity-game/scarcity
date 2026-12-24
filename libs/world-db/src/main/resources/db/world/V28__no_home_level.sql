-- No mob knows a level from the start any more, its own included (#1558): each knows the cells it has seen
-- (mob_seen_cell, V27), wherever it was made.
DROP TABLE mob_home;
