# Action types: behaviours, effects and the catalogue

Owned by the root agent. Read this if your module implements or runs the rules
(`libs/world-model`, `libs/world-engine`). Game time, events, controllers and
intents (how state changes and who decides) are in
[`actions.md`](actions.md); the shape of resources is in
[`resources.md`](resources.md); the record of what happened is in
[`log.md`](log.md); reasons are in [`decisions.md`](decisions.md).

## Catalogue

### Behaviours
A behaviour picks the next action each time one is needed (at the end of the
previous action, or when the resource is idle).

| kind | shape | what it picks |
|---|---|---|
| `repeat` | `{"kind":"repeat","actionSpec":{"type","params"}}` | the same action every time: a sentry that waits forever, a torch that flickers. No draw |
| `random` | `{"kind":"random","choices":[{"weight":1.0,"actionSpec":{"type","params"}}, …]}` | one of the choices, with probability `weight / sum of weights` |

These are the only two kinds. Anything smarter (looking at the area, aiming,
choosing where to go) is a controller's job, not a behaviour's
(`actions.md`, "Controllers"). A new kind is one more implementation of the behaviour
interface (`libs/world-model`), not a branch in the engine.

- Weights are positive, finite floats; there is at least one choice. Every
  choice's action type must be in the resource's `actions`. A behaviour that
  breaks these rules starts nothing.
- **A random pick is a categorical draw** from the area's seeded source, and
  is not logged (root `AGENTS.md`, "Randomness"): `u` is uniform in `[0, 1)`;
  the pick is the first choice whose cumulative weight divided by the sum is
  greater than `u`.
- Each start in a chain draws again. When an advance runs several chained
  actions, only the last one is in the written state (one write per resource
  per advance);
  every action is in the area log ([`log.md`](log.md)).
- For now `world` draws from one generator of its own. Seeding, the other
  distributions and the shared format of a draw record belong to the
  randomness library that is still to be built (`AGENTS.md`, "Randomness").

### Effects
An **effect** is one instant step that changes resources: it can change any
resource in the area, create or destroy one, draw random numbers, start an
action on a resource, and trigger further effects. Effects are what actions
set off when they start or end; an action's change to its own resource stays
on the action itself.

- An effect and everything it triggers happen at the game time of the event
  that set it off, in the same advance, depth first, in the order listed for
  the type, before the next event runs (`actions.md`, "Order at the same game time"). An action started by an effect has its own duration; its end is an
  event like any other and may be due in the same advance.
- Every effect is one entry in the area log, with what caused it
  ([`log.md`](log.md)).
- **Acting upon.** An effect interrupts the action in progress of every
  resource it acts upon, as a target or by changing it, except the resource
  whose own action set it off, a resource it creates, and a resource in the
  recovery of a `start` action (it is logged on the effect's entry as
  `actedUpon`, `interrupted: false`) (`actions.md`,
  "Interruption"). An effect that starts an action on a busy resource
  interrupts that one first. So a `damage`, a push or any later effect needs
  no rule of its own for this.
- **Creating** a resource gives it a type-prefixed id drawn from the area's
  random generator (not logged as a draw) and adds it to its parent's
  children. **Destroying** a resource removes it; an action it had in progress
  is cancelled and never ends.
- A chain of effects that doesn't stop is a bug in the rules: an advance that
  processes more than 100,000 events and effects fails and rolls back.

The `draws` column says what each effect draws from the seeded source, in
order (a game replays from its seed). Only `damage`'s `damage` draw and
`melee-attack`'s `hit` (under "Combat") go in the entry's `draws`; every other
draw is taken unlogged (`decisions.md`, 2026-12-06).

