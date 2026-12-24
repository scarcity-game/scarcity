-- What the character of an area's player has seen of it (docs/resources.md, "What a player sees"; #1554): each thing as
-- it was last seen, at the version it has in that view, not its own. The area's own row, always the first, is what says
-- that the area is shown this way; it holds what the player is told of the area. `state` has a `remembered` key when the
-- thing is out of sight. A thing is in one area's view at a time. Rows go with their area.
CREATE TABLE seen_resource (
    id         text PRIMARY KEY,
    type       text NOT NULL CHECK (type IN ('area', 'entity', 'item', 'cell')),
    parent_id  text NOT NULL,
    area_id    text NOT NULL REFERENCES resources (id) ON DELETE CASCADE,
    version    bigint NOT NULL CHECK (version >= 1),
    state      jsonb NOT NULL,
    -- When it was first seen: the listing order.
    created_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX seen_resource_parent_type_order_idx ON seen_resource (parent_id, type, created_at, id);
CREATE INDEX seen_resource_area_idx ON seen_resource (area_id, type);

-- What the resource API serves: an area that is shown as its player's view, by that view, and all else as it is.
CREATE VIEW shown_resource AS
SELECT r.id, r.type, r.parent_id, r.area_id, r.version, r.state, r.created_at
  FROM resources r
 WHERE NOT EXISTS (SELECT 1 FROM seen_resource s WHERE s.id = r.area_id)
UNION ALL
SELECT s.id, s.type, s.parent_id, s.area_id, s.version, s.state, s.created_at
  FROM seen_resource s;

-- The entry's body as the character perceived it (docs/log.md, "What a player reads"); null: it perceived nothing of it.
ALTER TABLE area_log ADD COLUMN seen jsonb NULL;
