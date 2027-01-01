# Areas: walls, cells, stairs, who lives there, what lies there and scenery

Part of the game-state contract; the core is [`resources.md`](resources.md).

An `area` has a `name`, a `depth` (0 is the first floor, larger is further
down; always written, absent reads as 0), its game `time` in seconds, the turn
queue `activeEntity` and `pending` (`actions.md`, "Turns"), and maybe a
`passage` ("Too big for an area").

It has no `width` or `height`. A client fits its view to the bounding box of
the shapes it has loaded, and never stores it.

## Shapes
An entity's shape is a circle (its `radius`), its `polygon`, or its cell's
polygon. **Rules ask `Entity.shape()` and never test which shape it is.** Only
an entity with a `radius` moves, for now.

## Stairs
Stairs are the prototypes `stairs-down` and `stairs-up` (crossing:
`actions.md`, "Crossing areas").

| key | meaning |
|---|---|
| `leadsTo` | the name of the area they lead to (`Dungeon 3`), said before that area is made. Absent on the stairs up at depth 0, and on stairs made before this key |
| `branch` | the branch they lead into, on the entrance of a wing (below). Absent: the one their own area is in |
| `to` | the id of the paired stairs on the other area. Absent while that area isn't made, and on the stairs up at depth 0, which lead nowhere |
| `toArea` | the id of the area that holds them. Absent exactly when `to` is |
| `taken` | `{"entity", "side", "at"}`: the player or npc that left by them last, its side (absent for none) and the area's time then. Mobs may follow it (`actions.md`, "Pursuit"). Gone once that entity is back in this area. A mob leaves no trail |

Both ends of a pair are linked when the lower area is made, and never
relinked. **Every stairs down of an area with the same `leadsTo` leads to one
area:** taking the first links them all, and that area is made with a stairs up
for each. An area of the main dungeon has two to five down, fewer if there is no
room, about 3 m apart but for the first of each kind, and as far along the
floor from the others as it can be. In a generated area nothing lies on the middle of its
cell for that alone, stairs neither: it would show the tiling.

