# Resources: the game-state contract

Owned by the root agent. Read this if your module reads, writes or subscribes to
game state (`libs/resource-model`, `services/world`, `services/subscriptions`,
the clients). The rules here are binding across modules; the reasons behind them
are in [`decisions.md`](decisions.md). The library that implements the contract
is [`libs/resource-model`](../libs/resource-model/AGENTS.md); services use it and
never reimplement any of this.

## Shape
Everything in the game context is a **resource**: games, areas, entities,
items and cells.

A resource is **flat JSON**: the envelope keys and the resource's own keys sit
side by side, and `resourceKind` says which Java class (`libs/world-model`)
reads it. There is no `state` object.

```json
{
  "resourceKind": "entity",    // game | area | entity | item | cell
  "id": "entity:7f3c…",        // globally unique, kind-prefixed
  "version": 41,               // integer, +1 on every change (see below)
  "children": ["item:…"],      // contained resources, by id
  "entityKind": "mob",         // entities only: fixed | mob | npc | player
  "prototype": "mouse",        // entities only: the named template it was made from
  "name": "mouse",             // …and the entity's own keys: position, hp, actions…
  "position": {"x": 3.0, "y": 2.0}
}
```

`Resource` is an abstract class in `libs/world-model`: `Game`, `Area` and
`Entity` extend it, `Entity` is extended by `Fixed` (and `Stairs`), `Mob`,
`Npc` and `Player`. An entity's `prototype` names its template: a creature
of the game is a mob class (`Mob` → category → faction → mob, "Appearance"
below), every other prototype a JSON file in
`libs/world-model/src/main/resources/prototypes/`; a prototype whose class has
extra fields (`stairs-down` and `stairs-up`, both `Stairs`) reads as that class. A client never decides the class:
the server reads it from `resourceKind`, `entityKind` and `prototype`, and
rejects what doesn't fit. In the database `resources.state` holds this JSON
without `id`, `version`, `children` and `resourceKind`, which have columns.

## Glossary
| type | contains | what it is | example |
|---|---|---|---|
| `game` | areas | one run or world. A generated one has a `seed`; its `materialPatterns` say how its walls look ("Materials", below) | dungeon 123 |
| `area` | entities, cells | one connected space, enclosed by its walls; it has no size of its own ("Walls", below). Its `depth` is its level: 0 is the first, and a larger depth is further down (absent reads as 0, and it is always written) | citadel 456 |
| `entity` | items (a stash's, or what a creature carries) | something that occupies a position in an area. Its `entityKind` is `fixed` (doesn't move), `player` (a character), `npc` (a scripted character a service plays like a player), `mob` (a creature that moves by itself, hostile or neutral) | orc 789 |
| `item` | (items, later) | a thing that can't act and can be picked up: lying in a stash, or carried, and maybe worn, by a creature ("Items and stashes", "Equipment", below) | pebble 012 |
| `cell` | nothing | one convex piece of an area's floor plan: `floor`, `wall` or `rock`, with its neighbours ("Cells", below). A `wall` entity's shape is its cell's polygon | cell 345 |

So `game:123 ⊃ area:456 ⊃ entity:789 ⊃ item:012`, and `area:456 ⊃ cell:345`. Use these words in code, APIs
and docs. Don't use "zone", "map", "mob" or "level" for them.

