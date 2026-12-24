# AGENTS.md: libs/world-model

Typed records for game state and their JSON mapping (package
`com.pessimisticit.scarcity.world.model`), and the rules: the action and
effect types and their catalogue (`…world.model.rules`, #107). Contract: `docs/resources.md`
(resource shapes) and `docs/action-types.md` (actions, behaviours, effects,
draws) and, for controllers, `docs/actions.md`. Part of #103; the split is in root `AGENTS.md`, under the module table.

**Pure.** Jackson is the only dependency. No Spring, no JDBC, no
`resource-model`: the enforcer rule `pure-model` in `pom.xml` fails the build
if one arrives, directly or transitively. Tests need no Docker. Lint applies
with no baseline entries (`config/lint/README.md`).

## Types
| type | JSON | notes |
|---|---|---|
| `Position(x, y)` | `{"x","y"}` | finite; `distanceTo` |
| `Turn(entity, controller, since)` | the `activeEntity` or a `pending` entry | a controlled idle entity and the game time it became idle (docs/actions.md, "Turns") |
| `Resource` (abstract: `id`, `version`, `children`, `resourceKind()`) | one resource as flat JSON | read by `ResourceDeserializer` from `resourceKind`; `withId`, `withVersion`, `withChildren` (null: unknown or unchanged); no `state` |
| `Game(name)`, `Game(name, seed)`, `Game(name, materialPatterns)` | a game | `seed` (a `GameSeed`, null on a hand-built game); `materialPatterns`: material name to pattern, never null, absent when empty; a seeded game's is `MaterialPatterns.draw(seed.value())`; a hand-built one's is checked (each key a `Materials` name, each value one of its `patterns`). A stored map that doesn't fit is drawn again on read (from the seed, else `fallbackPatterns()`), and `remade()` says so (docs/resources.md, "Materials", "Games") |
| `GameSeed(value, build)` | `{"value","build"}` | `value` in [0, 2^53), `build` a git sha or `unknown`; `draw(rng, build)`; `sameBuild(build)` (never for `unknown`) |
| `MaterialPatterns` | | `draw(seed)`: the map (drawable materials only) and its named draws (`game.pattern.<material>`, a uniform index; none for one pattern), from a `SplittableRandom` of that seed; `valid(map)` |
| `Material(name, density, weight, patterns)` | an entry of `materials.json` | `density` in g/m³; `weight` >= 0, and 0 marks a material no level draws and no game draws patterns for (`bedrock`, `Materials.BEDROCK`; `drawable()` is `weight > 0`); `mass(footprint)` is density × footprint × `HEIGHT` (3 m); `make(entity)` gives an entity its `material` and the mass of its footprint (polygon area or πr²); `wall(polygon)` is a `wall` named "`<name>` wall" |
| `Materials` | `src/main/resources/materials.json`, `{"materials": [...]}` | `all()` in file order (the order every draw over them uses), `get(name)`, `BEDROCK`, `fallbackPatterns()` (each drawable material's first pattern; bedrock is last in the file so the others keep their draw order). A prototype with a `material`, a shape and no `mass` (`pillar`) gets its mass from it when `Prototypes` loads it |
| `Area(name, time, depth, activeEntity, pending)` | an area, with no size: its walls are its edges (#298; a stored `width`/`height` is read and dropped) | `depth` >= 0 (0 is the first level; absent reads as 0, always written); `time` >= 0 and required; `activeEntity` null when nobody is, `pending` never null and empty without one; `withQueue(list)`/`queue()` split and join them |
| `Entity` (abstract) | an entity, by `entityKind`: `Fixed` (`Stairs` adds `to`; `Placeholder` isn't `physical()`), `Mob`, `Npc`, `Player` | `prototype` names its template (`Prototypes`, JSON files in `src/main/resources/prototypes/`; a prototype may name a subclass); `position`, SI units (docs/resources.md): `mass` (g) and `radius` (m) > 0, required when stored if physical, `speed` (m/s) > 0, `stepReach()` (derived: `speed` × `MAX_STEP_DURATION`, 5 s; written, dropped on read; `Step.reach` reads it), `vision` (m, > 0, from the prototype; `withVision`), `overlap`, `damageable`, `hp` >= 0 exactly when damageable, the creature's `level`, `strength`, `dexterity` and `intelligence` (all four or none, each > 0; read and set together as `Attributes`, `attributes()`/`withAttributes`) and `faction` (optional text, `withFaction`), `foes` (entity ids, never null, empty absent in JSON; `withFoe` adds one once), `actions`, `actionInProgress`, `behaviour`, `controller` (at most one of the last two); `radius` or `polygon` (#294; exactly one when stored, never both): `polygon` is a list of `Position` in area coordinates, checked by `Shape.Polygon` (3 or more vertices, no two equal, convex, counter-clockwise, non-zero area; collinear vertices allowed), and `position` is then its centroid, rewritten by `withPolygon`, `withPosition` and `validate`; `material` (optional text, a `Materials` name; `withMaterial`; the `wall` prototype is a `fixed` entity with no material and no mass, and a wall is built `Materials.get("granite").wall(cell)`, or `wall(polygon)` until #352/#353 move every wall to cells); `cell` (a wall's cell id, instead of a radius or polygon; its shape is the cell's polygon, read into the entity by `resolve(cell)` or `AreaView.of(…, cells)` and never written; `shape()` throws on a wall not resolved, so a wall can't silently have no shape); `shape()` derives a `Shape` from the flat keys; `withPosition`, `withHp`, `withActionInProgress` (null: idle) |
| `Faction(hostileTo)`, `Factions` | a game's faction relations, `{name: {"hostileTo": [...]}}` (docs/resources.md, "Factions") | `Factions.standard()` is `libs/codex`'s `factions.json` (read through `Content`); `side(entity)` is `PLAYER` for a player, else its faction; `hostile(factions, self, other)`: `other` is a foe of `self`, or its side is in `self`'s faction's `hostileTo`. `Game.factions()` is the game's own (empty: none), `relations()` those it plays by, `withFactions`; `TurnRequest.factions` carries them to an intelligence service |
| `Attributes(level, strength, dexterity, intelligence)` | flat keys of the entity, not an object | each > 0; `vary(rng, record)` draws each around its value (`Draws.vary`, 5%), in that order, passing each draw to `record` under the attribute's name; how a creature made from a prototype gets its own (docs/resources.md, "Attributes and factions") |
| `Progression` | not mapped | the character-level constants and pure arithmetic (docs/resources.md, "Attributes"): `characterLevel(level)` (floor, at least 1; `Attributes.characterLevel()`), `worth(L)` = L², `toNext(L)` = 10·L^2.5, `weight(level)` = floor^`SPLIT_POWER` (3), `advance(level, share)` (carried over whole levels), `SKILL_POINTS_PER_LEVEL` 2, `HP_PER_LEVEL_FRACTION` 0.1, regeneration (`REGENERATION`, `Attributes.regenerationFactor()`; `Creature.asOf(time)` applies it and `Healing` is its clock, docs/resources.md, "Regeneration"; a rule that changes hp starts from `entity.asOf(ctx.time())`, and one that deals a blow ends with `struck`), toughness (`TOUGHNESS`, `TOUGHNESS_K` 9, `toughnessFactor(level)`; applied by `Growth`). An `Entity` also has `maxHp`, `hpPerLevel`, `skillPoints`, `skills` (a map name → level, never null, empty when none is discovered; `skill(name)` is 0 for one not there; `withSkills`; `Skills.varied(skills, rng)` varies them) (a species gives `maxHp` and `hpPerLevel`; `SpawnMake` varies each skill above 0, one draw each after the natural armour's, then `hpPerLevel`, the last of its attribute draws; a species gives its skills with `Species.skilled`) |
| `spawner` (an `Entity` key) | optional entity id, checked by `Ids` | the den that made it (`spawner()`, `withSpawner`); a den counts its live mobs by it. The `den` prototype is a `fixed`, `overlap`, not damageable, radius 0.5, listing `spawn` (docs/action-types.md) |
| `Shape` (sealed): `Circle(position, radius)`, `Polygon(vertices)` (checked on construction; `area()`, `centroid()`; the plain vertex list in JSON); `BoundingBox` | `Entity.shape()`, null with neither key; `boundingBox()`, and `contact`/`contactDistance`, the collision geometry (`Sweep`) that `Contacts` and `RayCast` ask of every obstacle without testing which shape it is; `Cell.shape()` is a cell's `Polygon` | not mapped, but for `Polygon` |
| `EntityTemplate(prototype)` | `{"prototype": name}` | an entity not created yet (a projectile's, a `create`'s `entity` param); `at(position)` makes the idle entity from the prototype |
| `Stash` (a `Fixed`, prototype `stash`) | a stash: items lying together (docs/resources.md, "Items and stashes") | `radius` is a hemispherical pile of its items' mass at 1.6 t/m³ (`Stash.radiusFor`, 0.1 to 1.0 m; the engine keeps it current), items join within `joinDistance()` (twice it); `mass` is its items' total (the engine keeps it current); not `physical()` (it adds no mass of its own); `Stash.at(position)` |
| `Item` (abstract) | `resourceKind: "item"`: `prototype`, `name`, `measure` (`count`/`mass`/`unique`), `count` (a whole number >= 1, only for `count`), `mass` (the total, > 0) | the root of the item classes (`…model.item`, below); `ResourceDeserializer` reads an item as its prototype's class (`ItemPrototypes.classOf`). `likes` (same prototype, neither `unique`), `combine`, `of(grams)` (one of it, or that much, not equipped), `withEquipped` (false: itself; true throws unless `Equippable`), `thrown()` (its `WeaponStats` thrown; null but for a `Weapon`), `varied(rng)` (its values drawn around its class's: `ItemTemplate.make`); `Resource.unstored()` is it with no id or version, to make anew in another holder |
| `ShieldStats(evasion)`, `ArmourStats(protection, coverage)` | a `Shield`'s `shield` (the buckler's 0.3: the evasion bonus while equipped, scaled by the holder's `shields` skill in libs/combat's `MeleeAttack`), an `Armour`'s or `Shield`'s `armour` | `evasion` > 0, not varied; `ArmourStats.vary` varies the protection, `worn()` is `protection × coverage`; docs/resources.md, "Armour" |
| `Quality` | `crude`, `fine`, `masterwork` (common is none): an `Equippable`'s `quality` key, and the word before its name | `Equippable.withQuality(quality)` (via `ItemTemplate(prototype, quality)`): weapon `damage` and `accuracy`, shield `evasion`, armour `protection` and `mass` times the quality's factors (docs/resources.md, "Quality"); only a `Weapon`, `Armour` or `Shield` takes one; the `prototype` stays the plain one; no draw |
| `WeaponStats(skill, damage, damageTypes, accuracy, reach, strikeTime)`, `DamageTypes(slashing, piercing, bludgeoning)`, `Wielding(weapon, mass)` | a `Weapon` item's `weapon`; a `Creature`'s `naturalWeapon` (each mob class's `SpeciesProfile`; `withNaturalWeaponVaried(rng)` at spawn) and derived `wielding` (the equipped main-hand `Weapon`'s and its mass; `EffectRun` keeps it with `wearing`) | all numbers > 0; damage types >= 0 summing to 1; `WeaponStats.vary(rng)` draws damage, accuracy, reach, strike time (`Draws.vary`, 5%); docs/resources.md, "Weapons" |
| `Slot`, `Category(slots)` | `"hand.main"` … `"barding"`; `/categories.json`, `{"categories": {name: {"slots": [...]}}}` | where a creature wears items (docs/resources.md, "Equipment"), in `Slot` order. A `Creature`'s `category` (from its prototype, a `Category.of` name, the sprite category) gives its `slots()`: derived, written, dropped on read like `stepReach`; `fits(slots)` |
| `Appearance(category, colours, overlays, equipment)`, `Appearances` | an entity's `appearance` (docs/resources.md, "Appearance"); `libs/codex`'s `/appearances.json`, `{"appearances": {prototype: appearance}}` | what an entity is drawn as: `Entity.appearance()`, derived, written, dropped on read like `slots`. A JSON prototype's is `Appearances.of(prototype)` (absent: none); a mob class's comes from its class. `colours` keep their order, each `#rrggbb` |
| `Content` | not mapped | the game's content, found by `ServiceLoader` (`Content.get()`; none or two on the classpath throws): `species()`, `items()`, `races()`, `characterClasses()`, `backgrounds()`, `branches()`, and `read(path, type)` for its data files (`/kits.json`, `/factions.json`, `/appearances.json`). `libs/codex` implements it; the model never names a species or item class. `Factions`, `Kit` and `Appearances` read their file on first use, so a class that never asks needs no content; most model behaviour does (`Prototypes.get`), so the tests that use content live in `libs/codex`'s test sources, in the model's own packages |
| `…model.character`: `Race(profile, aptitudeModifiers)`, `CharacterClass(aptitudes)`, `Background(skills, kit)`, `CharacterChoice(race, characterClass, background)`, `Characters` | a user's character (docs/resources.md, "Characters"): a `Player` whose `prototype` is its race and with `characterClass` and `background` keys | the three are interfaces, one class each in `libs/codex`: the race is the body and `attributeGains`, the class the `aptitudes` (times the race's modifiers, `Skills.combinedAptitudes`), the background the start only. `Characters` is the catalogue, an instance (`Characters.standard()` from `Content`; a test can build its own): names, `defaultChoice()`, `check(choice)`, `ACTIONS` (every character's), and `make(choice, name, rng)`, the player varied as a den varies a mob, at level 1.0, with its background's kit (`Kit.draw(rng, creature, kits)`) equipped through `Equipment`, which the engine also uses |
| `AttributeGains(strength, dexterity, intelligence)` | an entity's `attributeGains` | what `level-up` adds to its attributes; `Entity.aptitudes()`/`aptitude(skill)` (1.0 unlisted) are what `raise-skill` multiplies points by |
| `…model.mob`: `Species`, `FactionMember`, `Mobs` | the base of every creature class: `Mob` → `Species` → (in `libs/codex`) category → faction → mob | `Species.profile()` is each mob class's game values, a `SpeciesProfile` named one by one with its builder; `Mobs` makes the prototype from it. The category classes (`Humanoid` … `Bat`), faction interfaces (`Goblinkin` … `Aberration`) and mob classes (`Goblin` … `YoungOgre`) are content: `libs/codex`. `Mobs.prototype(name)` is a mob class's prototype, from `Content.get().species()`; `Prototypes.get` and `classOf` look there first |
| `…model.item`: `Equippable`, `Weapon` (`Blade`, `Hafted`, `Polearm`), `Armour` (`Headgear`, `BodyArmour`, `Handwear`, `Legwear`, `Footwear`), `Shield`, `Jewellery`, `Plain`; `ItemPrototypes`, `ItemTemplate(prototype, quality)` | the abstract item categories: `Item` → category → item class (in `libs/codex`; docs/resources.md, "Items and stashes") | the category fills defaults (a weapon's hands, an armour's slot), the item class's no-arg constructor its prototype's values. `Equippable` hooks only answer: `actions()` (a `Shield` offers `bash`; `Catalogue.available` adds them by the wearer's `wearing`), `protection()`, `evasion()`; nothing to undo on unequip. `ItemPrototypes.get(name)` is the checked blank of each item class in `Content.get().items()` (a prototype twice is an error); `ItemTemplate.make` varies it |
| `Cell` | `resourceKind: "cell"`: `kind` (`floor`/`wall`/`rock`), `polygon` (convex, counter-clockwise; collinear vertices where a neighbour was split), `position` (its centroid, written), `neighbours` (one `Neighbour(cell, width)` per edge, vertex `i` to `i + 1`; `cell` null where the tiling ends, `width` only between floor cells), `clearance` (floor only) | docs/resources.md "Cells". `Cell.of(id, kind, polygon, neighbours, clearance)`, `area()`. Made and changed only through `CellMesh`, which keeps the tiling |
| `CellMesh` (package `…world.model.mesh`) | not mapped | an area's cells as one tiling. `generate(pieces, newIds)` from a floor plan (`Piece(polygon, open)`: open is `floor`, solid is `wall` if it shares a vertex with floor, else `rock`); `of(cells)` from stored cells; `open(id)`, `close(id)`, `split(id, a, b, newIds)`, each a `MeshChange(changed, created, deleted)`. Edges are indexed by direction, so the cell across `a→b` owns `b→a`: no T-junctions, and a split puts the cut's ends into the neighbours' polygons. `clearance` and `width` come from a best-first search through floor cells to the nearest blocked cells (`Blocked`); a change recomputes only values no farther than it, and `recomputed()` redoes them all, for tests. A split piece under 0.01 m² or 0.02 m thick is refused. It knows no entities: the caller makes and removes walls |
| `ItemTemplate(prototype)` | `{"prototype": name}` | an item not made yet (a projectile's `item` and `debris`); `of(grams)` |
| `EntityKind` | `"fixed"`, `"player"`, `"npc"`, `"mob"` | |
| `ActionInProgress(type, params, start, end, effect, seq, draw)` | `actionInProgress` | `end` >= `start`; `seq`, `draw` optional; `params` stays an `ObjectNode` (the action type decodes it, #107) |
| `Timing` | `"start"`, `"end"`, `"none"` | the action's `effect` key |
| `ActionSpec(type, params)` | `{"type","params"}` | an action to start: a behaviour's choice, an intent |
| `Behaviour` (sealed): `Repeat(action)`, `Random(choices)`; `Choice(weight, action)` | `kind`: `repeat`, `random` | only the shape is checked on read; whether it can start is decided when it is used (an invalid behaviour starts nothing, docs/action-types.md) |
| `Controller` (sealed): `Service(principal)`, `User(sub)` | `kind`: `service`, `user` | |
| `Draw` (sealed): `Categorical(weights, u, value)`, `Gaussian(mean, sd, truncate, value)`, `Bernoulli(p, u, value)`; `Truncate(min, max)` | `dist`: `categorical`, `gaussian`, `bernoulli` | the log's `"for"` key is not part of the record |
| `Game`, `Area`, `Entity` `(id, version, state)` | not mapped | a resource as the store holds it: id checked against its prefix and a canonical UUID (`Ids`, same rules as `ResourceIds`), version >= 1 |

The JSON tag (`kind`, `dist`) picks the record through Jackson's
`@JsonSubTypes` and nothing else reads it. Code that needs to act on a
behaviour or controller does so through methods on the interface, never
by comparing kind strings: `Behaviour.next(rng)` returns a `Pick(action,
draw)` or throws `InvalidAction` (no choices, a weight that isn't positive
and finite); `options()` lists every action it may pick, whose types the
engine checks with `Catalogue.listed` before it draws (#109). `Controller` gets its method with its first use (the intent
check, #112).

`Draws` (`gaussian`, `truncatedGaussian`, `bernoulli`, `categorical`,
`pick`) take a `RandomGenerator` and return the `Draw` record; the caller
logs it with what it was for. A truncated gaussian rejects and redraws, and
records only the accepted value. `Draws.vary(rng, value, fraction)` is how
generated resources vary (root `AGENTS.md`, "Randomness"): a gaussian with mean
`value` and sd `Draws.VARIATION` (5%) of it, truncated to
`[Double.MIN_VALUE, 2 * value)`, so never zero or negative; the upper bound is
finite so the logged record is valid JSON. `line-attack` varies the projectile's
`mass` this way (draw `mass`), the mass it lands with.

All records are immutable: lists are copied, and `params` is copied in and
out (`params()` replaces the generated accessor and returns a copy).

**Validation lives in the constructors** (`Check`), not in Bean Validation
annotations, so no record can hold invalid state however it is built: the
pure engine (#109) builds states in Java, and a bad value fails where it is
made. It also keeps the module Jackson-only.

## Rules (`model.rules`)
| type | what |
|---|---|
| `Action<P extends Record>` | `name`, `params()` (the record class), `timing`, `duration(p, self)`, and defaults `validate(p, actor)`, `apply(p, actor) -> Applied(state, result)`, `onStart`/`onEnd(p, actor) -> List<EffectCall<?>>`, `spec(p) -> ActionSpec` |
| `Effect<P extends Record>` | `name`, `params()`, `run(p, EffectContext)`, `call(p) -> EffectCall` |
| `EffectCall<P>(effect, params)` | typed; `type()` and `paramsJson()` for the log |
| `Actor(id, state, area)` | the entity an action runs on and an `AreaView` of its area |
| `AreaView` | `areaId`, `area`, `entities` (sorted by id), `cells` (none unless the view holds them), `exists`, `peek`; `AreaView.of(…)` is a fixed snapshot, and `AreaView.of(…, cells)` resolves every wall against its cell |
| `EffectContext extends AreaView` | `time`, `random`, `update(id, UnaryOperator)`, `create`, `destroy`, `startAction(id, ActionSpec)`, `trigger(EffectCall)`, `result(Record)`, `draw(for, draw)` |
| `Catalogue` | immutable, by name. `standard()` is docs/action-types.md; tests build smaller ones with `of(actions, effects)`; `with(actions, effects)` adds a rules lib's types (libs/combat's `Combat.standard()`), refusing a name already there |
| `Experience`, `LevelUp` (effects) | `experience`, `level-up` | `Die` triggers `experience` for a dead creature with attributes (its id, `Factions.side`, character level); it splits `worth` by `weight` among every living entity with attributes in the area that is hostile to it (`Factions.hostile` under `AreaView.factions()`, the area's game's relations: the standard ones by default, the snapshot's in the engine) and triggers a `level-up` per level crossed (skill points, `maxHp` and `hp`). No draws. `MessageType.EXPERIENCE`, `LEVEL_UP`. The pure steps are `Growth` (`levelledUp`, `maxHpGained`, `attributeGains`; a rule that changes max hp uses `Growth.withMaxHp`, never `Entity.withMaxHp`, docs/resources.md, "Max hp"), which `libs/combat-sim` uses to grow its character. |
| `DungeonBranch`, `Rarity`, `SpawnTable`, `Spawned` | what lives on each floor of a branch (#1507; docs/resources.md, "What lives on a floor"): `DungeonBranch` is the interface (`mobs()` by `Rarity`, `squareMetresPerMob()`, `homeFloor(species)`), libs/codex has the classes, `SpawnTable` draws from one, and how a mob is made from its prototype | `SpawnTable.of(branch)`; `chances(depth)`, `draw(rng, depth, maxRadius)` a species, `kit(rng, species, depth)` its kit with the floor's qualities. `Spawned.varied(rng, base)` is shared by `spawn-make` and libs/world-seed's `Population` |
| `Spawn`, `SpawnWait`, `SpawnMake`, `Placement` | the den's `spawn` action and its two effects (#453) | a duration can't draw, so a cycle is two `spawn` actions: the arming one (no `waited`, `Spawn.ARM` long) triggers `spawn-wait` at its start, which draws `interval` and starts the second with `waited` set (interrupting the first); that one's end triggers `spawn-make`: cap check (entities with `spawner` = the den), `pick`, `radius`, up to 8 `spot` angles (`Placement`: the mob swept from the den's centre to the ring spot with `Shape.contact`), then `mass`, `speed`, attributes, its gear (`Kit.draw`, `/kits.json`), and `create` with the gear as `items` (docs/action-types.md) |
| `Train` (action), `DiscoverSkill`, `RaiseSkill` (effects) | `train`, `discover-skill`, `raise-skill` | skills: `discover-skill` adds a skill at 0 (the combat rules trigger it only when it is absent); `train` `{skill, points}` (`end`, instant, a discovered skill, points ≤ unspent `skillPoints`) triggers `raise-skill`, the only rule that raises a skill (level += points, `skillPoints` -= points; skips with `gone`, `not discovered` or `not enough skill points`). No draws. `MessageType.SKILL`. The pure spend is `Growth.raised(skill, points)` (toughness rescales hp: `Growth.toughened`; a new creature's hp: `Growth.toughenedAtMaking`). |
| `PickUp`, `DropAction`, `EquipAction`, `UnequipAction` (an `ItemAction` each, params `{item}`), `Take`, `Drop`, `Equip`, `Unequip` (effects) | `pick-up`, `drop`, `equip`, `unequip` | carrying and wearing items (docs/action-types.md). Fixed durations, `end` timing, the `item` message type. An item changes holder by `destroyItem` there and `create-item`/`stack` (or `settle`) here, so it gets a new id; `Die` drops what the dead carried the same way (`Drop.dropAll`) before it destroys it. `Traverse` refuses an entity that carries items (#709). `AreaView.holderOf(item)` finds the holder |
| `Fill`, `Dig` (effects), `DigAction`, `FillAction` | `fill`/`dig` with `cell` | change one cell's kind through `CellMesh` (`CellEdit`): `EffectContext.updateCell` writes each changed cell, and a cell that becomes a `wall` gets a wall entity in the level's material (the first wall's, else granite) while one that stops being a wall loses its entity. The actions (1 s, end) are a debug and test way to trigger them; no prototype lists them yet |
| `BoundAction<P>(action, params)` | what `Catalogue.start`/`resume` return; the engine calls it without knowing the type; `inProgress(self, start, seq, draw)` builds `state.action` |

- **`Catalogue.start(spec, actor)` is the one place the start rules
  live** (#73): the type is known and in the entity's `actions`, the params
  decode (strict, as everywhere), `validate` passes, and the duration is
  positive and finite (0 for an `Action.instant()` type). Each failure is an `InvalidAction` whose message
  names the key: `step params at 'to.y': y: required`, `step: to: a
  zero-length step (it is the entity's position)`, `decay: not in the entity's actions […]`.
  Whether the entity is idle is the engine's check (409, not 422).
  `resume(actionInProgress)` decodes an action to end it, with no start rule.
  `listed(spec, state)` is the first two rules alone (known, in `actions`).
- **Params are records** with their checks in the constructors, like the
  model. A projectile's state is an `EntityTemplate` and what it lands as are `ItemTemplate`s, so a bad
  one fails when the params are read and can't start the throw. The only
  JSON left is `ActionSpec.params` and `ActionInProgress.params`: their type
  depends on the action, so the catalogue decodes them (`BoundAction` is the
  typed form; review on #127).
- **Rule classes get their collaborators through constructors.** A rule
  that sets off another takes it as an `Action`/`Effect` (`new Break(settle)`, `new Die(settle)`, `new Settle(createItem, stack)`, `new Take(createItem, stack)`, `new Drop(settle)`, `new PickUp(take)`, `new Decay(destroy)`, `new
  Traverse(depart)`, `new Arrive(appear)`), so a test can wire a fake.
  The combat rules (`damage`, `throw`, `line-attack`) live in `libs/combat`.
  `Catalogue.standard()` is the one place that wires them; rules without
  collaborators (`Step`, `Wait`, `Create`, `Destroy`, `Depart`,
  `Appear`, `CreateItem`, `Stack`, `Equip`, `Unequip`) keep an `INSTANCE`. Effects reach items
  through `AreaView.items()`/`itemsIn(holder)`/`peekItem` and
  `EffectContext.createItem`/`updateItem`/`destroyItem` (which destroys a stash
  left empty). There is no lookup by name; the catalogue's map
  is the only one, and nothing switches on or compares a type name. A
  controller outside the module builds a `traverse` spec with
  `Traverse.specFor(…)` (and `NAME`), which needs no collaborators (#128).
- **`RayCast.wallBetween`** (public, for combat's `strike` and `bash`, and brawler): the wall or other fixed obstacle,
  if any, on the line between two entities' centres.
- **`LookRound(viewer, range, entities, cells)`** is one look round with `Sight`: which entities and cells the viewer
  perceives. A mob's turn (`TurnContexts`) and a player's view (`Fog`) both use it.
- **`Sight(viewer, distance, walls)`** is line of sight (docs/actions.md): `perceives(entity)`, seen past the walls or
  close enough to feel (an entity or a `Cell`), and `remembered(before, foes, time)`, the mob's `Memory` (`LastSeen` per foe) after a look
  round. world filters each intelligence turn with it. Pure, no draws.
- **`RayCast`** (public, for combat's `line-attack`) is the line cast `line-attack` and `step` share: the nearest
  meeting with an obstacle, an entity with a shape that doesn't `overlap`
  (lower id on a tie), walls among them; there is no other boundary, and a
  line that meets nothing fails the advance (the area isn't enclosed). A
  mover's own radius is kept clear of it (`clearance`). A start inside a shape can leave it;
  a start on its edge (within 1e-9) is blocked going in.
- `step` checks a non-zero length and a `speed` at the
  start, and casts at its end against the area then (`apply`); its result is
  `{to, reached, stoppedAt}`.

## WorldJson
`toTree`, `toJson`, `fromJson(JsonNode | String, Class)`. One private mapper; the rules:
- **Every key must be known.** An unknown key anywhere (state, position,
  action, behaviour, draw) is an error naming it, never dropped: a key is
  added to the model before anything writes it. Decided on #126 (strict over
  keeping unknown keys in an `extra` map). In a rolling deploy that adds a
  key, the reader ships before the writer.
- **Optional values are absent, never `null`.** An empty `actions` is absent
  too. On input, `null` for an optional key reads as absent.
- **Strict numbers.** No coercion from strings (`"1.0"` fails), no floats
  into ints, null for a required number fails. Non-finite values (a JSON
  number too big for a double reads as Infinity) fail in the constructors.
- `toTree` reads its own JSON text back, so its nodes have the types a parser
  gives (`8812` is an int node). A round trip equals the input as a tree.
- `fromJson(tree, type, what)` puts `what` in the message in place of the
  record's name (`step params at 'to': …`); `toObject` is `toTree` of a record.
- **Errors** are `WorldJsonException`: `"<Record> at '<path>': <key>: <what>"`,
  for example `EntityState at 'behaviour': kind: unknown Behaviour 'zigzag'`
  or `EntityState at 'position': x: must be a finite number, got Infinity`.
  `path()` is the dotted path. Also `<key>: required` and `<key>: unknown key`. Constructor checks throw
  `IllegalArgumentException` with the same `<key>: <what>` message when the
  records are built from Java.

## Tests
`RoundTripTest` (every fixture under `src/test/resources/states/`: today's
seed, the orbiter mid-action with a draw, the controlled orbiter, a player, a
pebble with nested action params, a repeat behaviour; area, game and draws), `InvalidInputTest`
(each error names its key, unknown keys rejected), `ModelTest`
(immutability, withers, ids), `EntityTemplateTest`. The fixtures are copies, not the seed itself:
the seed moves to `libs/world-seed` in #111.

`rules/`: `CatalogueTest` (the catalogue's names equal the tables in
`docs/action-types.md`, read from the repo; every start rule), `StepTest`,
`EffectsTest`, `DrawsAndBehavioursTest`. Effects run against
`FakeContext`, which applies changes to a map and records the rest; draws
come from `ScriptedRandom`. The three, with `TestArea`, are public and in the
module's test jar, for `libs/combat`'s tests. The event loop is tested in
`libs/world-engine` (#109).
