# AGENTS.md: libs/world-gen

Generated area layouts. `WorldGen` lays a `Tessellation` over a box, trims it
to an `Outline`, and has a `Generator` choose the open cells, stairs and spawns.
Contract: `docs/areas.md` ("Shapes", "Walls", "Cells").

**Pure.** It depends on `libs/world-model` only (enforcer rule `pure-world-gen`).

- **Every random choice goes through `Chance`, in a stable order**, so a seed
  makes the same area. Never call the `RandomGenerator` directly. Cell ids are
  drawn last, after every choice. Nothing is logged.
- **One wall per cell, never merged**: a bigger wall would tell the player how far
  the rock goes. Rock that touches no open cell has no wall.
- **Border cells stay solid**, so walls always enclose the open space.
- **Neighbours hold exactly equal vertices.** Compute each shared vertex once, by
  an exact key, not by comparing floats. There are no T-junctions: an edge with no
  cell across it lies on the box's side, or on the cut edge once an `Outline` has
  trimmed the tiling. `PolygonGraph` checks the untrimmed tiling and names the cell
  and edge at fault.
- Clip cells to the box with `BoxClip`, and keep every sliver that has any area.
  Dropping one leaves its neighbours an edge with no cell across it.
- Generators see only `CellGraph`, so any generator runs on any tessellation.
- A `Site` (`Patch`, `Fortress`) is the part of a cave that isn't caved. A `Fortress` is rock to the cave, its rooms
  opened after, so the cave's ways and stairs never need it; give it cells of at least `Fortress.leastSide`, or the
  passer doesn't fit its one-square doors.
- **A generator places one stairs up and one down.** `MoreStairs` adds the rest the
  same way for every generator, and draws nothing.
- Don't infer that a creature fits from cell size or `minEdge`: that holds for
  squares alone. `Navigation` tests a disc of the needed radius, and `Passages`
  widens the way where it doesn't fit. A generator that digs step by step opens
  what `Footing` says a step needs, and then has nothing to widen.
- `Layout.walls` gives walls their own polygons, and is what `libs/world-seed`
  stores. `Layout.cellWalls` gives walls that name their cells.

## Adding a tessellation
1. One `Tessellation`, its cells of mean area about `side²`, its polygons handed
   to a `PolygonGraph`.
2. Add it to `PairsTest` and `LayoutCellsTest.TILINGS`, and give it a
   `CaveAreaContract` subclass.
3. Areas use it only once `GeneratedAreas` in `libs/world-seed` has a strategy for it.
