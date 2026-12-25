# Creatures: what an entity's keys mean

Part of the game-state contract; the core is [`resources.md`](resources.md).
What creatures do is in [`actions.md`](actions.md) and
[`action-types.md`](action-types.md).

**Variation.** A mob or character is made with its mass, radius, speed,
attributes, natural weapon and protection, `hpPerLevel` and skills above 0
varied about its template's by `Draws.vary` (sd 5%). These draws are not
logged. Everything else (`hp`, `vision`, `regeneration`, aptitudes) is the
template's own.

## Physical attributes (SI units)
Every entity but a placeholder (which holds an arriving entity's place), a
stash and a stain is a physical object. The server is the source of truth, and
clients never make a value up.

| key | meaning |
|---|---|
| `mass` | grams; required on a stored physical entity |
| `radius`, `polygon`, `cell` | its shape: a stored physical entity has exactly one (`areas.md`, "Shapes", "Walls"). `radius` is metres; `polygon` is convex, 3 or more vertices `{x, y}` in **area coordinates**, counter-clockwise, no two equal |
| `position` | `{x, y}` in metres. With a `polygon` or a `cell` it is the centroid, written by the server |
| `overlap` | others can stand on or in it (stairs, a stash), so it is no obstacle to a step or a thrown line. Always written; absent reads as false |
| `damageable` | damage affects its `hp`. Always written; absent reads as false |
| `hp` | present exactly when `damageable`. At 0 the entity dies, so one in play has `hp` > 0 |
| `maxHp` | damageable only, optional: its `hp` when whole ("Max hp") |
| `hpPerLevel` | optional, > 0: what a new character level adds to `maxHp`, times the toughness factor; absent: 10% of `maxHp` |
| `regeneration` | optional, > 0: the share of `maxHp` it regains each game second; absent: `Progression.REGENERATION` |
| `regenerationWhenStruck` | optional, 0 to 1: the share of its regeneration a blow can't hold back; absent: `Progression.REGENERATION_WHEN_STRUCK` |
| `healing` | on a hurt creature, `{at, suppression}` ("Regeneration"); absent when whole |
| `timedEffects` | what works on it for a while ("Timed effects"); absent when nothing does. One that has ended may still be listed |
| `kills` | how many its own actions killed; absent: none |
| `speed` | m/s, on things that move. **1 m/s is the usual speed** of something that walks |
| `stepReach` | metres one `step` may go: `speed` × 5 s. **Derived** |
| `vision` | metres it sees, from its prototype. Clients frame the entity they control to it, and an intelligence service is told only of what is within it (`actions.md`, "Line of sight") |
| `spawner` | the id of the den that made it, by which the den counts its live mobs; absent on every other entity |

The keys for acting (`actions`, `actionInProgress`, `behaviour`,
`controller`) are in `actions.md`.

## Attributes and factions
A creature has all four attributes, floats > 0, or none.

| key | meaning |
|---|---|
| `level` | the **character level is `floor(level)`**, at least 1, and the fraction is the progress to the next. Rules read the exact `level`. The character level is only for what comes in wholes: a `level-up` as `level` passes a whole number, and the cost of the next level. It rises through `experience` (`action-types.md`), over several levels at once if the share is big |
| `strength` | multiplies its blows and throws, less for a weapon of `finesse` (`items.md`), offsets a held weapon's mass, and carries weight before encumbrance lowers evasion |
| `dexterity` | raises accuracy and evasion, quiets its steps, and multiplies its blows and throws with a weapon of `finesse` |
| `intelligence` | sharpens its hearing (`actions.md`, "Hearing") |
| `attributeGains` | optional `{strength, dexterity, intelligence}`, each >= 0, added at each new character level. A character's are its race's; mobs have none. Only with attributes |
| `skillPoints`, `skills`, `aptitudes` | "Skills" |
| `faction` | optional text, the side it is on ("Factions") |
| `foes` | ids of those that attacked it, hit or miss, oldest first, each once; absent when none |

## Max hp
- `maxHp` is always the untoughened hp (its race's or species', plus each
  level's `hpPerLevel`) times the toughness factor ("Skills"). Whatever makes
  a creature, levels it or raises its toughness keeps that true.
- **Every rule that changes a `maxHp` in play uses `Growth.withMaxHp`.**
  Raised, `hp` keeps the same share of it: at 6 of 10, a new max of 15 makes
  it 9. Lowered, `hp` stays, unless it is above the new max, which it then
  falls to.

## Regeneration
Every creature with a `maxHp` regains hp all the time. There is no combat
state. Each game second it regains

    maxHp × regeneration × (1 + ln(1 + strength / 10) + ln(1 + dexterity / 10))

- A **blow** (`damage`) holds this back to the share `regenerationWhenStruck`,
  and the rest returns as `1 − e^(−t / 20 s)`. Damage that lasts, such as a
  poison's (none yet), lowers `hp` but is no blow and holds nothing back.
- **It is computed, not ticked** (`Creature.asOf`). `healing.at` is the game
  time the stored `hp` is as of, and `healing.suppression` the share held back
  then. The result is exact however the time is split, and draws nothing.
- A creature is brought up to date when an action of its own ends or is
  interrupted, and by a rule before it changes `hp` or what `hp` comes back by
  (`damage`, `level-up`, `raise-skill`). A new rule of that kind must do the
  same. So during a long action the stored `hp` is the one at its start.

## Timed effects
Something may work on a creature for a while, such as a potion it drank:

```json
"timedEffects": [{"name": "haste", "until": 1082.0, "changes": {"speed": 1.5, "attack-speed": 1.5}}]
```

- **It works while the game time is before `until`, and not from then on.** Nothing
  ticks and nothing has to remove it. Whoever reads `timedEffects` compares `until`
  with the area's `time`.
- **The entity's own keys (`speed`, `vision`, …) never change.** `changes` says what an
  effect does to a number whenever a rule uses it (`Capacity`):

| changes | what the amount does |
|---|---|
| `regeneration` | multiplies the hp it regains |
| `evasion`, `accuracy`, `damage` | multiplies each, for blows and throws (`damage` before the target's armour) |
| `speed` | multiplies how fast it walks. `stepReach` stays the same: a step is quicker, not longer |
| `attack-speed` | divides the time a strike, a bash and a throw take |
| `protection` | is added to its armour against every damage type |
| `step-noise` | multiplies how loud its steps are |
| `hearing` | multiplies how faint a noise it hears |
| `vision` | multiplies how far it sees |

- **A rule reads such a number through `Entity.changed`, at the time it uses it.**
  Different effects on one number both work.
- **A creature has one effect of a name.** The same again makes it last that much
  longer, never stronger.
- An effect that ends in the middle of something counts up to then: hp regained and the
  way walked are exact. A `strike`, `bash` or `throw` has its duration from its start.
- It goes with its creature by the stairs. If the clock of the area it arrives in is
  another, `until` is moved so that the time left stays the same.

## Characters
A user's **character** is a `player` made from three choices, each a class in
`libs/codex` listed by `Content` and looked up through `Characters`:

| choice | key on the player | sets |
|---|---|---|
| **race** | `prototype` | its body for life: size, speed, vision, hp, attributes and their gains, natural weapon, and modifiers on the class's aptitudes |
| **class** | `characterClass` | `aptitudes`: how it grows |
| **background** | `background` | starting skills and items, generally with a potion of healing, and nothing after |

- None of them locks anything out: a skill a class isn't apt at still rises,
  more slowly.
- Its aptitudes are its class's times its race's modifiers, skill by skill; one
  either leaves out counts 1.0.
- Every character starts at level 1.0 exactly and has the same actions
  (`Characters.ACTIONS`); its items add theirs.
- Its `name` is the one the user chose, else their username (`games.md`, "New
  games").
- Tune the values in `libs/combat-sim`, which fights this character under the
  game's rules.
- A `player` made otherwise has no `characterClass` or `background`.

## Factions
A game's **faction relations** say whom each faction's creatures attack on
sight: a map of faction name to `{"hostileTo": [side, …]}`. A side is a faction,
or `player`, which names every `player` entity whatever its `faction`.

- A faction that isn't listed, or whose list is empty, is **neutral**: its
  creatures attack only their `foes`. Every creature counts its `foes` as
  targets, whatever its faction.
- **They guide controllers; no rule refuses a `strike`** at a creature the
  striker isn't hostile to. The engine reads them only to share a kill
  (`experience`) and for a mob's pursuit (`actions.md`, "Pursuit").
- A game may set its own in `factions` (`games.md`, "Games"). Without them it
  plays by the standard ones, `libs/codex/src/main/resources/factions.json`.
  world sends the relations with each intelligence turn.

## Bodies
A creature may have a `body`, `{"bones": bool}`, from its prototype. One with a
body leaves a corpse when it dies; one without leaves nothing.

A creature that bleeds has a `bloodColor`: `red`, `blue`, `green`, `yellow` or
`black`. One without it (an ooze, a spectre) leaves no blood.

## Corpses
A **corpse** is a `fixed` entity with `overlap: true`, not `damageable`, left
where a creature with a body died. It has the creature's `radius` and `mass`,
`of` (its prototype) and `bones` (whether it had any).

It ages through the prototypes `corpse`, `rotten-corpse` and `bones`
(`action-types.md`, "Ageing"), keeping its id. A rotten corpse without bones is
destroyed instead of becoming `bones`.

## Stains
A **stain** is a mark on the floor or a wall: a `fixed` entity with
`overlap: true`, not `damageable`, with no `mass`, and a `radius` for its size.

| key | meaning |
|---|---|
| `on` | the wall entity it is on; absent on the floor |
| `bloodColor` | that of the creature that bled it |
| `direction` | the way the blood flew, in radians from the x axis |

Blood ages through `blood`, `dried-blood` and `bloodstain`, the last for good.

## Skills
**`skills`** maps skill name to level, a float >= 0, in the order found. Absent
when there are none.

- A skill is in the map only once **discovered**: it appears at 0 the first
  time its creature does what it is for. So a client lists exactly the skills a
  creature has met.
- Skills rise only by spending **`skillPoints`** with `train`: a discovered
  skill, at most the unspent points, no way back. Each point adds the
  creature's **aptitude** (`aptitudes`, 1.0 for a skill not listed). A new
  character level gives 2. The key is absent until the first level gained.
- A mob's species gives it a few skills at once.

| skill | discovered by | its factor improves |
|---|---|---|
| a weapon's `skill` (`items.md`, "Weapons") | striking with that weapon; bare hands are `unarmed` | accuracy, damage and strike time of the blow |
| `throwing` | throwing something | accuracy, damage and time of a throw |
| `dodging` | being struck at, hit or miss | evasion |
| `armour` | being struck at in body armour | encumbrance |
| `shields` | being struck at while holding a shield, or bashing | the shield's evasion; accuracy, damage and time of a bash |
| `toughness` | losing hp and living | `maxHp` ("Max hp") |
| `listening` | hearing something from out of sight, for a creature a user plays | how faint a noise it hears (`actions.md`, "Hearing") |

Every skill acts through one factor, `1 + ln(1 + level / 9)`: 1 at 0 or
undiscovered, with no cap. Skills add no draw to a fight.

## Appearance
Every entity whose prototype is drawn as a sprite has an **`appearance`**:
**derived**, never stored, and absent when the prototype has none. A corpse at
any stage has that of the creature it was. Clients draw only from this and keep
no colours of their own.

```json
"appearance": {"category": "humanoid",
  "colours": {"skin": "#7f9a4a", "primary": "#5f4b32", "outline": "#1e1a10", "…": "…"},
  "overlays": [],
  "equipment": [{"overlay": "short-sword", "colours": {"…": "…"}, "quality": "fine"}]}
```

| key | meaning |
|---|---|
| `category` | a sprite category of `content/sprites`; for a creature, its body category |
| `colours` | one `#rrggbb` per paint slot of the category |
| `overlays` | what the prototype always wears (the diver's lantern) |
| `equipment` | what it wears that is drawn, in slot order, each an overlay in the item's own colours, with the wearer's `outline`. `quality` is absent for the common quality; the client draws a mark for any other |

- **Colours never vary:** every goblin looks the same until it wears something.
- A creature stores **`wearing`**, its equipped items in slot order, each a
  prototype with its quality's word in front (`fine-longsword`). The engine
  keeps it in step with its items, as it does `wielding` and `wornProtection`
  (`items.md`). An item's look may also `recolour` the paint slots the wearer
  has. An item with no look isn't drawn.
- A mob class gives its own appearance. Every other prototype's, and every
  item's look, is in `libs/codex/src/main/resources/appearances.json`. The
  checks in `content/sprites` hold both to its categories.
- Mobs are classes in `libs/codex`: `Mob` → category → faction (an interface,
  since a faction spans categories) → the mob, which names the intelligence
  service that plays it (its prototype's `controller`).