A branch has a **bottom** (`DungeonBranch.isBottom`; the main dungeon's is floor 16).
An area there has no stairs down; the branch's prize (`items.md`, "The prize") or its
hoard (below) lies where the first of them would have been.

## Wings
A **wing** is a themed branch beside the main dungeon: who lives there, what lies
there and how it looks. Each is a class in `libs/codex` (`Wing`). An area's
**`branch`** names the one it is in, absent on one made before this key, which is
in the main dungeon.

- Floors 4, 8 and 12 have **two entrances** each, stairs down beside those that lead
  further down, that say which wing it is (`leadsTo`).
- **Which wings a game has follows from its `seed`** (`Dungeon.wingsFrom`), none of
  them twice. Nothing stores or shows the plan, so a new wing in the code changes
  what lies behind the entrances not made yet in running games.
- A wing is **1 floor deep from floor 4, 4 from floor 8 and 8 from floor 12**, and its
  mobs' levels follow from that too. A theme says which floors it can be entered
  from: those its own creatures are strong enough for.
- **Two more wings are in every game**, each with an entrance of its own on floor 12
  (`DungeonBranch.inEveryGame`): the **place of restlessness**, of the undead, with the
  best arms and armour, and the **place of torment**, of demons, with jewellery and
  potions. Both are 12 floors deep, for levels 36 to 64, with a hoard of eight.
- `depth` goes on counting in a wing: the first floor of one from floor 8 is at depth
  9. So the depth and the branch are all it takes to know how far down it an area is.
- **Every species can turn up in a wing**, but those that aren't its own only as a
  `STRAY`.
- A theme also narrows the ways its areas are laid out, its wall materials and its
  floors (`DungeonBranch.ways`, `walls`, `floors`).
- At its bottom lies a **hoard**: four different finds in one stash, none of the
  wing's common ones, and all gear fine or masterwork.

## Crafted floors
A **crafted floor** is one small area beside the main dungeon, made for a certain
reward: a class in `libs/codex` (`CraftedFloor`). Its `branch` and the stairs to it work
as a wing's do.

- **Every game has each of them once,** from one of floors 4 to 7, no two from the same
  (`Dungeon.craftedFrom`, by the game's `seed`). So there can be no more of them than
  those floors, and one more in the code can change what is behind the entrances not
  made yet in running games.
- **It is drawn by hand and always the same,** so a player can learn it and plan for it:
  `FloorPlan` has a map, one character to a square, and what each mark on it stands
  for. Its walls, tiles, creatures, their levels, what lies there and the scenery never
  vary with the game or the floor it is entered from.
- What does vary: the things every made creature and item varies in, the kits of its
  mobs, and an item its plan leaves open (`Treasure`: "any enchanted weapon").

## Too big for an area
A generated area's ways are made for the biggest creature it is made with, and
at least for a person. That radius, in metres, is the area's **`passage`**. A
creature with a larger `radius` goes past walls and other `fixed` entities as
if its radius were `passage` (`Contacts.wallRadius`), so it can go wherever the
area's own creatures can.

Everything else takes its whole `radius`: contacts with creatures, reach,
thrown items and drawing. So its body may overlap a wall. An area without a
`passage` narrows nobody.

## Walls
A **wall** is a `fixed` entity with `overlap: false`, made from the `wall`
prototype and a material.

```json
{
  "resourceKind": "entity", "id": "entity:…", "version": 1, "children": [],
  "entityKind": "fixed", "prototype": "wall", "name": "granite wall",
  "material": "granite", "mass": 8100000.0,
  "polygon": [{"x": 0.0, "y": 0.0}, {"x": 2.0, "y": 0.0}, {"x": 2.0, "y": 0.5}, {"x": 0.0, "y": 0.5}],
  "position": {"x": 1.0, "y": 0.25},
  "overlap": false, "damageable": false
}
```

- **A wall has a `polygon` or names a `cell`**, never both; read either.
  - In a generated area, each wall is one `wall` cell and names it. One made
    before that stores the cell's polygon instead, with nothing to link the
    two.
  - A wall that names a `cell` takes its shape from it, in the rules and on
    screen. It must be a `wall` cell of the same area; loading the wall
    without it is an error. `dig` finds the wall to remove by its `cell`, so it can't open a wall stored with a polygon.
- **Enclosed.** An area is open floor wherever no wall covers it, and its walls
  leave no gap to the outside. Generation and seeds guarantee this; the engine
  doesn't check it.
- **No wall rules.** A wall is an obstacle because it doesn't `overlap`, like a
  statue. There is no other boundary.

## Cells
A generated area keeps the **cells** it was made from: convex polygons that
tile its floor plan with no gap and no overlap, as children of the area.
Controllers plan paths over them (`libs/pathfinding`). Collision doesn't use
them: it is a circle against the obstacles' shapes, and nothing tests whether a
mover is inside the floor.

```json
{
  "resourceKind": "cell", "id": "cell:…", "version": 1, "children": [],
  "kind": "floor",
  "polygon": [{"x": 0.8, "y": 0.8}, {"x": 1.6, "y": 0.8}, {"x": 1.6, "y": 1.6}, {"x": 0.8, "y": 1.6}],
  "position": {"x": 1.2, "y": 1.2},
  "neighbours": [{"cell": "cell:…"}, {"cell": "cell:…", "width": 2.4}, {"cell": "cell:…", "width": 1.6}, {"cell": "cell:…"}],
  "clearance": 0.4
}
```

| key | meaning |
|---|---|
| `kind` | `floor`: open. `wall`: solid, sharing an edge or a vertex with a floor cell, or part of a fortress ("Fortresses"), which is built all through; exactly one `wall` entity stands on it. `rock`: other solid cells; it has no entity |
| `polygon` | as an entity's, but a vertex may lie on the straight line between its neighbours |
| `position` | the polygon's centroid, written by the server |
| `neighbours` | one entry per edge, in order: entry `i` is the edge from vertex `i` to the next. `cell` is the cell across it, absent where the tiling ends. `width` is present only between two floor cells |
| `width` | metres: the diameter of the biggest disc that can cross the edge somewhere |
| `clearance` | floor cells only: metres from the centroid to the nearest non-floor cell or the tiling's end |
| `floor` | optional, a name of `Floor`: what this cell's floor is made of when it isn't the area's. A cell that changes or splits keeps it |

- **No T-junctions.** Every edge is shared whole with exactly one other cell,
  or with none where the tiling ends. Both cells hold the shared vertices as
  exactly equal positions. Where a long edge meets two cells, it is two edges
  with a vertex between them.
- **Passable.** A mover of radius `r` may go from floor cell A to its neighbour
  B when `r <= clearance` of A and of B, and `2r <= width` of their edge.
  Planning uses this; the rules still check every `step`.
- **Changes** are ordinary resource changes. A cell that changes kind changes
  the cells nearby whose `clearance` or `width` that alters, and its wall
  entity is created or deleted with it. A **split** deletes the cell, creates
  its pieces with new ids, and changes each neighbour that gains a vertex. Make
  them only through `CellMesh`, which keeps the tiling.
- **Every cell is readable,** `rock` too, which shows the floor plan behind the
  walls. Fog of war (#1554) will have to filter cells like entities.

## Materials
Walls and statues are made of a **`material`** from
`libs/world-model/src/main/resources/materials.json`: a `name`, a `density` in
**grams per cubic metre**, a `weight` for the draw and the `patterns` it may be
drawn with, the first the fallback.

- **One per area.** A generated area draws its walls' material once, by
  `weight`.
- **`rough-…` is the same rock as nature left it,** with patterns of its own: a game draws
  a material with one pattern everywhere, so a cave and a castle can't share one. They
  weigh most, so the main dungeon, which takes any material, is mostly rough rock.
- **Mass is derived:** footprint × density × 3 m, floor to ceiling.
- **Bedrock** marks the area's outline: it tells players the area ends there
  and can't be dug. Its `weight` is 0, so no area draws it as its material and
  `materialPatterns` has no key for it. Clients always draw it with the
  `bedrock` pattern.
- **`materialPatterns`** on a `game` maps each other material to the pattern
  every area of that game draws it with. It is drawn from the game's `seed`, in
  catalogue order, so reordering `materials.json` changes what a seed gives.
  Absent on a game that has none: a client then uses `content/sprites`'
  `materials`. Key order carries no meaning.
- A stored map that no longer fits the catalogue is made again on read, from
  the seed or, without one, from each material's first pattern. It is never an
  error.

## Floors
A generated area has a **`floor`**, what its floor is made of: a name of `Floor`,
drawn once, after the rest of the area but its finds. It says only how the floor looks. The
texture is the client's (`content/sprites`, `floors`; the map is dark in light mode too), and an area without one is
drawn as `dirt`. A cell may have one of its own (`Cells`). Remembered floor (`resources.md`, "What a player sees") keeps
its texture in grey, so no floor's own colours are greys.

## What lives on a floor
An area's **floor** is its `depth`: floor 0 is the top one. The main dungeon's
areas are named after it (`Dungeon 3`). A generated area is made with its mobs
in it, drawn from the **spawn table** of its branch: a class in `libs/codex`
that implements `DungeonBranch`. A species' chance is its weight over the sum of all:

    weight = rarity × exp(−(ln(meant / level) / sd)² / 2)

- **Rarity** is how much the species belongs in the branch, not how dangerous
  it is.
- **`meant`** is the level the branch says the floor is for (`mobLevel`), about
  what a character is expected to be on reaching it. `level` is the species'. The
  main dungeon's go from below 1 on floor 0 to 40 on floor 16.
- The curve is in the ratio of the levels, so species spread wider the deeper they
  live, and narrower for one stronger than the floor is meant for. It never
  reaches 0: there is no cutoff.
- The species are drawn **before** the layout, because the cells are sized for
  the biggest of them. A species too big for the area's box is left out.
- A branch has a **least floor area** (`minFloorArea`). An area with less open
  floor is redrawn, its size and species too. Mobs are counted by the box, so
  without it a cave that mostly closed up holds a full area's mobs in one room.
- **Floors 0 and 16 are extra large**, but floor 0 has the mobs of an ordinary
  floor: it is where new characters are weakest.
- Each mob gets a level and a build of its own (`creatures.md`, "Variants").
- It starts away from every stairs up where there is room. A piece of its kit
  (`action-types.md`, "Kits") that names no quality may get one, better ones
  likelier deeper.
- No draw is logged. `libs/combat-sim/floors.md` lists every floor's chances
  and how a fighter fares there.

## What lies on a floor
A generated area is made with **finds** on its floor: items in stashes
([`items.md`](items.md)), from the same branch as its mobs. A find's chance is
its weight over the sum of all, by the mobs' formula with its home floor over
`floor + 1` for the levels:

- Each item is listed with its rarity and its **home floor**, about where a
  character is ready for it. Its curve is wider than a mob's, below home most of
  all: plain things are left on every floor.
- The branch says how many square metres there are per find. It counts the
  area's box, as for the mobs, so the two keep their proportion.
- An item class is either listed or a by-product (rubble), which is never found.
- A find gets a quality by the rule for a mob's kit, and is made like any item
  (`Draws.vary`). A `count` item may be several, up to the number it is listed
  with.
- **Some are enchanted** (`items.md`, "Enchantments"): 3% of what can be worn or wielded
  on floor 0 and 2% more each floor down, up to 40%, at higher levels too; of a wing's
  hoard, half. Jewellery always is, as it is worth nothing by itself. A kind has a rarity
  and the slots it goes on.
- **Some finds are promised to every game** beside those drawn (`DungeonBranch.promises`),
  of a `count` item as many as one find ever is. Floor 0: three stashes of darts, two of
  rocks, a potion that helps in a fight. Floors 1 to 3 together: an enchanted weapon, an
  enchanted piece of armour or shield, and two such potions, on floors that follow from
  the game's seed (`Dungeon.promises`).
- Each find has its own stash, anywhere in a cell that a mover of radius
  0.3 m can plan a way to from the stairs up (above, "Passable"), and at least a
  metre from every stairs and from any other find. Layout spawns aren't used: a
  few are out of reach.
- They are drawn after the rest of the area, unlogged, with only its scenery after
  them.

## Scenery
A generated area is furnished with **scenery**, only for its look: `fixed`
entities that nothing can pick up or damage. Its branch says how many square
metres there are per piece, and lists the pieces by rarity (`scenery`): **that is
how a theme gets its look**. Depth doesn't matter.

| prototype | where |
|---|---|
| `wall-lamp`, `wall-torch`, `candles`, `glowing-ooze`, `lantern`, `glow-worms`, `skull-candle`, `witch-light` | wall lights, on a wall's face. None sheds light: there is no darkness. `witch-light` is the one magic one. Natural caves have only the living ones, `glow-worms` and `glowing-ooze` |
| `lichen` | on the ground |
| `statue`, `tree`, `bookcase` | on the ground, solid |
| `gravestone`, `stalagmite`, `brazier`, `giant-mushroom`, `ore-cart`, `sarcophagus` | on the ground, solid, seen over. A brazier burns nobody |
| `banner` | on a wall's face |
| `altar`, `candle-stand`, `standard` | round an altar only (below), solid, seen over |
| `offering-bowl`, `kneeling-stone` | round an altar only, walked over |
| `bunk`, `weapon-rack`, `barrel`, `crate`, `table` | in a fortress only (below), solid, seen over. Nothing can be taken from them |
| `tapestry` | on a wall's face, in a fortress only |
| `reeds`, `hot-pool`, `lava` | on the ground, walked through. Lava is crusted over and burns nobody |

- `opaque: true`: it hides what is behind it, for everyone, as a wall does
  (`Entity.hides`), by its circle.
- `mounted: true`: it belongs on a wall. `direction` is the way a piece points, in
  radians from the x axis: a mounted one away from its wall.
- **A solid piece never shuts a way:** without the cells a mover can't plan through
  because of it, every other cell stays in reach, for a mover of 0.3 m and for the
  widest creature the area was made for. In a narrow area there is often no such
  place, and it is left out.
- It is drawn last, unlogged.
- **Marks of wear** are scenery too, drawn after the rest from a list of their own
  (`marks`), closer together, and never solid. On the ground: `floor-stain`, `mould`,
  `scorch`, `scuffs`, `floor-crack`, `weeds`, `fern`, `puddle`, `pebbles`. On walls:
  `gargoyle`, `wall-altar`, `wall-crack`, `damp`, `ivy`. No rule reads them: a cracked wall
  is as strong as any. A crafted floor has none, as it is always the same.

## Fortresses
1 in 10 new areas of a branch with `fortressFittings` (the main dungeon) is made the way `penrose-fortress`: Penrose
caves round a walled **patch**, a regular polygon of the rhombitrihexagonal tiling, of rooms round a hall with an
altar in it. One with no room for it, even in a box half as large again, is an ordinary Penrose cave.

- **The wall** is whole but for 2 or 3 gates, of `brick` (`granite` in a cave of brick). The floor inside is
  `flagstone`; the area's own floor is another. Rooms may have smaller cells than the caves, just wide enough for the
  area's widest creature to pass a doorway.
- **It is optional:** the caves' ways between the stairs never lead through it.
- **Guards:** 5 to 8 of the area's mobs, not more of them, of one faction, drawn as an altar's (below): one inside each
  gate, the others round the altar. No stairs up is within 5 m of them. Other mobs start outside.
- **Finds** lie inside as anywhere, no more and no better.
- Its furnishings (`fortressFittings`) stand by the walls of its rooms, by the drawn kind of room (barracks, store or
  mess), with hangings on its walls. Of the area's other scenery only marks are inside.

## Altars
1 in 10 new areas of a branch with `altarFixtures` (the main dungeon) is made the way `voronoi-altar`: a Voronoi cave
with an open **patch**, a regular polygon of hexagons near its middle, the altar in it. One with no room for it is an
ordinary Voronoi cave.

- The patch's cells have `floor` `flagstone`; the area's own floor is another. The cave is kept open for 2 m round it,
  as a fixture beside a wall would shut a way.
- **Guards:** 3 to 5 of the area's mobs, not more of them, are of one faction that attacks players, drawn from the
  floor's spawn table: the faction by its species' summed weights, then each guard. They stand round the altar, and
  the cells are sized for them like any mob. No stairs up is within 5 m of them.
- **No better finds:** no finds, stairs, other mobs or other scenery but marks in the patch.
- Its fixtures (`altarFixtures`) stand evenly round it: solid ones of two kinds by turns, fewer or none where they
  would shut a way, and at its foot ones walked over.
