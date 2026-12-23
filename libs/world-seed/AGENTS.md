# AGENTS.md: libs/world-seed

The test area: its fixed ids, its fresh states and seeding it (package
`com.pessimisticit.scarcity.world.seed`). Contract: `docs/resources.md` and
`docs/actions.md` ("Game time", "Controllers"). Part of #103;
`services/world` wires it in #112 and deletes its own `Seeder`, `WorldIds`
and `seed/`.

Depends on `libs/resource-model` (the store) and `libs/world-model`
(states). No Spring beans: `Seeder` takes its collaborators in its
constructor. Lint applies with no baseline entries.

## API
| type | what |
|---|---|
| `WorldIds` | `GAME`, `AREA`, `PILLAR`, `ORBITER`, `MOUSE_1`..`MOUSE_3`, `DIVE_GAME`, `DIVE_AREA`, `DIVE_STAIRS_UP`, `DIVE_STAIRS_DOWN`, `DIVER`, `diveMob(i)` (depth 0's mobs), `WALLS` (the test room's four), `diveWall(i)` (depth 0's generated walls, in the generator's order). Fixed, part of the contract with clients |
| `TestArea` | the fresh typed states: game (its `materialPatterns` each material's first, `Materials.fallbackPatterns()`: it is hand-built and draws nothing), area (10x8, `time` 0.0), pillar (the `pillar` prototype at (5, 4): granite, its mass derived) and orbiter (`src/main/resources/seed/orbiter.json`), three mice (`TestArea.mouse(i)`, #287, at the prototype's values, not varied: seeds stay stable) |
| `DiveGame` | the dive game's fresh states (#172, #311): `game(seed)`, the game made from a `GameSeed` (its `materialPatterns` drawn from it); `level(rng)`, depth 0, a generated `Levels.Level`; the area with the diver up and the mobs pending; `diver(level)`, the diver (`diver`, `seed/diver.json`) on the stairs up |
| `DescentGame`, `DungeonStart` | the descent (#1508, the default game): `new DescentGame(characters).make(options, owner, level, rng, build)`, the user's character with its kit up on depth 0's stairs up. An `DungeonStart` is what it and `DiveGame.make` give: game, area, stairs, the traveller (an `Inhabitant`), mobs, walls and level, every id drawn |
| `CreatureSet` | the prototypes that may appear in an area (#1519; `ArenaGame.creatures(options)`: its dens' choices), taken before the room is made. `radius()` is the biggest prototype's radius times `RADIUS_BOUND` (1 + 3 × `Draws.VARIATION`, as spawned creatures' radii are varied, sd 5%); `cellSide()` is `WorldGen.cellSize(radius())`, so that creature passes a one-cell opening with clearance, never below `DEFAULT_CELL_SIDE` (`WorldGen.MIN_CELL`, the side of an area of small creatures). A generated level's set is its `Population`'s, with `Levels.PASSER_RADIUS` (the diver) as the least radius; the orbiter game keeps the test room |
| `ArenaGame` | the arena profile (#455, docs/resources.md "New games"): `Options` (`dens`: `DenCount {prototype, count}`, checked: at least one, each of `MOBS` once, 1 to `MAX_DENS_PER_MOB`; `character`, a `CharacterChoice`, null for the default) and `make(options, owner, characters, rng, build)`, an `Arena` with new ids: the game (its seed drawn, its `factions` each chosen faction hostile to the others), the room (`ArenaRoom`: hexagonal cells of the side its `CreatureSet` needs (#1519), fit for the biggest of the dens' prototypes, in a regular 12-gon of circumradius 20 m filling the `BOX` square, every cell floor but the bedrock ring on its edge, world-gen's `OpenGenerator`; its cells are `Arena.cells`), the dens (cap `DEN_CAP`, `DEN_INTERVAL`, controller `BRAWLER`) at drawn spots `DEN_SPACING` apart, the player (a character made by `Characters` from the options' choice, named for the owner's username and played by them, with its kit, as `Arena.character`) in the middle and up, and the rack (`ArenaRack`: a stash of one of each of `ArenaRack.ITEMS` at `ArenaRack.SPOT`, 1.5 m east, drawn last); `generation` and `draws` begin the area's log. `ArenaGameTest`'s sweep of 200 seeds with eight dens always finds their spots |
| `Rooms` | `enclose(width, height[, thickness])`: four granite `wall` rectangles (0.5 m, each weighing its area of granite 3 m tall) just outside the room [0,W)x[0,H), overlapping at the corners (#296). The test room's walls; `WorldIds.WALLS` are their fixed ids |
| `Population`, `Inhabitant` | what lives on a generated level (#1507): the species drawn from a `SpawnTable` (libs/world-model) once the box is known and before its cell side, which is sized for the biggest of them (never under `CELLS_ACROSS` cells across, or generation may find no room); then each made as a den makes one (`Spawned.varied`), placed on a free spawn and given its kit. An `Inhabitant` is the creature and its items; `storeItems` once the creature is stored |
| `Levels` | `make(depth, rng)`: a generated dive level (#311, #312), depth 0 included. The first draw, `level.strategy` (a categorical over `Levels.STRATEGIES` by `Levels.STRATEGY_WEIGHTS`: squares 1, Voronoi 2, Penrose 1, hexagons 1, rhombille 1, squares-maze 1, rhombille-maze 1, so a quarter of the levels are Voronoi caves, their relaxation rounds drawn too), picks one `Strategy`, a `Tessellation` and a `Generator` made with `WorldGen.make`, whose `type()` and `params` are the log's `tessellation` and `generator`: squares with rooms and corridors, a Voronoi tessellation with caves (`WorldGen.voronoi`) an aperiodic Penrose rhomb tiling, hexagons or rhombille with caves (`WorldGen.penrose`), or squares or rhombille with a maze (#422; the strategy is named `squares-maze` or `rhombille-maze`, its tessellation's type stays `squares` or `rhombille`); all are possible at every depth (choice by depth is #418's). The second, `level.material` (`MaterialDraws.wall`, a categorical by weight), is what its walls are made of. Then the level's shape (#395, `LevelShape`, every distribution a named constant there): `level.width` (gaussian, mean 52, sd 10, truncated to [20, 72) m), `level.height` (gaussian, mean 44, sd 8, truncated to [15, 54) m), centred on a level that played well (area a1d23b9b), `level.cellSide` (gaussian, mean 1.25, sd 0.3, truncated to [1, 1.7) times `WorldGen.cellSize` of the biggest of its mobs (`Population`, drawn between the height and this) or of `PASSER_RADIUS`, the diver's 0.3 m, so never below it, drawn in metres) and one openness draw by strategy: `level.openness.fill` (caves, N(0.53, 0.106) truncated to [0.4, 0.6), the cave `fill`) or `level.openness.roomSides` (rooms, N(1, 0.2) truncated to [0.6, 1.3), a factor on the room sides 2.4 to 5.6 m, which stay at least 2 cells across) or `level.openness.loops` (mazes, N(0.15, 0.03) truncated to [0.05, 0.3), the maze's `loops`, its chambers `MazeGenerator.Settings.DEFAULT`'s 4 cell sides apart). Before the openness, `level.outline` (a uniform index over `Outline.Polygon.DEFAULT` and `Outline.Star.DEFAULT`, #387) picks the level's shape: a regular polygon of `outline.sides` (a uniform index over 3 to 8) standing on a side, stretched to the box (4 sides is the whole box), or a star-shaped polygon in it, mostly not convex; the outline's own draws (`outline.*`) come first among the layout's; the log's `generation.outline` is its `{type, params}`. The walls on the level's edge (`Layout.outer`) are `bedrock` (`Materials.BEDROCK`), the rest the level's material: bedrock marks where the area ends and digging can't go. The bounds are where every seed of `LevelShapeTest`'s sweep and every corner of the ranges makes a level. Cave levels draw their `minRoomy` as 6% of the cells of the least share of the box the outline may cover (`Outline.leastShare`) (at most 40) and rooms and caves are retried more often (100 and 40 attempts), since a small level has few cells. The ranges of the width, height and side are `LevelShape.Ranges` (`FULL` by default; `Levels.make(depth, rng, ranges)`, `DiveGame.level(rng, ranges)` and the `Seeder` constructor with `ranges` take others, so tests can have small quick levels; the draws are still recorded as gaussians over the narrower range, each mean held inside it). A `Level` carries its `width`, `height` and `cellSide`; the `tessellation` and `generator` params show the drawn values. A new level from a seed differs from before #395; stored levels are unchanged. A Voronoi level then draws `level.relaxations` (#424), its rounds of Lloyd relaxation, a categorical over 0 to 5 by `Levels.RELAXATION_WEIGHTS` (1, 1, 2, 3, 2, 1: 3, the rounds of the levels that played well, the most likely; 0 is raw Voronoi, chaotic, with many thin cells), after the openness and before the layout; the other strategies draw nothing there. The `tessellation` is `squares {cols, rows, size}` , `voronoi {width, height, sites, relaxations}` (the drawn rounds) or `penrose {width, height, edge}`, the `generator` `rooms-and-corridors {...}`, `cave {fill, smoothing, minRegion, clearance}` or `maze {algorithm, chamber, loops, clearance}`. A `Level` has its `material`, the walls (no ids; `wall`s of that material, each weighing its area of it 3 m tall), the stairs up at the layout's up point (where a traveller arrives), the stairs down, the stairs' masses varied around their prototypes' (`stairs.up.mass`, `stairs.down.mass`), then its mobs (`Population.settle`), and how it was made: `tessellation` and `generator` (`{type, params}`) and every draw in order, for the area's first log entry. services/world's `Crossing` makes levels below with it |
| `Seeder(store, tx, rng, generated).seed()` | one transaction; seeds each game that is missing (test game, dive game); true if it seeded either; `seedAreas()` is the same and returns the ids of the areas it created (world refreshes just those queues at startup; the seeded areas already carry their queue). `rng` draws the dive game's seed (`GameSeed.draw(rng, build)`, `build` the server's git sha; the 4-argument constructor uses `unknown`), then depth 0; the pattern draws go to the debug log. For a dive game already stored, it logs a warning when its seed is from another build; `generated.made(areaId, level)` is called in the transaction once a generated area is created, so the caller begins its log (services/world `LevelLog`). Run it after Flyway |

## Seed
When `GAME` doesn't exist: game, area, pillar, orbiter, three mice created with
`ResourceStore.create`. Versions after: **game 2, area 10, the rest 1**
(creating a child bumps its parent); the area's children are pillar, orbiter,
three mice and four walls (#296). The mice (#287, `mouse` prototype, controller `microbe`, step/wait) are at (1,1), (9,1)
and (9,7), free to roam and to collide with the orbiter now and then (that tests collisions over time); they are `pending` from time 0 and
the orbiter, whose id sorts first, stays `activeEntity`. A newly seeded room therefore has them;
an already-seeded one does not (seeding skips an existing game, see "No upgrade path"). The orbiter has `controller {"kind":"service","principal":"orbital"}`,
no `behaviour` and `actions` step/wait/throw, at (8,4) with speed 0.5. No
log entry: the area's first advance starts the log with a snapshot.

When `GAME` exists nothing is written. Two instances seeding at once: the
loser's insert hits the primary key, and its `DuplicateKeyException` is
caught.

**The dive game** (#172) is seeded beside the test game, each only if its own game
is missing (so a deployed world gets it without the test game being touched). Its depth 0
area has children stairs up, stairs down, diver, its mobs (`diveMob(i)`), then its generated walls; the diver is `activeEntity` and
the mobs `pending` (all idle since 0, ties break by id, so the diver's id sorts first).
Every level is generated (#311): depth 0 here, the ones below by `Crossing`, each from the
world's random source, and each area's log begins with a snapshot holding how it was made
(docs/log.md). The diver finds its way round the walls with `libs/pathfinding`. Mobs in the queue mean going back to a level
needs the intelligence services to act. Stairs up at depth 0 lead nowhere (yet).

**No upgrade path.** The tick loop's state (area `clock`, orbiter
`behaviour`) is not ported: the human chose to start the world clean
(2026-11-14). services/world's migration `V3__start_clean` empties the old
test area, so this seeds it afresh. If the shape changes again, decide then
whether to upgrade or start clean.

**`up` (#148, now `activeEntity`, #164) was not in the seed that V3 left in the cluster**, so services/world's
`V4__bootstrap_up` writes the turn queue into every area with no `up` that has never
advanced. `BootstrapUpMigrationTest` runs it on the old shape. Computing `up` at load for
any area is #158.

## Tests (Testcontainers)
`DbTest`: one Postgres with the world schema's migrations (libs/world-db, so `modules.yaml`
lists that directory in `paths`), tables truncated before each test (the
ids are fixed). `FreshSeedTest`: versions, children and states; seeding
again writes nothing; two instances at once seed once.
Tests run concurrently (`junit-platform.properties`, #440), so a test
touching Postgres extends `DbTest`, which serialises it under the
"database" resource lock.