### Physical attributes (SI units)
Every entity but a placeholder (which only holds an arriving entity's place)
and a stash (which holds items, "Items and stashes") is a physical object, with these keys; the server is the source of truth and
clients never make values up. Units are SI: lengths in **metres**, mass in
**grams**, time in **seconds** (positions and area sizes are metres too).

| key | meaning |
|---|---|
| `mass` | grams. Required on a stored physical entity |
| `radius` | metres; the entity is a circle of this radius, and clients show the diameter as 2 × radius. A stored physical entity has exactly one of `radius` and `polygon` |
| `polygon` | the entity is this convex polygon: 3 or more vertices `{x, y}` in **area coordinates** (metres, not relative to `position`), counter-clockwise, no two equal. Its `position` is the polygon's centroid, written by the server, for selection and the inspector only. Only fixed entities have one for now. A wall has none of its own: its shape is its cell's `polygon` ("Walls", below) |
| `overlap` | boolean: others can stand on or in it (stairs, a stash), so it is no obstacle to a step or a thrown line. Always written; absent reads as false |
| `damageable` | boolean: damage affects its `hp`. Always written; absent reads as false |
| `maxHp` | on a damageable entity, optional: the most `hp` it has when whole. A creature made from a species or a race has that hp times its toughness factor ("Skills"); one without it counts its current `hp` as the base at its first `level-up`. Raised by `hpPerLevel` at each new character level and rescaled when `toughness` rises; what that does to `hp` is "Max hp", below |
| `hpPerLevel` | optional, > 0: the hp each new character level adds to `maxHp`, times the toughness factor. A species gives 10% of its hp (`Progression.HP_PER_LEVEL_FRACTION`), a character its race's; varied (`Draws.vary`, unlogged) when made; absent: 10% of its max hp |
| `regeneration` | optional, > 0, on a creature: the share of its `maxHp` it regains each game second ("Regeneration"), from its race or species; absent: 0.002 (`Progression.REGENERATION`). Not varied |
| `regenerationWhenStruck` | optional, 0 to 1, on a creature: the share of its regeneration a blow can't hold back, from its species; absent: 0.1 (`Progression.REGENERATION_WHEN_STRUCK`). Not varied |
| `healing` | on a hurt creature, `{at, suppression}`: its `hp` is as of game time `at`, when the share `suppression` (0 to 1) of its regeneration was held back by the last blow. Absent when it is whole |
| `kills` | optional whole number, on a creature: how many its own actions have killed (`die`); absent: none |
| `skillPoints` | optional whole number >= 0: unspent skill points, +2 at each new character level (`Progression.SKILL_POINTS_PER_LEVEL`), spent on skills by `train` ("Skills"). Absent until the first level gained |
| `skills` | optional map, skill name to level (a float >= 0), present only once a skill is discovered ("Skills"); absent (an empty map in Java) when none is. In the order they were found |
| `aptitudes` | optional map, skill name to the levels one spent skill point buys in it (a float > 0); a skill not in it rises at 1.0 ("Skills"). A character's are its class's times its race's modifiers ("Characters"); absent on a mob |
| `attributeGains` | optional `{strength, dexterity, intelligence}`, each a float >= 0: what each new character level adds to those attributes (`level-up`). A character's are its race's; absent on a mob, which gains no attributes. Only on an entity with attributes |
| `hp` | present exactly when `damageable` is true. An entity whose `hp` reaches 0 dies: it is destroyed, leaving a corpse if it has a `body` (`action-types.md`, `damage` and `die`), so one still in play has `hp` > 0 |
| `speed` | m/s, on things that move. **1 m/s is the usual speed** of an entity that walks (a person); faster or slower is a choice of its prototype. A `step` goes at most speed × 5 s (`action-types.md`) |
| `stepReach` | metres, how far one `step` may go: `speed` × 5 s, on every entity with a `speed`. **Derived**: the server writes it so a client can draw the reach without copying the rule, and drops it on read, so it is never a source and never disagrees with `speed` |
| `vision` | metres, how far it sees. From its prototype (10 m for every creature for now). A client frames the entity it controls to this radius, and an intelligence service is told only of what is within it (`actions.md`, "Line of sight") |

### Attributes and factions
A creature (a mob, and later a player or an npc) has four **attributes**,
floats > 0 that the combat rules read (#449). It has all four or none; an
entity with none (a wall, a pebble) has none of the keys. A creature's
`level` is its attribute, unrelated to an area's `depth`.

| key | meaning |
|---|---|
| `level` | a float: the **character level is `floor(level)`** (at least 1) and the fraction is the progress to the next. Every rule that reads a level reads the floor; no combat rule does. An entity starts at 1.0; a mob made from a species gets its species' level, varied (a 2.6 is level 2, 60% of the way to 3). It rises through `experience` after a kill: `level += share / toNext(floor(level))` with `toNext(L) = 10 × L^2.5`, carried over several levels (`action-types.md`, `experience`) |
| `strength` | how hard it hits: its weapon's damage is multiplied by `1 + ln(1 + strength / 4)`, a thrown item's too; how much a held weapon's mass slows its blow; and how much it carries before encumbrance lowers its evasion |
| `dexterity` | how deft it is: raises its accuracy and its evasion, each by `1 + ln(1 + dexterity / 5)` (`action-types.md`, `melee-attack`) |
| `intelligence` | how clever it is (no rule reads it yet) |
| `faction` | text, the side it is on (`vermin`, `goblin`, `beast`); whom it attacks is the game's faction relations ("Factions", below). Optional |
| `foes` | list of entity ids, those that have attacked it (`melee-attack`, hit or miss), oldest first, each once. Absent when none has. Its controller may strike back ("Factions") |

A prototype gives its creatures their faction, and attributes from which
each creature's are drawn when it is made: each a gaussian with mean the
prototype's value and sd 5% of it, truncated to `[Double.MIN_VALUE,
2 × mean)` (`Draws.vary`), drawn in the order level, strength, dexterity,
intelligence, unlogged like the rest of the creature's draws. The
mouse's prototype: level 1.0, strength 0.5, dexterity 4.0, intelligence 1.0,
faction `vermin`. A mouse stored before these keys existed has none of them
and reads as before.

### Regeneration
Every creature with a `maxHp` regains hp all the time (#1503), in a fight or
out of one: there is no combat state. Each game second it regains

    maxHp × regeneration × (1 + ln(1 + strength / 10) + ln(1 + dexterity / 10))

`regeneration` being its race's or species' share; its level counts through
`maxHp`. A level 1 human (strength 3, dexterity 5) is whole from nothing in
about 5 minutes of game time, a troll, with five times the usual share, in one.

A **blow** (the `damage` effect) holds it back to a minimum, the creature's
`regenerationWhenStruck`, and the rest returns as `1 − e^(−t / 20 s)`: 63% of
it after 20 s, 95% after a minute. The minimum is a species' own, a tenth for
most: next to nothing between the blows of a fight, and all of it once a
creature gets away. A troll keeps half, about 0.4 hp a second however often it
is hit, so weak blows alone never bring one down. Damage that **lasts**, such as a poison's
(none yet), lowers `hp` but is no blow: it holds nothing back
(`Creature.struck` is the blow's alone).

It is worked out, not ticked: `healing` says what the stored `hp` is as of, and
what was regained since is exact however the time is split (`Creature.asOf`).
A creature is brought up to date whenever an action of its own ends or is
interrupted (that entry's change has the new `hp`; there is no entry of its
own), and by a rule before it changes `hp` or what it comes back by (`damage`,
`level-up`, `raise-skill`). So during a long action the stored `hp` is the one
it had at the action's start. It makes no draw.

### Characters
A user's **character** (#1487) is a `player` made from three choices, each one
class in `libs/codex`, listed by the game's content (`Content.races()`,
`characterClasses()`, `backgrounds()`) and looked up by name through
`Characters`, an injected catalogue. Each shapes it over a different span:
the race is its body for life, the class how it grows and so the role it
leans to, the background only how it starts. None locks anything out: a
skill a class isn't apt at still rises, more slowly. One of each so far:

| choice | key on the player | sets | the one there is |
|---|---|---|---|
| **race** | its `prototype` (its appearance is the prototype's, `appearances.json`) | body, size, mass, speed, vision, hp, `hpPerLevel` and `regeneration`, attributes and `attributeGains`, natural weapon, and modifiers on the class's aptitudes | `human`: category `humanoid`, mass 70 kg, speed 1.0, vision 10 m, radius 0.25 m, hp 10.5, `hpPerLevel` 2.5, attributes level 1.0, strength 3.0, dexterity 5.0, intelligence 3.0, gaining 0.15 of each a level, bones, red blood, fists (`unarmed`, damage 1.0 bludgeoning, accuracy 1.0, reach 0.3 m, strike time 1 s); no aptitude modifiers (the baseline) |
| **class** | `characterClass` | `aptitudes` | `fighter`: `toughness` 1.2, `armour` 1.1, `shields` 1.1, `throwing` 0.9, `unarmed` 0.9, every other skill 1.0 |
| **background** | `background` | starting `skills` and items, nothing after | `adventurer`: skills `swords` 1.0, `armour` 0, `shields` 0; a short sword, a buckler, leather armour, a leather cap and leather boots, each `p` 1 |

A character's **aptitudes** are its class's times its race's modifiers, skill
by skill (a skill either leaves out counts 1.0): a fighter of a race with
`shields` 0.8 has `shields` 1.12. Every character has the same actions
(`Characters.ACTIONS`: `step`, `wait`, `strike`, `pick-up`, `drop`, `equip`,
`unequip`, `train`), and its items add theirs.

A character is made as a den makes a mob, every draw unlogged
(`Draws.vary`, sd 5%), in this order: its mass, speed and radius; its
attributes (`Attributes.vary`, then `level` set to 1.0: every character starts
at level 1); its natural weapon; its race's `hpPerLevel`; its background's
skills above 0; then its background's kit (`Kit.draw`, each item's id after
it). Its aptitudes and attribute gains are not varied. Its `hp` and `maxHp`
are its race's times its toughness factor; it is `damageable`, doesn't `overlap`, and has no
`skillPoints` until its first level. Its
kit is equipped as a mob's is (a piece is worn when its slots are free) and is
its children; `wearing`, `wielding` and `wornProtection` follow from it
("Equipment"). Its `name` is the one the user chose
(`options.character.name`, "New games"), else their username. The race, class and
background values are tuned in `libs/combat-sim`, which fights this character
against the game's creatures under the game's rules (#1518). A `player` made
otherwise (the seeded test area's) has no
`characterClass` or `background`.

A mob made by a den (`action-types.md`, `spawn`) has a **`spawner`** key: the
id of the den (`entity:…`), optional, absent on every other entity. The den
counts the entities in its area with its id as `spawner` to hold its `cap`.

### What lives on a floor
A **floor** says how far down the dungeon an area is: its `depth` + 1, so the
first is floor 1. The **area** is the place itself, the resource with its
walls and its mobs. **Level** is how strong a creature is (`level`); it is not
a place.

A generated area (a dive's) is made with its mobs in it (#1507), drawn from
the **spawn table** of its branch. A branch is a class in `libs/codex` that
implements `DungeonBranch`; there is one so far, `MainDungeon`. A themed branch
is another class, with its own mobs and rarities. A species' chance on a floor
is its weight over the sum of every species' in the branch:

    weight = rarity × exp(−(ln(floor / home) / sd)² / 2)

- **Rarity** is how much the species belongs in the branch, not how dangerous
  it is: common 10, uncommon 2.5, rare 0.5.
- **Home** is the floor it is likeliest on: `1 + 3 × (its level − 1)`, at least
  1 (`homeFloor`, which a branch may override). So a goblin (level 2) is at
  home on floor 4, an ogre (5) on 13.
- **sd** is 0.35 above its home (`spreadAboveHome`) and 0.4 below it
  (`spreadBelowHome`). The curve is in the ratio of the floors, so species
  spread wider the deeper they live, and it never reaches 0: there is no
  cutoff, only a mob from further down turning up now and then.

How many: a gaussian about the area's box over `squareMetresPerMob` (190, so
about 12 on an average floor), sd 20%, rounded, at least one. A species too big
for an area's box is left out of its draw, and the area's cells are sized for
the biggest that was drawn. Each mob is made as a den makes one
(`action-types.md`, `spawn-make`) and starts on a free spot, 5 m or more from
the stairs up where there is one. Each piece of its kit that names no quality
may get one: `crude` near the top, `fine` around floor 12, `masterwork` around
25, else plain. No draw is logged. `libs/combat-sim`'s `floors.md` lists every
floor's chances and how a fighter fares there.

### Factions
A game's **faction relations** say whom each faction's creatures attack on
sight: a map of faction name to `{"hostileTo": [side, …]}`, where a side is
a faction or `player`, which names every `player` entity whatever its
`faction`. A faction the map doesn't list, or whose list is empty, is
**neutral**: its creatures attack only their `foes`. Every creature counts
its `foes` as targets, whatever its faction. The relations are what a
controller plays by, and what the `experience` rule shares a kill's experience under (`action-types.md`); no rule refuses a `strike` at a creature it isn't
hostile to.

The standard relations are `libs/codex`'s `factions.json`:

| faction | `hostileTo` |
|---|---|
| `goblin` | `player` |
| `beast` | `player` |
| `demon` | `player`, `angel` |
| `vermin` | none |
| `swarm` (spiders, wasps) | `player` |
| `reptile` (snakes, newts, wyrmlings) | `player` |
| `winged` (crows, bats) | `player` |
| `giant` | `player` |
| `undead` (skeletons, ghosts) | `player` |
| `aberration` (oozes, eyes, fungi) | `player` |
| `outlaw` (cutthroats, bandits) | `player` |

A game may set its own in `factions` ("Games", below); without one it plays
by the standard relations. An arena (#455) makes its fighting factions
hostile to each other and not to `player`, so its player is left alone until it strikes.
world sends the relations of the area's game with each intelligence turn
(`actions.md`, "Intelligence services").

### Bodies
A creature (a `mob`, `npc` or `player`) may have a `body`, from its
prototype: `{"bones": bool}`, e.g. `{"bones": true}` on the goblin, the wild
dog, the mouse and the diver. One with a body leaves a corpse when it dies.
An entity with no `body` (a pillar, the orbiter, a mob made before #542)
leaves nothing.

A creature that bleeds has a `bloodColor`, from its prototype: `red`,
`blue`, `green`, `yellow` or `black` (`BloodColor`); not all blood is red.
The goblin, the wild dog, the mouse and the diver bleed `red`. One without it
(an ooze, a spectre) leaves no blood (`action-types.md`, `bleed`).

### Corpses
A **corpse** is a `fixed` entity with `overlap: true`, not `damageable`, left
where a creature with a body died (`action-types.md`, `die`). It has the dead
creature's `radius` and `mass`, `of` (the dead creature's prototype, which a
client draws it from) and `bones` (whether it had any). It ages through three
prototypes (`action-types.md`, "Ageing"): `corpse` ("goblin corpse"),
`rotten-corpse` ("rotten goblin corpse") and `bones` ("goblin bones"), keeping
its id; a rotten corpse without bones is destroyed instead. While it ages its
`actionInProgress` is an `age`.

### Stains
A **stain** is a mark on the floor or on a wall: a `fixed` entity with
`overlap: true`, not `damageable` and no `mass`, a `radius` for its size, and
`on`, the wall entity it is on (absent on the floor), `bloodColor`, the
colour of the blood (that of the creature that bled it), and `direction`, the
way the blood flew, in radians from the x axis (clients draw a splatter's
streaks along it). Blood ages through
`blood`, `dried-blood` and `bloodstain` (`action-types.md`, "Ageing"), the last
for good. A hit makes it (`action-types.md`, `bleed`); scorch marks are later.

### Shapes
An entity's **shape** is its `radius` (a circle) or its `polygon`. In Java
it is `Entity.shape()`, a `Shape` that answers the geometry the rules need:
when a moving circle first touches it, whether a circle overlaps it, and its
bounding box. Rules ask the shape and never test which shape it is
(`decisions.md`, 2026-11-23). Only an entity with a `radius` moves, for now.

### Stairs
Stairs (`Stairs`, prototypes `stairs-down` and `stairs-up`) lead to another
area (`actions.md`, "Crossing areas"). Two keys say where:

| key | meaning |
|---|---|
| `to` | the id of the paired stairs entity on the other level. Absent (null) while that level isn't made yet, and on the stairs up at depth 0, which lead nowhere |
| `toArea` | the id of the area that holds the paired stairs, so a reader finds the level beyond without a search (#235). Absent exactly when `to` is |

Both ends of a pair are linked when the level is made, each naming the other
and its area. A pair is never relinked.

A third key is the trail of whoever left by them last, which mobs may follow
(`actions.md`, "Pursuit"):

| key | meaning |
|---|---|
| `taken` | `{"entity", "side", "at"}`: the player or npc that left by these stairs last, its side ("Factions"; absent for none) and the area's time then. Gone once it is back in this area; absent when there is none. A mob leaves no trail |

### Too big for an area
A generated area's ways are made for the biggest creature it is made with, and at
least for the diver (0.3 m). The area's `passage` is that radius in metres. A
creature with a larger `radius` (a giant that followed someone by the stairs)
goes past walls and other `fixed` entities as if its radius were `passage`, so it
can go wherever the area's own creatures can (`Contacts.wallRadius`). Everything
else takes its whole `radius`: contacts with creatures, reach, thrown items, and
how it is drawn, so its body may overlap a wall. An area with no `passage` (the
test room, one made before #1505) narrows nobody.

### Walls
A **wall** is a `fixed` entity with `overlap: false`, made from the `wall`
prototype and a material ("Materials", below), that names its **cell**
("Cells", below). The cell holds the outline and the adjacency; the entity
holds what the wall is (name, material, mass). The wall's shape, in the
rules and on screen, is its cell's `polygon`, and it has no `polygon` of
its own: one source of truth. An area is open floor wherever no wall covers
it.

```json
{
  "resourceKind": "entity", "id": "entity:…", "version": 1, "children": [],
  "entityKind": "fixed", "prototype": "wall", "name": "granite wall",
  "material": "granite", "mass": 8100000.0,
  "cell": "cell:…",
  "position": {"x": 1.0, "y": 0.25},
  "overlap": false, "damageable": false
}
```

| key | meaning |
|---|---|
| `cell` | the id of its cell, a `wall` cell of the same area. Required. Loading a wall without its cell is an error, not a wall with no shape |
| `material` | what it is made of, a name in the materials catalogue; one per area, drawn when the level is made. A client draws a wall (its cell's polygon) with the pattern its game's `materialPatterns` gives that material (`content/sprites`, `patterns`), or `content/sprites`' `materials` when the game has none |
| `mass` | derived: the material's density × its cell's area × 3 m (a wall stands floor to ceiling). The example is 2.7 t/m³ × 1 m² × 3 m |
| `damageable`, `hp` | as for any entity; false for now (digging comes later, #234) |

- **Enclosed.** The walls of an area leave no gap between its open space
  and the outside; generation and seeds guarantee it, the engine doesn't
  check it. Walls don't overlap one another: each is one cell.
- **No size.** An area has no `width` or `height`. A client fits its view,
  and limits panning, to the bounding box of the shapes it has loaded, and
  never stores it.
- **Collision.** A wall is an obstacle because it doesn't `overlap`, like a
  pillar (`actions.md`, "Interruption"; `action-types.md`, `step` and
  `line-attack`). There is nothing about walls in the rules, and no other
  boundary.

### Cells
An area keeps the **cells** it was generated from (`decisions.md`,
2026-11-25): convex polygons that tile its floor plan with no gap and no
overlap. Each is a resource, `resourceKind: "cell"`, id `cell:<uuid>`, a
child of its area (`GET …/{area}/children?type=cell`, paged). Cells give
the area its structure, and controllers plan paths over them
(`libs/pathfinding`). Collision doesn't use them: it is still a circle
against the obstacles' shapes, a wall's being its cell's polygon, and
nothing tests whether a mover is inside the floor.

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
| `kind` | `floor`: open. `wall`: solid and touching floor (it shares an edge or a vertex with a floor cell); exactly one `wall` entity names it. `rock`: solid and touching no floor; no entity names it |
| `polygon` | 3 or more vertices `{x, y}` in area coordinates, counter-clockwise, convex, no two equal. A vertex may lie on the straight line between its neighbours, where a neighbouring cell was split (below) |
| `position` | the polygon's centroid, written by the server |
| `neighbours` | one entry per edge, in order: entry `i` is the edge from vertex `i` to vertex `i + 1` (the last to the first). `cell` is the cell across it, or null where the tiling ends. `width` is present only between two floor cells |
| `width` | metres: twice the greatest distance from a point on the edge to a non-floor cell (or the tiling's end). A disc of diameter `width` can cross the edge somewhere, and no bigger disc can |
| `clearance` | floor cells only: metres from the centroid to the nearest non-floor cell (or the tiling's end) |

- **A tiling with no T-junctions.** Every edge is shared whole with exactly
  one other cell, or with none where the tiling ends. Both cells hold the
  shared vertices as equal positions, compared exactly. Where one long edge
  would meet two cells, it is two edges, with a vertex between them on the
  line.
- **Passable.** A mover of radius `r` may go from floor cell A to its
  neighbour B when `r <= clearance` of A and of B, and `2r <= width` of
  their edge. Planning uses this; every `step` is still checked by the
  rules (`actions.md`, "Interruption").
- **Changes** are resource changes like any other: version +1, logged and
  published in the area's batch. A cell that changes kind is changed, and so
  are the cells nearby whose `clearance` or `width` that changes. A wall
  entity is created or deleted with it. A **split** deletes the cell,
  creates its pieces (new ids), and changes each neighbour that gains a
  vertex on its shared edge.
- **Who sees them.** For now every cell is readable like every other
  resource. `rock` cells show the floor plan behind the walls, which
  one wall per cell (2026-11-24) keeps the walls from showing. When fog of
  war comes, it filters cells as it filters entities.

### Materials
Walls and pillars are made of a **material** from the catalogue in
`libs/world-model/src/main/resources/materials.json` (`Materials`): each has
a `name`, a `density` in **grams per cubic metre** (so mass needs no
conversion), a `weight` and the `patterns` it may be drawn with.

| material | density (kg/m³) | weight | patterns (first: the fallback) |
|---|---|---|---|
| granite | 2700 | 6 | ashlar, cave-rock, setts, rubble, mossy |
| limestone | 2500 | 5 | ashlar, rubble, mossy, carved |
| sandstone | 2300 | 4 | sandstone, ashlar, rubble |
| basalt | 3000 | 3 | basalt, cave-rock, setts |
| slate | 2800 | 3 | setts, cave-rock, rubble |
| marble | 2710 | 2 | ashlar, carved |
| obsidian | 2400 | 1 | cave-rock, carved, basalt |
| brick | 1920 | 3 | brick |
| concrete | 2400 | 1 | ashlar, setts |
| oak | 750 | 1 | timber |
| pine | 500 | 1 | timber |
| iron | 7870 | 0.5 | setts, carved |
| steel | 7850 | 0.25 | setts, ashlar |
| ice | 917 | 0.5 | cave-rock, carved |
| bedrock | 3000 | 0 | bedrock |

**Bedrock** is a marker: the walls along an area's outline are made of it, to tell players the area ends there and
that digging that way is impossible (there is no digging yet). Its `weight` is 0, which means no level draws it
as its wall material and no game draws patterns for it: `level.material` is a categorical over the materials
with a weight above 0, the same weights in the same order as without bedrock (it is last in the file), and
`materialPatterns` has no `bedrock` key. A client always draws it with the `bedrock` pattern.

- **Per area.** A generated level draws its walls' material once
  (`level.material`, a categorical over the catalogue by `weight`, in its
  generation snapshot, `log.md`). The test room is granite.
- **Derived mass.** A wall or pillar weighs its footprint (polygon area, or
  πr²) of its material, 3 m tall. A prototype with a `material`, a shape and
  no `mass` gets its mass this way (the `pillar`: granite, 6 362 kg).
- **`materialPatterns`** on a `game`: an object from each material to the
  pattern every area of that game draws it with, one of the material's
  `patterns`, drawn from the game's `seed` (below): for each material in
  catalogue order, a uniform index over its patterns
  (`game.pattern.<material>`; none for a material with one pattern). Key
  order carries no meaning (the store may reorder it). Absent on a game
  that has none; a client then uses `content/sprites`' `materials`. The
  test game, built by hand, has no seed and each material's first pattern.
  A stored map that no longer fits the catalogue (a material removed, a
  pattern no longer allowed) is drawn again from the seed when the game is
  read, or set to each material's first pattern without one; never an
  error.

### Floors
A generated area has a **`floorColor`**, drawn once when it is made (uniform, unlogged; the level's last draw): `umber`,
`clay`, `sand`, `moss` or `slate`. It says only how the floor looks. The shade is the client's (`content/sprites`,
`floors`); an area without one (built by hand, or made before #1575) is drawn as `umber`. Floor that is `remembered`
("What a player sees") is drawn grey, whatever its colour, so no `floorColor` is a grey.

### Games
| key | meaning |
|---|---|
| `name` | text |
| `seed` | a generated game only: `{"value", "build"}`. `value` is an integer in [0, 2^53) (exact in JavaScript), the source of the game's own draws (its `materialPatterns`; its levels are drawn as they are made, and logged in their snapshots, `log.md`). `build` is the git sha of the server that made it (`unknown` from a local build). The same value and build make the same game; a seed from another build may not, so a client should warn its players when `build` differs from the running server's, and the world logs a warning for it at start |
| `materialPatterns` | "Materials", above |
| `factions` | the game's faction relations ("Factions", above); absent: the standard ones |
| `status` | `open`, `idle`, `closed` or `archived` ("Game status", below); a new game is `open` |
| `statusAt` | the wall time (ISO 8601, UTC) the status was set; absent: `open` since the game was made |
| `closedBecause` | a `closed` or `archived` game only: `abandoned`, `won`, `died` or `idle` |
| `result` | on a game its character's death closed (`closedBecause: died`): how it went, `{"character", "race", "characterClass", "background", "depth", "level", "kills", "killedBy": {"prototype", "name"}, "time"}`. `depth` is the deepest area it reached (0 the first), `level` its level (a float), `kills` its own, `time` the game time it died at; `killedBy` is absent when nothing did or that was gone. It stays when the game is archived |
| `owner` | the user who made the game (`POST /games`, below; #572): `{"sub", "username"}`, from their token then (a list names the owner without asking auth); absent on a game a seeder or a service made |

```json
{"resourceKind": "game", "id": "game:…", "version": 2, "children": ["area:…"],
 "name": "Dive game",
 "seed": {"value": 6529064058449557, "build": "3f9c2e1"},
 "materialPatterns": {"granite": "setts", "limestone": "ashlar", "oak": "timber", "…": "…"},
 "status": "open"}
```

### Game status
A game's `status` (#503, part of #500) says whether it can be played:

| status | meaning |
|---|---|
| `open` | someone is in the game: it can be played and spectated |
| `idle` | open, but nobody has acted in it for 7 days of wall time; it can still be played, and is `open` again once someone acts |
| `closed` | over: abandoned by its owner or the service playing it (#572), won (#504), everyone in it died, or idle for 30 days (`closedBecause: idle`). It can be spectated, not played |
| `archived` | closed for longer than its grace (7 days, or 1 day if only services played it): its areas and their log are deleted, and only the game remains, with no children (#505) |

- **Acting.** Game time only passes when someone acts, so `world` keeps the
  wall time of each area's last intent, and a game's is the latest of its
  areas' (or when it was made). An intent from an intelligence service
  (`actions.md`, "Intelligence services") doesn't count: it plays the
  game's creatures, not its characters, so a level with only mobs in it
  doesn't keep its game open. The time isn't part of the resource's JSON.
- **The sweep.** Every 5 minutes `tasks` (a k8s CronJob, #578) makes
  `open` games quiet for 7 days `idle`, `idle` ones that someone acted in
  `open` again, and either quiet for 30 days `closed` (`tasks.games`:
  `idle-after`, `close-after`; the schedule is the CronJob's). A status lags
  behind by up to one sweep.
- **The archiver** (#505) runs after the sweep, in the same `tasks` run. A
  `closed` game is `archived` 7 days after it closed if a user controls an
  entity in it, 1 day after if only services played it (a dive, an orbiter;
  `tasks.archive`: `grace`, `unplayed-grace`); `statusAt` is then when it
  was archived, and `closedBecause` stays. Its areas are then deleted, one
  at a time, with their cells, entities, items, log and turns; each adds one
  to the game's `version`. A run deletes for a few minutes at most and the
  next carries on, so an `archived` game can still list areas for a while.
  Reading a deleted area is a `404`.
- **A closed or archived game takes no intents**: `POST /intents` there is
  a `409` and nothing is written (`actions.md`). Its areas' turns are
  deleted from world's turn outbox, and the turn feed doesn't list them
  (`websocket.md`), so no controller is given a turn in it again. An intent
  that read the game playable commits before the game closes.
- **Its last character dies** (#1508): the advance that killed it closes the
  game in the same transaction, `closedBecause: died`, with its `result`, and
  deletes its turns. Any game with a `player` in it, so an arena too; one
  whose only traveller is an `npc` (a dive) isn't closed by a death. Nothing
  is revived.
- A game's status changes are not published over `LISTEN/NOTIFY` (a game is
  in no area); a client reads the game again.
- **Its owner abandons it** (#572): `POST /api/world/games/<game id>/abandon`
  (no body) closes an `open` or `idle` game with `closedBecause: abandoned`,
  under the same lock as the sweep, deletes its turns from the outbox, and
  answers **200** with the game as it now is. Anyone but the `owner.sub` (another
  user, a service principal, anyone on a game with no owner) is a **403**, a
  game already `closed` or `archived` a **409**, an unknown one a **404**,
  each `{"error"}`, and nothing is written.

Accounts: a **user** is a login account (the `auth` service). A **character** is
a `player` entity that a user plays. Permadeath kills the character, never the
user.

### New games
`POST /api/world/games` (a user JWT; a service principal is a **403**, no
token a **401**) makes a game from a **profile**, with new ids throughout
(not the fixed ids of the seeded games):

```json
{"profile": "arena", "options": {"dens": [{"prototype": "goblin", "count": 2}, {"prototype": "wild-dog", "count": 1}]}}
```

The caller is the game's `owner` ("Game status"). It answers **201** with
`Location: /api/world/resources/<game id>` and
`{"game": "game:…", "area": "area:…", "entity": "entity:…"}`, `entity` being the
caller's own in the area (the arena's player), or the one the game is about
(the dive's diver, the orbiter game's orbiter). An unknown profile, options that don't fit it, an
unknown key or a body that isn't JSON is a **400** `{"error"}`, and nothing is
written. `GET /api/world/games/profiles` lists the profiles and what their
options may be, so a client doesn't hard-code them:

```json
{"profiles": [{"name": "arena", "options": {
  "mobs": [{"prototype": "goblin", "name": "goblin", "faction": "goblin"},
           {"prototype": "wild-dog", "name": "wild dog", "faction": "beast"},
           {"prototype": "cave-spider", "name": "cave spider", "faction": "swarm"}, "…"],
  "maxDensPerMob": 4,
  "character": {"races": ["human"], "characterClasses": ["fighter"], "backgrounds": ["adventurer"],
                "defaultChoice": {"race": "human", "characterClass": "fighter", "background": "adventurer"},
                "maxNameLength": 32}}},
  {"name": "descent", "options": {"character": {"…": "as the arena's"}}},
  {"name": "dive", "options": {}},
  {"name": "orbiter", "options": {}}]}
```

**A descent** (#1508; `libs/world-seed` `DescentGame.make`) is the default game:
one player, permadeath. Depth 0 is generated as a dive's is, and the caller's
**character** ("Characters"), of the race, class and background
`options.character` names (absent: the default; an unknown one is a **400**), is
named by its optional `name` (absent: the caller's username) and is up on its stairs up, wearing its kit. It takes the stairs down with what it
carries, to areas made as it reaches them, until it dies, which closes the game
with its `result` ("Game status"). A `name` has at most `maxNameLength`
characters: letters of any script, digits, `'`, `.`, `_`, `-` and single spaces
between words, with at least one letter or digit; any other is a **400**. An
arena's `options.character` takes one too. Names aren't unique.

**A dive** (#504; `libs/world-seed` `DiveGame.make`) is a dive game of the
caller's own, made as the seeded one is but with new ids: depth 0 generated as
a crossing makes a level (its log begins with its `snapshot`), the diver on its
stairs up, played by the `diver` service, and the area's mobs ("What lives on a floor"), all idle since time 0, so the
queue takes them in id order (`actions.md`, "Turns"): with new ids any may be first.
Its `options` must be `{}`. world publishes a reload for the area, so the turn
feed hands the diver its first turn. The diver stops at its last depth
(`diver.max-depth`, 100): it posts nothing more, and the level stands still
until the owner abandons the game or the sweep closes it ("Game status").

**An orbiter game** (#576; `libs/world-seed` `OrbiterGame.make`) is a copy of
the test area of the caller's own, with new ids: the room, its walls, the
pillar, the orbiter (played by the `orbital` service, which takes its turns
from the turn feed and throws at the nearest pillar) and the three mice, all
idle since time 0 and taken in id order. Its `options` must be `{}`. Its log begins with a
`snapshot` whose `generation` is `{"profile": "orbiter"}`, and world publishes
a reload for the area as for a dive. The orbiter stops at game time 8 hours
(`orbital.max-time`, 28800 s): a turn that comes then or later gets no intent,
and the room stands still until the owner abandons the game or the sweep
closes it. The seeded test area's orbiter stops there too. Production seeds
no games (`world.seed.enabled: false`, #581): users make them all.

**The arena** (#449, #455; `libs/world-seed` `ArenaGame`) is one room of
hexagonal `cell`s, a regular 12-gon of circumradius 20 m (about 39 m across)
standing on a side in the square box from (0, 0) it fills, its middle at
the box's, area time 0. The cells are as wide as the biggest creature in the
arena's **creature set** needs (#1519: the prototypes of its dens, taken before the room is made). Spawned radii are varied
(`Draws.vary`, sd 5%), so the set plans for the largest prototype radius times 1.15 (three sd), and the cell side is
`cellSize` of that, never under 0.8 m, the side for small creatures (3.68 m with an ancient dragon's 1.2 m,
0.8 m with goblins only); every one is floor but
the ring on the outline's edge, whose walls are bedrock (`world-gen`'s `open`
generator; the hexagons' origin is drawn, `hexagons.origin.*`, as in a dive
level). `options.dens` lists at least one of the
`mobs`, each once, with a `count` of 1 to `maxDensPerMob`. Each den spawns
its prototype (cap 3, wait a gaussian of mean 15 s, sd 5 s, truncated to
`[5, 40)`) for `brawler`. Its spot is drawn uniformly in the square round the
circle two cells and 1.5 m inside the outline's inradius (`den[i].x`, `den[i].y`, every spot tried),
until it is in that circle and 4 m from every other den and from the
middle. The user who made it is in the
middle as their **character** ("Characters"), of the race, class and background `options.character` names
(`{"race", "characterClass", "background"}`; absent: the profile's `defaultChoice`; one that names none there is is a
**400**), wearing its kit, up from time 0, so time moves when they act (`actions.md`, "Turns"). Its id is drawn
after the dens' spots and its draws follow; the log's `generation.options.character` is the choice made. 1.5 m
east of them lies a **rack**: a stash of one of
each sample item to try on (short sword, buckler, leather cap, leather armour, cloak, leather boots, copper
ring, copper bracelet, amulet), each item's mass drawn about its prototype's (`Draws.vary`) after every
other draw of the arena, then its id, then the stash's ("Equipment", below). The game's `factions`
make each chosen faction hostile to the other chosen ones and none to
`player`, so the mobs fight each other and leave the player alone; one it strikes may strike back ("Factions"). The
game's `seed` is drawn as a dive game's is. The area's log begins with a
`snapshot` whose `generation` is `{"profile", "options", "room": {"shape":
"regular", "sides", "radius", "middle"}}` and whose `draws` are the dens' spots (`log.md`).

### Items and stashes
An **item** is a resource of its own, `resourceKind: "item"`, id
`item:<uuid>`. It has a `prototype` (an item class of `libs/codex`,
`ItemPrototypes`, a namespace apart from the entities'), a `name`, and
how much of it there is:

```json
{"resourceKind": "item", "id": "item:…", "version": 1, "children": [],
 "prototype": "pebble", "name": "pebble", "measure": "count", "count": 3.0, "mass": 90.0}
{"resourceKind": "item", "id": "item:…", "version": 2, "children": [],
 "prototype": "rubble", "name": "rubble", "measure": "mass", "mass": 60.0}
```

- **`measure`** says how the item is reckoned and whether it combines, and
  comes from its prototype:
  - `mass`: by weight, like rubble, dirt, guts or water. There is no
    `count`; `mass` is all of it. 123.45 g of rubble and 5 g more is one
    rubble of 128.45 g.
  - `count`: by number, like pebbles, arrows or consumables. `count` is a
    whole number of at least 1 (a JSON number), and `mass` is the total of
    them all (pebbles differ, so it isn't `count` × one pebble). 12 arrows
    and 5 more is one item of 17 arrows.
  - `unique`: one of a kind, like a weapon, armour or a trophy. There is no
    `count`; `mass` is its own. It never combines: a short sword and
    another short sword are two items.
- `mass` is grams and always present, above 0.
- **Items are classes**, as mobs are: `Item` → a category that fills
  defaults as it narrows → the item, whose prototype holds the numbers.
  The JSON stays flat; `prototype` picks the class.
  - `Item`: anything; it can be thrown. `pebble` and `rubble` are plain items.
  - `Equippable`: it has `slots` ("Equipment"). Its hooks answer questions
    and never change the wearer: the actions it lets the wearer take
    (`action-types.md`, "Start rules"), and what it adds to its protection
    and evasion. So nothing is undone when it comes off.
  - `Weapon` (a `weapon`, "Weapons"): `Blade` (swords, daggers, axes),
    `Hafted` (clubs, maces, hammers, flails, staves), `Polearm` (spears,
    polearms).
  - `Armour` (`armour`, "Armour"): by where it is worn, `Headgear`,
    `BodyArmour`, `Handwear`, `Legwear`, `Footwear`; the `cloak` and the
    `hide-barding` name their own slot.
  - `Shield` (`armour` and a `shield`): in the off hand. Every shield offers
    `bash` (`action-types.md`).
  - `Jewellery`: an amulet, a collar, a ring, a bracelet; worn for itself.
- **Like items combine.** Two items are alike when they have the same
  `prototype` and neither is `unique`. Combining adds their `mass`, and
  their `count` for a `count` item; the item that was there keeps its id,
  and the other is never made.
- **An item with anything of its own is `unique`.** When items get stats,
  notes or enhancements of their own (none do yet), an item that has any is
  `unique` whatever its prototype's `measure`: an enhanced arrow is split
  off its stack as one `unique` arrow, and never rejoins it.

An item on the floor is always in a **stash**, even when it's the only one;
no item is a child of an area. A stash is an entity: `entityKind: "fixed"`,
`prototype: "stash"`, a `position`, `radius` (the **stash radius**, derived below),
`overlap: true`, not damageable, no actions, and its items as `children`.
Its `mass` is the total `mass` of its items, kept current with its
`radius`; it isn't a physical object itself, so that is all the mass it
has (its items have it, and it adds none).
- A stash holds at most one `count` or `mass` item of each prototype, since
  like items combine, and any number of `unique` ones.
- **The stash radius comes from its contents:** `radius` (m) is the
  radius of a hemispherical pile of the total `mass` of its items at a bulk
  density of 1.6 t/m³ (1 600 000 g/m³: loose rock packed to about 60%),
  `cbrt(3 × mass / (2π × 1 600 000))`, clamped to [0.1, 1.0] (up to about
  3.35 kg is 0.10, 10 kg 0.144, 100 kg 0.310, 1 t 0.668; from about 3.35 t
  it is 1.0). It is recomputed whenever an item is added, removed or
  combined onto, in the same advance, with its `mass`, and logged as a
  changed `mass` and `radius` like any other change (`Stash.radiusFor`). A new stash starts at 0.1. An item
  that comes to rest within **twice the stash's current radius** of its
  position joins it (`settle`).
- **A stash goes away with its last item.** Whatever removes an item from a
  stash (`take`, a pick-up) destroys the stash in the same advance when
  none is left. There is no empty stash.
- Stashes don't move and don't merge with one another. How an item comes to
  rest in one is the `settle` effect (`action-types.md`).
- **Versions.** A stash whose items are added or removed is written, with
  one bump for all of it in the advance, like an area whose children change.
  A stash made in an advance together with its first item is at version 2:
  made, then given the item. Combining onto an item changes only that item.
- An item carries the `area_id` of its holder's area, so loading an area loads
  its entities and their items together. Its changes are in the area's
  batches and log like an entity's (`"type": "item"`), and it counts in the
  area's checksum (above).

A creature **carries** items too: they are its children, as a stash's are
(the creature is written with one bump when they change, like a stash; its
own `mass` stays its body's). Moving an item from one holder to another
(`take`, `drop`) removes it from the first and makes it anew in the second,
**with a new id**, or stacks it onto a like item there: an item's id is
not kept across holders. A creature that dies drops what it carried, each
item settling where it fell (`action-types.md`, `die`); one carrying items
can't take the stairs yet (#709).

### Equipment
A creature (a `mob`, `npc` or `player`) has a **`category`**: its body
plan, from its prototype, the same name as its sprite category
(`content/sprites`; a test checks they agree). Its category says which
**slots** it can wear items in, `libs/world-model`'s `categories.json`
(`Category`). The entity's **`slots`** key lists them, in the order below:
**derived**, written so a client can show them, and dropped on read like
`stepReach`; absent when there are none. A creature stored before
categories has neither key and wears nothing.

| slot | holds |
|---|---|
| `hand.main` | a weapon or tool |
| `hand.off` | a shield, a second weapon, a light |
| `head` | a helmet, a hood |
| `neck` | an amulet, a collar |
| `body` | body armour |
| `cloak` | a cloak or cape |
| `bracelet` | a bracelet |
| `ring` | a ring |
| `hands` | gloves, gauntlets |
| `legs` | leggings, chausses, greaves |
| `boots` | boots |
| `barding` | a four-legged animal's armour |

| category | slots |
|---|---|
| `humanoid`, `smallfolk`, `giant`, `titan`, `shambler`, `skeleton` | `hand.main`, `hand.off`, `head`, `neck`, `body`, `cloak`, `bracelet`, `ring`, `hands`, `legs`, `boots` |
| `demon` (wings and a tail: no armour, horns left bare), `spectre` (weapons and jewellery, no armour) | `hand.main`, `hand.off`, `neck`, `bracelet`, `ring` |
| `canine`, `ungulate` | `neck`, `barding` |
| `feline`, `bear`, `dragon`, `drake`, `fungus`, `eye` | `neck` |
| `ooze`, `rodent`, `insect`, `ant`, `beetle`, `centipede`, `arachnid`, `serpent`, `lizard`, `bird`, `bat` | none (they may still carry) |

An item that can be worn (an `Equippable`) has **`slots`** too, from its
class: the slots it fills when equipped, all at once (a great club fills
both hands). Only a `unique` item has them. **`equipped`** is `true` while the creature that
carries it wears or wields it, and absent otherwise. A creature equips an
item only into slots its category has, and wears at most one item in each
slot: equipping takes off what was there (`action-types.md`, `equip`).
Carrying and wearing are separate: any creature may carry any item; only an
item in its slots is worn. An item that leaves a creature is no longer
equipped.

```json
{"resourceKind": "item", "id": "item:…", "version": 2, "children": [],
 "prototype": "great-club", "name": "great club", "measure": "unique", "mass": 4512.3,
 "slots": ["hand.main", "hand.off"], "equipped": true}
```

Carried mass doesn't slow anyone (#710). Mobs come with some of the sample
items (`action-types.md`, "Kits").

### Skills
A creature's **`skills`** is a map from skill name to level, a float >= 0. A skill is in it only once **discovered**:
the first time its creature does the thing the skill is for, the skill appears at 0 and the log says so
(`discover-skill`, `action-types.md`). There is no map key for what it has not done, so a client lists exactly the
skills a creature has met. Skills rise only by spending `skillPoints` (+2 a character level, "Attributes and
factions"): the `train` action takes `{skill, points}`, the skill must be discovered and `points` at most the unspent
ones, and each point adds the creature's **aptitude** for the skill to its level (`aptitudes`, 1.0 for a skill not
listed and for a creature with none). It takes no game time, and a point spent can't be taken back. Aptitudes bias a character toward a role without
capping anything: 20 points at 1.5 reach level 30 (factor 2.47), at 1.0 level 20 (2.17), at 0.5 level 10 (1.75).

| skill | discovered by | what its factor multiplies |
|---|---|---|
| a weapon's `skill` (`swords`, `daggers`, `clubs`, `unarmed`, …) | striking with that weapon (a natural weapon or fists: `unarmed`) | accuracy and damage mean of the blow; divides the strike time |
| `throwing` | throwing something | accuracy (divides the scatter) and damage of a throw |
| `dodging` | being struck at, hit or miss | evasion |
| `armour` | being struck at while wearing body armour (an equipped `BodyArmour`) | eases encumbrance: the worn kilograms are divided by it |
| `shields` | being struck at while holding a shield (an equipped `Shield`), or bashing with one | the shield's evasion bonus; accuracy and damage of a bash, and divides its time |
| `toughness` | losing hp and living | max hp ("Toughness", below) |

Every skill acts through one factor, `1 + ln(1 + level / 9)` (`MeleeAttack.skillFactor`, `SKILL_K` 9): 1 at 0 (and
for a skill not discovered), 1.44 at 5, 1.74 at 10, with no cap. The factors are deterministic: skills add no draw to
a fight (`action-types.md`, `melee-attack`, `line-attack`, `strike`). A mob's species gives it a few skills at once
(unarmed, dodging, and the skill of the gear in its kit); a den varies each above 0 about its species' level
(`Draws.vary`, sd 5%, unlogged, one draw each in the order given, after the natural armour's and before `hpPerLevel`).

**Toughness** multiplies max hp by `1 + ln(1 + toughness / 9)` (`Progression.toughnessFactor`, `TOUGHNESS_K` 9):
1.44 at 5, 1.69 at 9, no cap. A creature's `maxHp` is always its untoughened hp (its race's or species', plus each
level's `hpPerLevel`) times that factor: a creature made with toughness (a species' or a background's) starts at it,
each `level-up` adds `hpPerLevel` times it, and raising toughness rescales `maxHp` (`action-types.md`, `raise-skill`).

**Max hp.** Whatever changes a `maxHp` in play treats `hp` the same way (`Growth.withMaxHp`):
- **Raised**, `hp` rises with it and stays the same share of it: at 6 of 10, a new max of 15 makes it 9.
- **Lowered**, `hp` stays as it is, unless it is above the new max, which it then falls to: at 6 of 10, a new max of
  8 leaves 6, and one of 5 leaves 5.

```json
"skillPoints": 1, "skills": {"swords": 3.0, "dodging": 1.0}
```

### Weapons
A blow is struck with a **weapon**, a flat object
`{skill, damage, damageTypes, accuracy, reach, strikeTime}`, every number above 0:

| key | meaning |
|---|---|
| `skill` | the weapon type, the skill its blows use (#1486): `daggers`, `swords`, `clubs`, `maces`, `hammers`, `axes`, `spears`, `polearms`, `staves`, `flails`, `unarmed`, and `shields` for a bash (the item classes and the species' `skills` use exactly these) |
| `damage` | hp before the wielder's strength: the blow's mean is `damage × (1 + ln(1 + strength / 4))` |
| `damageTypes` | `{slashing, piercing, bludgeoning}`, each ≥ 0, summing to 1: how the damage splits; armour mitigates each part by its type ("Armour") |
| `accuracy` | a factor of the hit odds, about 1 (`action-types.md`, `melee-attack`) |
| `reach` | metres, how far the blow reaches edge to edge (`strike`) |
| `strikeTime` | seconds the blow takes; a wielded item's mass slows it (`strike`) |

- A **`Weapon`** item has a `weapon`, from its class (the short sword, the
  dagger and the great club do, the buckler doesn't). When a
  creature is made with one (`action-types.md`, "Kits"; the arena's rack) its
  `damage`, `accuracy`, `reach` and `strikeTime` are drawn around the
  prototype's (`Draws.vary`, sd 5%, unlogged), so no two swords are alike.
  A thrown item's `damageTypes` are its weapon's, bludgeoning for an item
  that is no weapon (`throw`).
- A **creature** has an optional **`naturalWeapon`**, its `skill` `unarmed`: fists
  (bludgeoning), a bite (piercing), claws (slashing), a slam. Every mob
  species has one; its prototype gives it and each mob's is varied when it is
  made (`spawn`, or with its level), as its attributes are. A creature
  with none strikes with a default fist (`strike`).
- A creature's **`wielding`** is `{weapon, mass}`: the `weapon` of the item
  it has equipped in its main hand and that item's `mass` (grams); absent
  when it wields none. It is **derived** like `wearing`: the engine keeps it in step
  with the creature's items. The blow is struck with `wielding.weapon`, else
  `naturalWeapon`, else the default fist.

```json
"naturalWeapon": {"skill": "unarmed", "damage": 1.5,
  "damageTypes": {"slashing": 0.0, "piercing": 0.0, "bludgeoning": 1.0},
  "accuracy": 1.0, "reach": 0.25, "strikeTime": 1.0},
"wielding": {"weapon": {"skill": "swords", "damage": 2.0,
  "damageTypes": {"slashing": 0.7, "piercing": 0.3, "bludgeoning": 0.0},
  "accuracy": 1.0, "reach": 0.6, "strikeTime": 1.0}, "mass": 1100.0}
```

### Armour
Armour is a **protection** per damage type, a flat object
`{slashing, piercing, bludgeoning}`, each ≥ 0 (0 is none, 10 halves a blow's damage of that type, 100 removes about
74%; `action-types.md`, `damage`).

- An **`Armour`** or **`Shield`** item has **`armour`**, `{protection, coverage}`, from its class: `protection` is the
  piece's protection and `coverage` (0 to 1) the share of the body it covers. A body piece is about 0.6, a cap or
  boots 0.1, a shield 0.15, a cloak 0.3. Leather and padding are better against bludgeoning, mail against slashing,
  scale and brigandine against piercing, plate against everything and heavy (about 22 kg). Like a weapon, its `protection` is drawn around the prototype's when the item is made
  (`Draws.vary`, sd 5%, unlogged, one draw for each type above 0; `coverage` doesn't vary).
- A **`Shield`** item has a **`shield`**, `{evasion}`, from its class, not varied (the buckler has 0.3):
  while it is equipped its holder's evasion is multiplied by `1 + evasion × (1 + ln(1 + shields / 9))`, `shields`
  being the holder's skill ("Skills"): 1.3 for the buckler with no skill, 1.5 at 5, 1.63 at 10 (`action-types.md`,
  `melee-attack`).
- A **creature** has an optional **`naturalProtection`**, a protection: hide, scales, chitin, fur, bone. Most small
  animals have 0 to 1, a skeleton resists piercing. It is given by the species and varied when the mob is
  made (`spawn`, or with its level) like its `naturalWeapon`.
- A creature's **`wornProtection`** is **derived** like `wielding`: the engine keeps it in step with the creature's items
  as the sum, type by type, of `protection × coverage` over its equipped `Armour` and `Shield` items; absent when it
  wears none.
- Its **armour** against a type is `naturalProtection + wornProtection` of that type (`Creature.protection()`); an entity
  that is no creature has none.

```json
"naturalProtection": {"slashing": 2.0, "piercing": 1.5, "bludgeoning": 1.5},
"wornProtection": {"slashing": 1.8, "piercing": 1.2, "bludgeoning": 2.4}
```

### Quality
A weapon, armour or shield may be made well or badly: its **`quality`**, `crude`, `fine` or `masterwork`, is a key of
the item, absent for the **common** quality. The item keeps its plain `prototype`, and is made with these factors
applied to its class's values, so no draw is spent on them (a kit names the quality it gives: `action-types.md`,
"Kits"). Its `name` has the word in front (`fine longsword`).

```json
{"resourceKind": "item", "id": "item:…", "version": 1, "children": [],
 "prototype": "longsword", "name": "fine longsword", "quality": "fine", "measure": "unique", "mass": 1330.0, …}
```

| quality | weapon `damage` | weapon `accuracy`, shield `evasion` | armour `protection` | `mass` |
|---|---|---|---|---|
| `crude` | ×0.85 | ×0.9 | ×0.8 | ×1.15 |
| common | 1 | 1 | 1 | 1 |
| `fine` | ×1.1 | ×1.05 | ×1.15 | ×0.95 |
| `masterwork` | ×1.25 | ×1.1 | ×1.3 | ×0.9 |

Reach, strike time, damage types, coverage and slots are the design and stay. The unlogged variation of a made item
(`Draws.vary`) applies on top. Only a weapon, armour or shield has a quality, and a quality item is drawn as its
plain prototype, except that its wearer's appearance marks the quality ("Appearance"). Creatures have tiers instead, as prototypes of their own (`goblin`, `goblin-warrior`, `goblin-chief`).

### Appearance
Every entity whose prototype is drawn as a sprite has an **`appearance`**:
what a client draws it as. Like `slots` it is **derived**, written on the
entity and dropped on read, never stored; absent when the prototype has none.
A corpse (any stage) has the appearance of the creature it was (`of`).

```json
"appearance": {"category": "humanoid",
  "colours": {"skin": "#7f9a4a", "hair": "#2e2a1a", "eyes": "#d9b13a", "primary": "#5f4b32",
              "secondary": "#b0532e", "limbs": "#4c3c28", "outline": "#1e1a10"},
  "overlays": [], "equipment": []}
```
An `equipment` entry of a piece made well or badly carries its `quality`:
`{"overlay": "short-sword", "colours": {…}, "quality": "fine"}`; the key is absent for the common quality.

- `category`: a sprite category of `content/sprites` (for a creature, its
  body category). `colours`: one `#rrggbb` per paint slot of the category.
  `overlays`: what the prototype always wears (the diver's lantern, the
  stairs' chevrons). `equipment`: what it wears that is drawn, in slot
  order, each `{"overlay": "dagger", "colours": {"body": …, "accent": …,
  "detail": …}}`: an overlay hung on an anchor of its frames (a weapon in
  `hand.main`, a cap on `head`, a cloak on `back`; gloves on both hands, leggings
  on both legs, boots on both feet), in the item's own colours and the wearer's `outline`.
  An item that isn't of the common quality (docs/resources.md, "Quality") adds its
  `quality` word, and the client draws that quality's mark on the overlay (once, on
  the first anchor it hangs on): a rusty blot for `crude`, a silver stud for `fine`,
  a golden one for `masterwork`.
- **What it wears.** A creature stores **`wearing`**, its equipped items in
  slot order, each its prototype with its quality's word in front when it has
  one (`longsword`, `fine-longsword`; absent when none); the engine keeps it in
  step whenever an item it holds is made, changed or taken (so are `wielding`, "Weapons", and `wornProtection`, "Armour"). Its appearance
  is its prototype's dressed in them: each item's look, in `appearances.json`
  `equipment` (`{overlay, colours, recolour}`), adds its overlay, and
  `recolour` paints over the wearer's slots it has (leather armour turns a
  humanoid's `primary` and `secondary` to leather; a kobold, with no such
  slots, shows only the armour's overlay). An item with no look is not drawn.
- **Colours never vary**: every goblin looks the same, until it wears something.
- A **mob class** gives its own. The mobs are classes in `libs/codex`
  (`…model.mob`): `Mob` → **category** (`Humanoid`, `Canine`: the sprite and
  body category) → **faction** (`Goblinkin`, an interface, since a faction
  spans categories: the goblin is `Humanoid`, the kobold `Smallfolk`) → the
  **mob** (`Goblin`: its game values, its colours, and the intelligence
  service that plays it, which is its prototype's `controller` and so every
  mob made from it: `brawler`, `predator`, `grazer` or `microbe`, #1514). A mob microbe plays may
  also drift toward its prey (`Species.drifts()`: oozes, fungi, the zombie). One predator plays may hunt in a pack
  (`Species.packs()`: canines, lions) and flees below a share of its max hp (`Species.fleesBelow()`).
  Each category has one mob so far, so the mob class holds every colour.
- Every other prototype's is in `libs/codex`'s `appearances.json`.
- `content/sprites` checks both against its categories. The client draws
  only from `appearance`; it no longer keeps colours of its own.

## What a player sees
An area with a user's living character in it, or on its way there, is served
as that character's **view** of it (#1554), to everyone: the player and
spectators alike, whoever's token it is. All reads (the resource API, the log)
and the area's change batches are of the view, so they agree with each other,
and nothing outside it can be read. Every other area is served whole, as are the areas
a user watches services play in. Until areas have several players
there is one character per area, so one view.

- **In sight** is what the character perceives, by the line of sight mobs have
  (`actions.md`, "Line of sight"), as far as its `vision` (10 m without one). It is in the view as it is now. The character itself always is.
- **Remembered** is what it has seen and doesn't see now: cells, walls, creatures, stashes and
  the items they hold, each as it was last seen, whatever has become of it.
  The cell or entity then has `"remembered": true` among its keys (an item has not: its holder does). A client
  draws it dimmed and offers no action on it.
- **A place seen again** shows what is there now: one that was remembered there
  and is gone leaves the view. So a creature seen stepping round a corner is
  not remembered: the place where it was last seen is in sight, and empty.
- **The area itself** is always in its view. Its `children` are those in the view, and
  `activeEntity` and `pending` name only those in sight: while it is the turn
  of one out of sight there is no `activeEntity`.
- **Versions** are the view's own: +1 for each change of what is shown, going out of
  sight and coming back included, so they tell nothing of what goes on unseen. The
  character's are its true ones, as it is always in sight, so they serve as an intent's `ifVersion`.
- **Changes.** Something first seen is `created`, though it may be old;
  something found gone is `deleted`; going out of sight sets `remembered`, coming back unsets it.
- **Death.** When the character dies the game's areas are served whole, and each
  that wasn't is published as a reload. An abandoned game whose character lives stays as it was seen.
- **Levels it left** stay as it last saw them.

The views are kept in `seen_resource`, written in the transaction of the advance
(`libs/world-engine`, `Fog`; `libs/world-db`, `SeenAreas`).

## Versions
- Every resource has an integer `version`, incremented by one on every change,
  in the same transaction as the write
  (`UPDATE … SET version = version + 1 RETURNING version`; the row lock keeps
  the sequence gapless).
- A resource's version covers its own state **and its list of children**:
  adding or removing a child bumps the parent; a child's state change bumps
  only the child.
- An entity that crosses to another area (`traverse`, docs/actions.md) keeps
  its id, so it keeps its sequence: its first version in the new area is the
  last version it had in the old one, plus one (two for one that carries items,
  which are added to it after). The items it carries keep theirs the same way
  (`equipped` too). A resource's version never goes
  down and never repeats, whatever its parent.
- There is **no hash**. Clients never hash or canonicalise resource JSON. The
  version checksum below is arithmetic on ids and versions, never on state.
- A client compares a change's version with its cached one:
  - cached + 1: apply the delta;
  - higher: it missed something, so it `GET`s the resource again;
  - equal or lower: ignore it (duplicate).
- Two checks catch what the version rule can't see: a whole missed batch, and
  a missed *last* update that no later change would reveal (#186):
  1. **The logSeq chain.** Every batch carries the area's `logSeq` before the
     advance (`fromLogSeq`) and after it (`logSeq`). A client whose last
     `logSeq` for the area isn't the batch's `fromLogSeq` missed a batch, and
     resyncs (below).
  2. **The version checksum.** On subscribe and about every 30 s the server
     sends a `checksum` of the area and everything in it, with the area's
     `logSeq`. The client computes the same sum over what it holds, and
     resyncs on a mismatch.
- **The checksum** of a set of resources is the sum, modulo 2³², of
  `low32(id) × version` over each resource in the set. `low32(id)` is the
  id's last 8 hex digits read as an unsigned 32-bit number (the low bits of
  its UUID). It's sent as 8 lowercase hex digits. Order doesn't matter, so
  neither side sorts. The set is the area, its entities and their items, but
  not the game.
  - It's 32-bit arithmetic on both sides. In TypeScript, use
    `(sum + Math.imul(parseInt(id.slice(-8), 16), version)) >>> 0`, with no
    BigInt. In Java, `int` arithmetic wraps the same way; print it unsigned.
  - Multiplying ties each version to its id: a missed update, creation or
    delete, and two resources with their versions swapped, all change the
    sum except by a 1-in-2³² coincidence.
- **Resync:** `GET {prefix}/{area}/versions` (below), then `GET` every resource
  whose version differs from the cached one, `GET` the ones it lacks, and drop
  the ones the map doesn't list.
- REST `GET` returns the resource with its `version` and uses it as the `ETag`
  (`"<version>"`); `If-None-Match` (also `W/`) gets a 304.

## Generic resource API
Three read-only operations, defined in `libs/resource-model` so any service can
serve them. `world` is the only implementation for now, under
`/api/world/resources`. A JWT is required.
1. **List by filter:** `GET {prefix}?type=game&<stateKey>=<value>…`, paged.
   `type` is required; any other query parameter is an equality filter on a
   top-level key of the resource's own JSON. At most 16 filters per request
   (each `has` counts too); more is a 400.
   `has=<key>` (reserved, repeatable) is a presence filter: it matches resources
   whose own JSON has `<key>` as a top-level key with a non-null value, e.g.
   `GET {prefix}?type=area&game=game:7f3c…&has=activeEntity` for the areas where
   someone is active. It combines with the equality filters, `game` and paging;
   an empty `<key>` is a 400.
   `game=<game id>` (reserved, not a filter) limits the list to one game: the
   game itself, its areas (`type=area`) or their entities (`type=entity`).
   It combines with the filters and paging, e.g.
   `GET {prefix}?type=entity&entityKind=player&game=game:7f3c…`. A `game` that
   is not a well-formed game id is a 400; an unknown game is an empty page.
   `child=<id>` (reserved, not a filter) matches only the resource that holds
   `<id>` among its children, so at most one. A resource's JSON has no parent
   key, so this is how a client finds where an entity is: list the game's
   entities, then `GET {prefix}?type=area&game=game:7f3c…&child=entity:…`. A
   `child` that is not a well-formed id is a 400; an unknown one is an empty
   page.
2. **List children:** `GET {prefix}/{id}/children?type=area`, paged. This is
   how a client loads an area's entities, after a `GET` of the area.
3. **Get one:** `GET {prefix}/{id}`.
4. **Versions:** `GET {prefix}/{id}/versions` gives the versions of the
   resource and everything under it, with their checksum (see "Versions"):
   `{"id":"area:…","versions":{"<id>":<version>,…},"checksum":"<8 hex>","logSeq":<seq>}`.
   It isn't paged (about 60 bytes per resource). `logSeq` is the area's, read
   in the same transaction: 0 for an area whose log is still empty, and left
   out for a resource in no area (a game).
   A client uses it to resync; `subscriptions` uses it to start an area's
   version map.
   A client that finds many ids differing loads them with the paged
   children listing (2) rather than one `GET` each.
5. **Get several:** `GET {prefix}/by-id?id=<id>&id=<id>…`, 1 to 50 ids (else a
   400): `{"items":[…]}`, each as "Get one" returns it, in no particular order. Ids that don't
   exist are left out. For the resources one batch creates: a step can bring
   dozens of cells into sight.

Pages: `page` (default 0) and `size` (default 50, max 200); the body is
`{"items":[…],"page":0,"size":50,"total":N}`.

In a page (1 and 2), a **game or an area has `childCounts` in place of
`children`**: how many children it has of each `resourceKind`, a kind with
none left out, e.g. `"childCounts":{"cell":1400,"entity":33}` (an empty area:
`{}`). An area has about a thousand cells, so the ids would be most of a page.
Its `children` come with a `GET` of it (3), and the children themselves from
the children listing (2). Entities, cells and items in a page have their
`children` as always. `childCounts` is never written: it isn't part of the
resource's state, its version or a change.

## Change notifications over Postgres `LISTEN/NOTIFY`
- A service publishes in the **same transaction** as the write, so Postgres
  delivers the notification only if the transaction commits.
- **Channels.** An area's batches go on its own channel, `area_<32 hex>`
  (the hex digits of the UUID in `area:<uuid>`; for any other id, the first
  32 hex digits of its SHA-256), so a subscriber `LISTEN`s only to the areas
  it serves and `UNLISTEN`s when it stops (#378). Turn notices (below) go on
  one channel, `resource_turns`, that every subscriber `LISTEN`s to.
- **One notification per area per advance**, carrying a batch:
  `{"area","changes":[<change>…],"fromLogSeq","logSeq","traceparent"}`.
  Changes are **deltas** (#186): a batch carries what changed, never a whole
  resource. Loading a resource is always a `GET`.
- **`logSeq`** is the highest `seq` of the area's log after this advance
  (`log.md`), and **`fromLogSeq`** is the one before it, so a batch's
  `fromLogSeq` is the previous batch's `logSeq` (the logSeq chain, under
  "Versions"). They also tell a subscriber which log entries it can read; the
  entries themselves are not in the notification. Every advance writes at
  least one entry, so `logSeq` > `fromLogSeq`. An area's first batch has
  `fromLogSeq` 0.
- **A `<change>`** is one of these, always with `resourceKind` and `id`:
  - **Update** of a resource the subscriber holds at `version` − 1:
    `{"resourceKind","id","version","set":{…},"unset":[…],"childrenAdded":[…],"childrenRemoved":[…]}`.
    `set` holds each top-level key whose value changed, with its whole new
    value (a changed `position` is sent whole, never a nested patch); `unset`
    lists keys that are gone; `childrenAdded` and `childrenRemoved` are child
    ids. Each of the four is left out when empty, except that an update
    with nothing in it carries `"set":{}`, so it never reads as a stub.
    A `null` value counts as absent: a key that becomes null is in `unset`.
    `version` is never in `set`. A subscriber that holds `version` − 1 applies it; one that holds
    less `GET`s the resource; one that holds `version` or more ignores it.
  - **Created:** `{"resourceKind","id","version","created":true}`. Its
    parent's update in the same batch lists it in `childrenAdded`. A
    subscriber that wants it `GET`s it. A smoke bomb that makes forty clouds
    is forty `created` changes and forty `GET`s, which is accepted for now.
  - **Deleted:** `{"resourceKind","id","deleted":true}`, with no version. A
    subscriber drops it. Its parent's update in the same batch lists it in
    `childrenRemoved`.
  - **Stub:** `{"resourceKind","id","version"}`, an update too big for one
    notification. The subscriber `GET`s it.
  - A resource created and destroyed within one advance is never stored and never
    notified; it exists only in the area log.
  - An entity that crosses to another area (`traverse`) is `deleted` from the
    old area's batch and `created` in the new area's.
- **Reload:** `{"area","reload":true,"logSeq","traceparent"}`, with no
  changes, tells subscribers to load the area afresh: `GET` the area, then
  page through its children (and their items). It's sent for the area an entity
  arrives in by stairs (a crossing, `actions.md`): on a first crossing every
  resource in it is new, and on a return the traveller's placeholder is
  written outside an advance. The arrival's warm-up publishes no batch of
  its own; the reload's `logSeq` is the head after it. A publisher may also send it in place of any batch
  too big to be worth splitting. A reload resets the chain: the subscriber's
  last `logSeq` becomes the reload's.
- NOTIFY allows 8KB (the library splits at 7900 UTF-8 bytes). A bigger batch is
  sent as several notifications, each with the batch's `fromLogSeq` and
  `logSeq` and with `"part":<n>,"parts":<total>` (1-based; left out when the
  batch fits in one). A subscriber moves its last `logSeq` on after the last
  part.
- `traceparent` is the W3C trace context of the writing transaction (absent if
  none). Subscribers continue the trace from this field.
- **Turn notices.** With a batch that changes who is up, the publisher also
  sends a small notice on `resource_turns`, so a subscriber can learn whose
  turn it is in an area it doesn't listen to (the turn feed, `websocket.md`):
  `{"area","controller":{…},"traceparent"}` when the batch's update of the
  area sets an `activeEntity` (the notice carries its `controller`), or
  `{"area","read":true,"traceparent"}` when who is up can't be told from the
  batch (a reload, or the area's update was sent as a stub): read the area.
  A batch that leaves `activeEntity` alone sends none.
- The `subscriptions` service holds the client WebSockets and `LISTEN`s. Clients
  subscribe to an **area** (the area and everything in it), never to single
  entities. See [`websocket.md`](websocket.md).
- NOTIFY isn't durable, and that's accepted: a lost notification is caught by
  the logSeq chain or the checksum (under "Versions").
- Services publish and subscribe **only through the interface in
  `libs/resource-model`**, never by calling `pg_notify` or `LISTEN` themselves.

## Advances and ownership
- Changes in an area are applied by **advances** (`actions.md`, "Game
  time"). An advance runs when a controller's intent arrives; there is no
  scheduled loop. An advance is one transaction: all its changes commit
  together and are published as one batch. Clients never see half an
  advance. (Older docs and code call this a *tick*.)
- Advances of one area run one at a time: each takes the area log's head row
  `FOR UPDATE` first (`log.md`).
- **The area is the unit of ownership.** One `world` instance owns an area at a
  time and applies its actions one at a time: deterministic order, no locking
  inside an area. *Not built yet:* spreading areas across instances (a lease
  row in Postgres) and unloading an area when its last subscriber leaves.

## Game time, actions and effects
A resource changes only through **actions**, which take game time, and the
**effects** they set off. Each area has its own game time, which passes only
when a controlled resource acts. Contract:
[`actions.md`](actions.md). Every change is recorded in the area log:
[`log.md`](log.md).

## The test area (live since 2026-11-11)
One game with one area: a room 10 m by 8 m inside, enclosed by four granite walls, with a `fixed` pillar and an `npc`
orbiter that circles it and throws pebbles at it. The orbiter has a
`controller` (`{"kind":"service","principal":"orbital"}`) and no behaviour.
The `orbital` service plays it: when subscriptions tells it the orbiter is the active entity
(a `turn` frame, `websocket.md`), it waits about 1 s of wall time, reads the
state, chooses among the orbiter's `actions` `step` (to the next point on a
circle of radius 3.0 around the pillar), `wait` (duration 1.0) or `throw`
(at the pillar's position, spread 0.2, recovery 2.0), and posts that as an
intent. The orbiter's `actions` are `step`, `wait` and `throw`, at speed
0.5 m/s; it has `radius` 0.3 and is not damageable. With orbital stopped, the
area stands still.
The pillar has `radius` 0.5 and is not damageable, so it has no `hp`: a
pebble's `damage` on it is skipped, with no draw. A pebble flies at speed 6.0,
carries gaussian damage (mean 2.0, sd 0.5, truncated to [0.5, 4.0)), and when it
lands breaks with p 0.5 into `rubble` of its own mass, or else stays a
`pebble`. Either way it comes to rest as an item in a stash (`settle`), and
nothing decays.
Fixed ids: game `game:00000000-0000-4000-8000-000000000001`, area `…0002`,
pillar `entity:…0003`, orbiter `entity:…0004`. Details in
[`libs/world-seed/AGENTS.md`](../libs/world-seed/AGENTS.md).

The orbiter is played by `services/orbital`; the area stands still whenever
orbital is down.