### Effect types
| type | params | draws | what it does |
|---|---|---|---|
| `create` | `parent`, `entity`, `actionSpec` (optional), `items` (optional, typed items without ids) | | Creates `entity` (a typed entity, with its `id` minted by the engine), then each of `items` in order as its children (`resources.md`, "Equipment"; a spawned mob's gear). If `actionSpec` is given, starts that action on it. |
| `bleed` | `target`, `from` (`{x, y}`), `fraction` (of its hp it lost, 0.0 to 1.0) | `threshold`: gaussian, mean 0.25, sd 0.1, not truncated; on a splatter also `direction` (gaussian about the line from `from` through the target, sd 0.4 rad, or uniform in `[-π, π)` when `from` is the target's position), `distance` (gaussian, mean 2.0 × gap, sd 25% of the mean, truncated to `[0, 2 × mean)`), `radius` (`Draws.vary` about the target's `radius` × (0.3 + 1.0 × gap)) and the blood's first `wait` ("Ageing") | Blood from a wound (#543). It splatters when `fraction` is higher than `threshold`; the **gap**, `fraction − threshold`, is how much blood: the further and the bigger. A ray from the target's edge along `direction` stops at the first obstacle other than the target (as `line-attack`'s). Within `distance`, the blood lands there, `on` it when it is a wall (prototype `wall`), else on the floor at that point; otherwise on the floor `distance` from the edge. It is a `blood` stain (`resources.md`, "Stains") of the target's `bloodColor`, with the drawn `direction`, and starts its `age`. `result`: `{"threshold"}` with no splatter, else `{"threshold", "gap", "blood": <id>, "on": <wall id or null>, "at", "lasts"}`. A target that is gone (`{"skipped": "gone"}`) or has no `bloodColor` (`"no blood"`) is skipped. Its log tag is an `event`. |
| `break` | `at` (`{x, y}`), `mass` (g), `p`, `item`, `debris` | `break`: bernoulli, `p` | A projectile that landed at `at` becomes an item (`resources.md`, "Items and stashes"): it triggers `settle` at `at` of one item: if true the `debris` item (`{"prototype": name}`, a `mass` item such as `rubble`) of `mass`; if false the `item` (`{"prototype": name}`, such as `pebble`), `count` 1 and `mass` for a `count` item. |
| `settle` | `at` (`{x, y}`), `item` (a typed item without an id) | | Puts `item` to rest at `at`. The stash it joins is the nearest whose position is within twice its current `radius` (docs/resources.md, "Items and stashes") of `at`, ties by id; with none, it makes a new stash at `at` itself (a `created` change on its entry, as `create` would log). Then, if the stash holds an item like it (the same `prototype`, neither `unique`), it triggers `stack` of `item` onto that one; else `create-item` of `item` in the stash. `result`: `{"stash", "newStash": bool}`. |
| `create-item` | `parent` (a stash, or a creature that carries it), `item` | | Creates `item` (its `id` minted by the engine) as a child of `parent`; the entry also has a `changed` change of `parent`, which is written for it (`resources.md`, "Items and stashes"). `result`: `{"item"}`. |
| `stack` | `target` (an item), `item` | | Adds `item`'s `mass`, and its `count` for a `count` item, to `target` (an item like it: the same `prototype`, neither `unique`). `result`: `{"countBefore", "countAfter", "massBefore", "massAfter"}`, the counts `null` for a `mass` item. |
| `destroy` | `target` | | Destroys the target. |
| `die` | `target` | `wait`: gaussian, the `corpse` stage's `after` (see "Ageing"), only when a corpse is left | The target is dead. First what it carries is dropped: each of its items, in order, leaves it and is set off to `settle`, unequipped, at its position (the `settle` entries follow this one). Then it is destroyed (an action in progress cancelled), and if it is a creature with a `body` (`resources.md`, "Bodies") it leaves a `corpse` (`resources.md`, "Corpses") at its position, with its `radius` and `mass`, `of` its prototype and its body's `bones`, named "<its name> corpse", and starts the corpse's `age` with the drawn wait. The creature whose action killed it, if it is another and still there, counts one more `kills`, and the engine reports the death to world, which closes a game whose last character it was (`resources.md`, "Game status"). If the target has attributes it also triggers `experience` (`dead` its id, `side` its `Factions.side`, `level` its character level) after it is gone. Its log tag is a `death` (`log.md`, "Messages"). `result`: `{"corpse": <id or null>, "lasts": <the wait, or null>}`. A target that is gone is skipped (`{"skipped": "gone"}`). |
| `next-stage` | `target` | `wait`: gaussian, the new stage's `after`, only when the new stage ages too | Moves something that ages on to its next stage (see "Ageing"): it becomes the stage's `into` prototype, keeping its id, position and keys (a corpse is renamed: "rotten goblin corpse", "goblin bones"), and if that stage ages too, starts its `age` with the drawn wait. A rotten corpse without `bones` is destroyed instead of becoming `bones`. `result`: `{"from", "into": <prototype, or null when destroyed>, "lasts": <the wait, or null>}`. A target that is gone, doesn't age, or is at a stage that lasts is skipped (`{"skipped": "gone" \| "doesn't age" \| "lasts"}`). |
| `depart` | `entity`, `stairs` | | Removes `entity` and the items it carries from the area and reports them as a departure by `stairs` (docs/actions.md, "Crossing areas"). If the stairs' `to` is null, `to` and `toArea` are set here to the ids the paired stairs and the new area are made with (two ids drawn from the area's generator, not logged as draws). `result`: `{"toStairs", "toArea", "made"}`: the stairs and area the entity arrives at, always set, and whether the area is made for this crossing (a first visit). |
| `fill` | `cell` | | Turns a `floor` cell into a solid one (`wall`, or `rock` if no floor touches it) through `CellMesh.close`: every cell the mesh changes (the cell, neighbours that become walls, walls left touching no floor that become `rock`, and the `clearance` and `width` that moved) is a `changed` change of type `cell`. A cell that became a `wall` gets a `wall` entity naming it, in the level's material (the first wall's, by id; `granite` when the level has none); a wall that became `rock` loses its entity (`destroyed`). `result`: `{"cell", "kindBefore", "kindAfter", "changed", "wallsCreated", "wallsDestroyed"}`. A cell that is gone or not `floor` is skipped (`result`: `{"skipped": reason}`). |
| `dig` | `cell` | | The reverse, through `CellMesh.open`: turns a `wall` cell into `floor`, destroys its wall entity, and makes `rock` neighbours that now touch floor walls (with entities). Same `result`; a cell that is not a `wall` is skipped. |
| `appear` | `placeholder` | | Replaces the placeholder by the entity it holds, at the placeholder's position, with the entity's own id, and gives it the items the placeholder holds, with theirs. `result`: `{"entity", "at"}`. |
| `take` | `item`, `by` (an entity) | | `item` leaves the stash it lies in (a stash left empty is destroyed with it, `resources.md`), then `stack`s onto an item like it that `by` carries, else is `create-item`d in `by`: a new id in its new holder. `result`: `{"from": <the stash>}`. An item or a taker that is gone (someone took it first) is skipped (`{"skipped": "gone"}`). |
| `drop` | `item` | | `item` leaves the creature that carries it and triggers `settle` of it, unequipped, at the creature's position: a new id in a stash, or stacked. `result`: `{"from": <the creature>}`. An item that is gone is skipped. |
| `equip` | `item` | | The creature that carries `item` wears or wields it: `equipped` is set. Every other item it has equipped that shares one of its `slots` is unequipped first, in the order it holds them (a two-handed weapon takes off a sword and a shield). `result`: `{"slots", "unequipped": [<item ids>]}`. An item that is gone is skipped. |
| `unequip` | `item` | | The creature that carries `item` takes it off: `equipped` is unset; it stays carried. An item that is gone is skipped. |
| `experience` | `dead` (the dead one's id), `side` (its faction, or `player`; absent for none), `level` (its character level, >= 1) | | What a death gives the living. The amount is `worth(level) = level²`, split among every entity in the area with attributes and not dead (anywhere in the area, a player or a mob, not only those that fought) that is hostile to the dead one: a foe of it, or its `side` in the `hostileTo` of the recipient's faction (`Factions.hostile`, under the area's game's faction relations, `Game.relations()`: the standard ones when the game sets none; `AreaView.factions()`). Each recipient has `weight = floor(level)^3` (`Progression.SPLIT_POWER`, at least character level 1) and takes `share = worth × weight / Σ weights`. Its `level` becomes `level + share / toNext(floor(level))`, carried over: at a whole number the rest is spent at the new level's rate, so a big share crosses several levels. `toNext(L) = 10 × L^2.5`; `Progression` holds the constants. For each whole level crossed it triggers a `level-up`. No draws. `result`: `{"dead", "worth", "totalWeight", "recipients": [{"entity", "weight", "share", "levelBefore", "levelAfter"}]}`, empty when no one gains. Its log tag is `experience` (3, or 6 when a recipient is played by a user). |
| `discover-skill` | `entity`, `skill` | | `entity` did something a skill is for for the first time, so `skill` appears in its `skills` at 0.0 (`resources.md`, "Skills"). The rules that do the thing trigger it only when the skill is not there: `melee-attack` (the blow's weapon skill for the source; `dodging`, and `armour` and `shields` when worn or held, for a target with attributes) and `line-attack` (`throwing`). It skips one that is there (`{"skipped": "known"}`) and an entity that is gone (`"gone"`). `result`: `{"entity", "skill"}`. Deterministic. Its log tag is `skill` (4, or 8 when a user plays it). |
| `raise-skill` | `entity`, `skill`, `points` (a whole number >= 1) | | `entity` spends `points` of its unspent `skillPoints` on `skill`, which it has discovered: the skill's level rises by `points` times its aptitude for the skill (`aptitudes`, 1.0 when not listed) and `skillPoints` fall by `points`. Raising `toughness` rescales `maxHp` by the ratio of its factors (`Progression.toughnessFactor`), `hp` keeping its share of it (`resources.md`, "Max hp"). The only way a skill rises. `train` triggers it. `result`: `{"entity", "skill", "points", "aptitude", "level", "skillPoints"}` (what it has now), or `{"skipped": "gone"}`, `"not discovered"` or `"not enough skill points"`, changing nothing. Deterministic. Tag `skill`. |
| `level-up` | `entity`, `level` (the new character level, >= 2) | | `entity` reached character level `level`: its `skillPoints` (unspent, 0 if it had none) rise by 2 (`SKILL_POINTS_PER_LEVEL`), and if it has `hp`, its `maxHp` (absent: its current `hp`) rises by its `hpPerLevel` times its toughness factor (absent: 10% of its max hp, `HP_PER_LEVEL_FRACTION`, which has the factor already), `hp` keeping its share of it (`resources.md`, "Max hp"); if it has `attributeGains`, its strength, dexterity and intelligence rise by them. One per whole level crossed, triggered by `experience`. `result`: `{"entity", "level", "skillPoints", "maxHp", "hp", "maxHpGained", "attributesGained", "attributes"}` (the hp keys absent without hp, the attribute keys without `attributeGains`; `attributes` is `{level, strength, dexterity, intelligence}` after), or `{"skipped": "gone"}`. Its log tag is `level_up` (5, or 9 when a user plays it). |
| `spawn-wait` | `den`, `spawn` (the `spawn` params) | `interval`: gaussian, mean and sd of `spawn.interval`, truncated to `[min, max)` | Draws the wait of a den's cycle and starts a `spawn` on `den` with `waited` set to it, interrupting the arming `spawn` that set this off (see `spawn`). `result`: `{"interval"}`. |
| `spawn-make` | `den`, `spawn` (the `spawn` params) | in this order, as each is reached, none logged: `pick`: categorical over the `choices`' weights; `radius`: gaussian (`Draws.vary`, mean the prototype's, sd 5%, truncated to `[Double.MIN_VALUE, 2 × mean)`); `spot`: uniform in `[0, 2π)`, once per angle tried, at most 8; `mass`, `speed` (each `Draws.vary`, only if the prototype has it); `level`, `strength`, `dexterity`, `intelligence` (`Attributes.vary`, only if the prototype has them); then for each piece of the prototype's kit ("Kits", below), in order, `kit`: bernoulli of its `p`, and for a piece it gets, its `mass` (`Draws.vary` of the item prototype's) | Counts the entities in the area whose `spawner` is `den`; at `spawn.cap` or more it makes nothing and draws nothing (`result`: `{"skipped": "at cap"}`). Otherwise it picks a prototype and draws the mob's `radius`, then tries up to 8 angles for a spot on the ring at distance den radius + mob radius + 0.05 m from the den's centre. A spot is free if the mob, moved there from the den's centre, meets no obstacle (the geometry of `step`: `Shape.contact`, so walls and entities that don't `overlap` count, and a spot outside the area or behind a wall is refused). With none free it makes nothing (`{"skipped": "no room"}`; the draws were still taken from the seeded source). Otherwise it draws the rest and triggers `create` of the mob (from the prototype: its faction and actions, with the varied `radius`, `mass`, `speed` and attributes, no behaviour, its prototype's `controller` (the intelligence its species names), `spawner` = `den`) with its gear as `items`: each piece it got, `equipped` when the mob has all its slots and no earlier piece took one, else only carried. `result`: `{"prototype", "position"}`. |

Draw records, alongside `categorical`:
`{"dist":"gaussian","mean":0.0,"sd":0.2,"value":0.031}`, with
`"truncate":{"min":0.5,"max":4.0}` (min inclusive, max exclusive) when
truncated, `{"dist":"uniform","min":0.0,"max":6.283185307179586,"value":1.9}` (in
`[min, max)`), and `{"dist":"bernoulli","p":0.5,"u":0.12,"value":true}` (true when
`u < p`).

### Action types
The catalogue is kept to what the test area needs. A controller can choose
`step`, `wait`, `throw` and `traverse` (and `strike`, below), and `pick-up`, `drop`, `equip`, `unequip` and `train` (a fighter has them, `resources.md`, "Characters"). `decay`, `age` and `arrive` are started by effects or by the engine (a placeholder's behaviour). Nothing in the test area decays since stashes (2026-11-24); `decay` stays in the catalogue.

| type | timing | duration | what it does |
|---|---|---|---|
| `step` | `channel` | distance from the position to `params.to`, divided by the entity's `speed` | Moves the entity in a straight line toward `params.to` (`{x, y}`), over its duration (`actions.md`, "Actions"): at each event while it runs it moves on by `speed` × the time since, and `action-progress` records where it has got to. It is interrupted by an effect that acts upon it, and by the first contact of its edge, keeping its own `radius` clear, with an entity that doesn't `overlap`, whatever its shape (`actions.md`, "Interruption"); the other mover of a contact is interrupted too. A step that starts touching an obstacle it moves toward is invalid; one that starts overlapping can step out. `result` on each `action-progress` entry: `{"from", "at", "distance"}` for that part; on the `action-end` or `action-interrupted` entry: `{"to", "reached": bool, "stoppedAt"}`. A zero-length step is invalid, and so is one longer than the entity's **reach**, `speed` × 5 s (give or take 1e-9 m for rounding) (`Entity.MAX_STEP_DURATION`; 5 m at 1 m/s), so a faster entity can step further. The entity's `stepReach` key is that reach, written for clients (`resources.md`). A `to` inside or beyond an obstacle is not: the step is interrupted at it. A step by an entity with a `polygon` is invalid. |
| `wait` | `none` | `params.duration` (above 0) | Nothing. The resource spends the time. |
| `decay` | `end` | `params.duration` | At its end triggers `destroy` of itself. |
| `age` | `end` | `params.duration` | One stage of something that ages (see "Ageing"): at its end triggers `next-stage` of itself. Started by `die` and `next-stage` with a drawn wait, never chosen. Its entries are `event`s at level 1. |
| `traverse` | `end` | 1.0 | `params.stairs` is stairs in this area within 1.0 of the entity. What the entity carries crosses with it (#709). At its end triggers `depart` of the entity by them. |
| `pick-up` | `end` | 1.0 | `params.item` is an item in a stash whose `position` is within 1.0 m of the entity's. At its end triggers `take` of it by the entity. Its tag, like the other three's and their effects', is `item` (`log.md`, "Messages"). |
| `drop` | `end` | 0.5 | `params.item` is an item the entity carries, equipped or not. At its end triggers `drop` of it. |
| `equip` | `end` | 1.0 | `params.item` is an item the entity carries, not equipped, with `slots`, every one of which the entity has (its category's, `resources.md`, "Equipment"). What is equipped in those slots now is taken off by it. At its end triggers `equip` of it. |
| `unequip` | `end` | 1.0 | `params.item` is an item the entity carries and has equipped. At its end triggers `unequip` of it. |
| `train` | `end` | 0: instant (`actions.md`, "Actions") | `params.skill` is a skill the entity has discovered (`resources.md`, "Skills") and `params.points` a whole number from 1 to its unspent `skillPoints`. At its end triggers `raise-skill` of it. It takes no game time and doesn't cost the turn, even in a fight; a point spent can't be taken back. Its tag, like its effects', is `skill` (`log.md`, "Messages"). |
| `dig` | `end` | 1.0 | A debugging and test action (an entity has it only if its prototype lists it; none does yet): `params.cell` must be a `wall` cell of the area. At its end triggers the `dig` effect on it. |
| `fill` | `end` | 1.0 | The same for a `floor` cell and the `fill` effect. |
| `arrive` | `end` | `params.duration` | A placeholder's action: at its end triggers `appear` of itself. |
| `spawn` | `end` | the drawn wait (`params.waited`), or 0.000001 s for the arming action | A den's action: `params` are `choices` (a list of `{weight, prototype}`), `cap` (a whole number >= 1), `interval` (`{mean, sd, min, max}`: the wait, a gaussian truncated to `[min, max)`, `min` > 0) and, only on the second action of a cycle, `waited`. A duration can't draw, so a cycle is two actions: the den's `repeat` behaviour starts the arming one (no `waited`), whose start triggers `spawn-wait`; that draws the `interval` and starts the second (`waited` set), which interrupts the first at the same game time. At the end of the second it triggers `spawn-make`, then the behaviour starts the next cycle. Started by the den's behaviour: `{"kind":"repeat","actionSpec":{"type":"spawn","params":{…}}}`. |

**The `den`** (prototype `den`, #453) is a `fixed` entity with `overlap: true`
(mobs walk over it), not `damageable`, radius 0.5 m, listing `spawn`. A den in
an area is given the behaviour above, with its `choices`, `cap`
and `interval`; the mobs it makes carry its id as their `spawner`
(`resources.md`, "Attributes and factions"), which is how it counts the live
ones: a mob destroyed (killed, say) no longer counts, so the den makes
another after its next wait.

Entity keys used by these (`resources.md`, "Physical attributes"):
`speed` (m/s), `radius` (metres: the entity is a circle that lines can hit
unless it has `overlap`), `damageable` and `hp`.

`orbit-step` (moving along a circle) was removed on 2026-11-13. Orbiting is
now the controller's choice of `step` targets.

### Kits
A mob a den makes may come with gear: `libs/codex`'s `kits.json` lists,
per prototype, pieces `{"item": {"prototype": name, "quality": q}, "p"}` (`quality` optional), each of which it
gets with chance `p` (`spawn-make`). A prototype it doesn't list gets nothing.
Every piece fits its creature's category (a test checks it), and a species has the skill of every weapon its kit can give it. A piece may name a quality (`{"prototype": "longsword", "quality": "fine"}`: `resources.md`, "Quality"): a tougher tier of a family has better gear, not only more of it.

| prototype | pieces (chance) |
|---|---|
| `goblin` | dagger (0.5), leather cap (0.3), leather armour (0.15) |
| `kobold` | dagger (0.4), copper ring (0.1) |
| `young-ogre` | great club (0.7), two-handed |
| `skeleton` | short sword (0.5), buckler (0.3) |
| `imp` | copper ring (0.3), copper bracelet (0.2) |
| `ghost` | dagger (0.2), amulet (0.2) |
| `wild-dog` | spiked collar (0.25) |
| `wild-boar` | hide barding (0.15) |
| `wyrmling` | amulet (0.15) |
| `floating-eye`, `toadstool` | amulet (0.1) |
| `warg` | hide barding (0.3) |
| `dire-boar` | hide barding (0.3) |
| `goblin-warrior` | short sword (0.5), spear (0.5), round shield (0.4), leather cap (0.5), leather armour (0.4) |
| `goblin-chief` | fine battle axe (0.5), fine longsword (0.5), round shield (0.6), open helm (0.6), ring mail (0.5), leather boots (0.5) |
| `orc` | hatchet (0.4), club (0.5), round shield (0.3), leather cap (0.4), padded armour (0.4), leather boots (0.4) |
| `orc-warrior` | battle axe (0.5), broadsword (0.5), round shield (0.5), open helm (0.5), ring mail (0.5), leather gloves (0.3), iron boots (0.3) |
| `orc-chieftain` | fine great axe (0.4), fine broadsword (0.5), kite shield (0.5), great helm (0.5), chain mail (0.6), gauntlets (0.4), greaves (0.4), iron boots (0.4) |
| `kobold-warrior` | spear (0.5), dagger (0.4), buckler (0.4), leather cap (0.4), leather leggings (0.2) |
| `cutthroat` | dirk (0.5), dagger (0.4), knife (0.4), leather armour (0.4), leather boots (0.4), cloak (0.3) |
| `bandit` | sabre (0.5), short sword (0.5), round shield (0.5), studded armour (0.5), open helm (0.3), leather gloves (0.3), leather boots (0.5) |
| `bandit-captain` | fine longsword (0.6), fine rapier (0.3), kite shield (0.5), chain mail (0.6), open helm (0.5), leather gloves (0.4), mail chausses (0.4), iron boots (0.4), cloak (0.4) |
| `skeleton-warrior` | crude longsword (0.5), sabre (0.3), round shield (0.5), open helm (0.4), ring mail (0.3) |
| `skeleton-knight` | fine longsword (0.6), kite shield (0.6), plate armour (0.35), great helm (0.5), gauntlets (0.4), greaves (0.3) |
| `zombie` | club (0.25), leather armour (0.15), cloak (0.2) |
| `wight` | fine longsword (0.7), kite shield (0.5), chain mail (0.8), great helm (0.6), gauntlets (0.5), mail chausses (0.5) |
| `wraith` | fine dirk (0.3), amulet (0.25), copper ring (0.2) |
| `ogre` | great club (0.5), club (0.4), leather armour (0.3), leather boots (0.3) |
| `ogre-warlord` | fine maul (0.4), fine great club (0.5), studded armour (0.5), open helm (0.5), iron boots (0.4) |
| `troll` | great club (0.3), club (0.3) |
| `hill-giant` | maul (0.4), great club (0.6), studded armour (0.4), iron boots (0.3) |
| `frost-giant` | masterwork great axe (0.5), fine maul (0.4), scale armour (0.6), great helm (0.5), mail chausses (0.4), gauntlets (0.3) |
| `lesser-demon` | flail (0.4), copper bracelet (0.2) |
| `greater-demon` | masterwork greatsword (0.6), amulet (0.3), copper ring (0.3) |

### Ageing
Corpses and stains change as game time passes (#541). Each stage is a
prototype of one class (`Corpse`, `Stain`: `resources.md`, "Corpses" and
"Stains"), and `libs/world-model`'s `ageing.json` says, per prototype, what it
becomes and after how long: `{"into": <prototype or null>, "after": {"mean",
"sd", "min", "max"}}`, seconds of game time, a gaussian truncated to
`[min, max)`. A prototype it doesn't list lasts. A duration can't draw, so
whatever makes a stage (`die`, `next-stage`) draws its wait as `wait` and starts
`age` with it.

| stage | becomes | after (mean, sd, truncated to) |
|---|---|---|
| `blood` | `dried-blood` | 100 s, sd 10 s, `[50, 150)` |
| `dried-blood` | `bloodstain` | 350 s, sd 35 s, `[175, 525)` |
| `bloodstain` | lasts | |
| `corpse` | `rotten-corpse` | 200 s, sd 20 s, `[100, 300)` |
| `rotten-corpse` | `bones`, or gone without bones | 600 s, sd 60 s, `[300, 900)` |
| `bones` | lasts | |

Game time passes only when someone acts, so a corpse in an area nobody is in
keeps until someone comes back and time runs on.

### Combat (`libs/combat`)
The fighting rules (#451, epic #449) are a lib of their own: `Combat.standard()`
is the catalogue above plus these, and `services/world` runs it
(`decisions.md`, 2026-11-26). Every rule that decides whether something is hit
and how much it is hurt lives here, thrown hits too (`decisions.md`,
2026-12-16); the world model holds the state they change. A controller can
choose `strike` and `throw`, and `bash` while its creature holds a shield.
They read the creature keys of `resources.md`, "Attributes and factions".

#### Combat action types
| type | timing | duration | what it does |
|---|---|---|---|
| `strike` | `start` | the blow weapon's `strikeTime`, times `1 + ln(1 + item kg / strength / 2)` for a wielded item (a heavy weapon in weak hands is slow); a natural weapon's as it is; all divided by the blow weapon's skill factor `1 + ln(1 + skill / 9)` (`resources.md`, "Skills": 1 for a skill not discovered, 1.69 at 5, 2.1 at 10) | A blow with the entity's **blow weapon**: what it wields (`wielding`), else its `naturalWeapon`, else a default fist (damage 1, bludgeoning, accuracy 1, reach 0.3 m, 1 s) (`resources.md`, "Weapons"). `params.target` is another entity in the area with a `radius`, within the striker's **reach** edge to edge: the centre distance minus both radii is at most the blow weapon's `reach`. No wall or other `fixed` entity that doesn't `overlap` (a pillar) may be on the line between the two centres; a creature on it doesn't matter. The striker needs attributes (`resources.md`, "Attributes and factions") and a radius. At its start triggers `melee-attack` of `target` by the entity. The duration is the recovery; dexterity doesn't shorten it yet. |
| `bash` | `start` | 1.2 s (`BASH_TIME`) divided by the `shields` skill factor `1 + ln(1 + skill / 9)` | A blow with the shield the entity holds, offered by every shield it wears (`resources.md`, "Items and stashes"). `params.target` is another entity in the area with a `radius`, within 0.2 m edge to edge (`REACH`) and with no wall between, as for `strike`; the basher needs attributes, a `radius` and an equipped shield. At its start triggers `melee-attack` with `shield` the shield's id. The blow is struck with the `shields` skill, bludgeoning `damage` `1 × (1 + ln(1 + shield kg / 4))` (`BASE_DAMAGE`, `MASS_K`), `accuracy` 0.9, reach 0.2 m. |
| `throw` | `start` | `params.recovery` | At its start triggers `line-attack` from the entity's position at the point `params.at`, with `params.spread` and `params.projectile` (the projectile's state, whose prototype gives the mass it lands with; its flight speed, for a client to animate the flight it makes at once; its break chance, and the items it lands as). The duration is the recovery before the entity can act again. `projectile` is `{"state": <an entity template, `{"prototype": name}`>, "speed", "p": <break chance>, "item": <an item template, what it lands as whole>, "debris": <an item template, what it breaks into>}`, e.g. `"item": {"prototype": "pebble"}, "debris": {"prototype": "rubble"}`. Aiming (choosing `at`) is the controller's decision. |

#### Combat effect types
| type | params | draws | what it does |
|---|---|---|---|
| `melee-attack` | `source`, `target`, `shield` (optional: the id of the shield a `bash` is struck with) | `hit`: gaussian, mean `ln(accuracy / evasion)`, sd 0.7, not truncated | A blow, set off by `strike` or `bash`, struck with the source's blow weapon or, for a bash, the shield (skipped as `"no shield"` when that is gone). Before the draw, `source` joins the target's `foes` (`resources.md`, "Factions"), hit or miss. It hits when the draw is above 0 (#1483): even odds when accuracy equals evasion, 84% at twice it, 16% at half, never 0 or 1. **Accuracy** = the blow weapon's `accuracy` (`strike`) × `1 + ln(1 + dexterity / 5)` × the blow weapon's **skill factor** `1 + ln(1 + skill / 9)` (`SKILL_K` 9; the source's level in the weapon's `skill`, 0 when not discovered, so 1). **Evasion** = size `(0.25 / radius)^0.3` (1 with no radius) × `1 + ln(1 + dexterity / 5)` × the **dodging** factor (`1 + ln(1 + dodging / 9)`) × the **shield** factor `1 + e × (1 + ln(1 + shields / 9))`, `e` the sum of the `shield.evasion` of its equipped items (1 with no shield; `resources.md`, "Armour") × mobility (0.25 with no `speed`, else 1) ÷ encumbrance `1 + ln(1 + worn kg / strength / armour / 10)`, worn kg being every equipped item but the main-hand weapon and `armour` the **armour** skill's factor `1 + ln(1 + armour / 9)`, which eases it; the dexterity and encumbrance factors are 1 for a target with no attributes. `result`: `{"accuracy": {"weapon", "dexterity", "skill", "value"}, "evasion": {"size", "dexterity", "dodging", "shield", "encumbrance", "armour", "mobility", "value"}, "force": {"weapon", "strength", "skill", "mean"}, "hit"}`. Every skill factor is deterministic and adds no draw. Hit or miss, it triggers `discover-skill` before any damage: the blow weapon's `skill` for the source; and for a target with attributes `dodging`, `armour` if it has body armour equipped (an item with `armour` in the `body` slot) and `shields` if it has an item with a `shield` equipped (each only if not discovered yet). A hit triggers `damage` of the target, `from` the source's position, with mean the blow weapon's `damage` × `1 + ln(1 + strength / 4)` × the weapon skill's factor (`force.mean`), sd 0.1 × that mean, `min` 0.0 and `max` the largest double (1.7976931348623157E308, so no real upper bound), and the weapon's `damageTypes`: never negative, and the death rule applies. A source or target that is gone is skipped with no draw (`result`: `{"skipped": "gone"}`), and so are a target that isn't `damageable` (`"no hp"`) and a source with no attributes (`"no attributes"`). |
| `line-attack` | `source`, `from`, `at`, `spread`, `projectile` | `scatter`: gaussian, mean 0.0, sd `spread` ÷ the thrower's `throwing` factor (radians); `mass`: the projectile's, gaussian (`Draws.vary`) with mean the prototype's value, sd 5% of it, truncated to `[Double.MIN_VALUE, 2 × mean)` | Aims from `from` at the point `at` (`{x, y}`; it must differ from `from`), adds the scatter, and follows the line to the first thing it meets: the nearest obstacle (an entity that doesn't `overlap`, other than `source`, whatever its shape: `resources.md`, "Shapes"). An area is enclosed, so every line meets one. `result`: `{"direction", "scatter", "throwing", "hit": <id>, "point"}`, `scatter` being `spread / throwing` and `throwing` the thrower's skill factor `1 + ln(1 + throwing / 9)` (1 without the skill). A thrower that is still there and has not discovered `throwing` triggers `discover-skill` for it, before the damage. **The projectile gets there at once** (#533): there is no projectile entity and no flight in game time. It triggers `damage` of the entity hit, `from` the start, with mean `5.0` × √(the drawn `mass` in kg) × `1 + ln(1 + strength / 4)` of the thrower (1 for one with no attributes) × its `throwing` factor and sd 0.1 × that mean, `min` 0.0 and `max` the largest double (a 30 g pebble thrown at strength 3 does about 1.4), typed by the thrown item's `weapon.damageTypes` if its prototype has a weapon, else all bludgeoning; the server works the damage out, a controller sends none (an entity that isn't `damageable`, such as a wall, is skipped as for any target with no hp), then `break` at `point` with the drawn `mass`. Both are set off by the thrower's action, so the thrower is their source: the thrower's, not a pebble's, damage (`log.md`, "Messages"). A client may animate the flight from `from` to `point` at `projectile.speed`. If the line is zero long (the thrower touches what it aims into), `point` is `from`. |
| `damage` | `target`, `from` (`{x, y}`, where the blow came from), `mean`, `sd`, `min`, `max`, `damageTypes` (`{slashing, piercing, bludgeoning}`, the shares of the blow, summing to 1) | `damage`: gaussian truncated to `[min, max)` | Lowers the target's `hp` by the value as its armour mitigates it, not below 0.0. A creature's `hp` is first brought up to date with what it regained (so `hpBefore` may be more than its last stored `hp`), and losing any holds its regeneration back (`resources.md`, "Regeneration"). **Mitigation** (deterministic, no draw beyond the gaussian): the value is split by `damageTypes`, and each typed part is divided by `1 + ln(1 + armour / ARMOUR_K)`, `armour` being the target's armour against that type (`resources.md`, "Armour"; none for a target that is no creature) and `ARMOUR_K` 4, so 10 armour divides the part by 2.25 (it loses 56%) and 100 removes about 77%; the sum of the parts is taken from `hp`. There is no cap, so damage never reaches 0 unless the draw was 0. `result`: `{"hpBefore", "hpAfter", "taken", "types": {"slashing"\|"piercing"\|"bludgeoning": {"damage", "armour", "divisor", "taken"}}}`: per type the part of the draw, the armour, the divisor and the part taken, and `taken` in all. **Blood:** a creature with a `bloodColor` (`resources.md`, "Bodies") that lost hp triggers `bleed` of it with `from` and `fraction` = (hpBefore − hpAfter) / hpBefore, before any `die`. **Toughness:** a creature that lost hp and lives, and has not discovered `toughness`, triggers `discover-skill` of it after any `bleed` (`resources.md`, "Skills"). **Death:** a target left at 0.0 is dead, and the effect triggers `die` of it, in the same advance, whatever did the damage (a thrown pebble, a strike); its `die` entry follows the `damage` entry in the log. A target that is gone or not `damageable` is skipped with no draw (`result`: `{"skipped": "no hp"}`). |
