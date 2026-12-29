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
| `hpPerLevel` | optional, > 0: what a new character level adds to `maxHp`, before what multiplies that ("Max hp"); absent: 10% of `maxHp` |
| `regeneration` | optional, > 0: the share of `maxHp` it regains each game second; absent: `Progression.REGENERATION` |
| `healing` | on a hurt creature, `{at}` ("Regeneration"); absent when whole |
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
| `strength` | adds to max hp and regeneration, multiplies its blows and throws, less for a weapon of `finesse` (`items.md`), offsets a held weapon's mass, and carries weight before encumbrance lowers evasion |
| `dexterity` | raises accuracy and evasion, quiets its steps, and multiplies its blows and throws with a weapon of `finesse` |
| `intelligence` | sharpens its hearing (`actions.md`, "Hearing") |
| `attributeGains` | optional `{strength, dexterity, intelligence}`, each >= 0, added at each new character level. A character's are its race's; mobs have none. Only with attributes |
| `skillPoints`, `skills`, `aptitudes` | "Skills" |
| `faction` | optional text, the side it is on ("Factions") |
| `foes` | ids of those that attacked it, hit or miss, oldest first, each once; absent when none |

### Experience
A kill is worth `challenge × (1 + speed) / 2 × 1.3^level`, and a character level
takes `4 × 1.3^level / (1 + 1.5 / level)` (`Progression`). **Level 64 is the highest.** Experience past
it is lost.

- **A mob's level is on the characters' scale:** a fight with a usual mob of one's
  own level costs a bit under half of one's hp, at any level but the first few: a new
  character is stronger than its level, or two mobs at once would kill it. Give a new
  species the level where it does (`libs/combat-sim`).
- **`challenge` is the species'**, not a key of the entity: how hard it is for a
  character of its level, as the hp a fight costs that character for each kill. 1 is
  an equal, and what a character's own death counts. `libs/combat-sim` measures it.
  Mobs of a species share it, whatever their level and build: another level must
  leave a mob as hard for *that* level (`libs/combat-sim/floors.md`, "Mobs of
  another level or build, and enchanted ones"). Its own enchantment multiplies it. `Species.atLevel` is tuned for it.
- **Speed counts**, because a fast mob can't be outrun. A duel doesn't measure it.
- **The first levels take less,** since what a new character kills is worth less.
- **Worth and cost grow alike** after them, so a character's level follows the level of what it
  kills more than how many: half the kills leave it under 3 levels behind.

### Variants
A generated area's mobs are **variants** of their species (`Variant`): each has a
level and a build of its own. Its `prototype` stays the species', and its `name`
says what is unusual: `mighty huge goblin`.

- **Level:** 0.6 to 1.6 times the species', and at most 6 levels off, so the
  species still tells what to expect. It is drawn about halfway from the species'
  to the one the floor is meant for. Hp, strength, skills, and natural weapon and
  armour follow it; size, speed and dexterity don't, nor does its kit.
- **`weak`, `strong`, `mighty`** go by where its level is in that range, so a
  strong bat is far weaker than a weak ogre.
- **Build:** one in twenty is `huge` (more hp and reach, slower, easier to hit), one
  in twenty `tiny`, the other way round. Its level is the same: they are about as
  hard as a usual one.
- **Its own enchantment:** none on floor 0, and 1.5% more mobs have one for each floor
  down, up to 25%. Its name ends with it, `goblin (quick)`, and its `enchantments`
  (`items.md`) list it without an `item` but with its **`worth`**: what it multiplies the
  experience of killing the mob by. The kinds are content (`MobEnchantments` in
  `libs/codex`), each `worth` what `libs/combat-sim/floors.md` measures. A charge it has
  starts full.
- Don't use these words in a species' own name.
- A den's mobs are of the usual level and build, varied a little.

## Max hp
    maxHp = body × (1 + ln(1 + strength / 10) + ln(1 + dexterity / 10)) × toughness factor

- `body` is its race's or species' share plus `hpPerLevel` for each level gained. It isn't
  stored: a rule scales `maxHp` by how much it changes a factor (`Growth`). A race or
  species states its `maxHp` at its usual attributes, a species of another level or
  build at those of that one.
- **Strength and dexterity are its own,** without what multiplies them for a while or its
  might: max hp would jump up and down.
- The toughness factor ("Skills") counts the levels that what it wears adds (`items.md`,
  "Enchantments").
- **Every rule that changes a `maxHp` in play uses `Growth.withMaxHp`.**
  Raised, `hp` keeps the same share of it: at 6 of 10, a new max of 15 makes
  it 9. Lowered, `hp` stays, unless it is above the new max, which it then
  falls to.

## Regeneration
Every creature with a `maxHp` regains hp all the time. There is no combat
state. Each game second it regains

    maxHp × regeneration × (1 + ln(1 + strength / 10) + ln(1 + dexterity / 10))

- **Nothing slows it,** a blow neither.
- **It is computed, not ticked** (`Creature.asOf`). `healing.at` is the game
  time the stored `hp` is as of. The result is the same however the time is
  split, and draws nothing.
- A creature is brought up to date when an action of its own ends or is
  interrupted, and by a rule before it changes `hp` or what `hp` comes back by
  (`damage`, `level-up`, `raise-skill`). A new rule of that kind must do the
  same. So during a long action the stored `hp` is the one at its start.

## Timed effects
Something may work on a creature for a while, such as a potion it drank, and later a
spell. (What it wears works as long as it does: `items.md`, "Enchantments".)

```json
"timedEffects": [
  {"name": "accuracy", "level": 5, "changes": {"accuracy": 2.0},
   "uses": {"use": "land", "left": 3.0}, "span": {"until": 1132.0, "least": 1062.0}}]
```

- **An effect says all it does.** `name` is its kind and only tells it from others, so
  a new kind is content (`Effects` in `libs/codex`), not a rule. An `EffectTemplate` is
  the same before it works on anyone: amounts may depend on max hp (`flat` or `share`
  of it, whichever is more), and times are seconds from its beginning.
- **`level`, the "(5)" of accuracy (5), is how much of it there is:** hp, blows, strikes
  or hits. Absent for a kind without levels.
- **It works while the game time is before `span.until`, and not from then on.** Nothing
  ticks and nothing has to remove it: whoever reads it compares it with the area's
  `time`. It counts exactly up to then: hp regained and the way walked are worked out part
  by part.
- **The entity's own keys (`speed`, `strength`, …) never change.** `changes` says what an
  effect does to a number whenever a rule uses it (`Capacity`):

| changes | what the amount does |
|---|---|
| `speed` | multiplies how fast it does everything but `wait` and `sleep`: a step is quicker, not longer. An action's duration is fixed at its start, but for a step's |
| `strength` | multiplies its strength, for all that strength does |
| `dexterity`, `intelligence` | multiplies it, likewise |
| `accuracy` | multiplies that of its blows and throws |
| `evasion` | multiplies how hard it is to hit |
| `mitigation` | is armour against every type of damage, beside what it wears |
| `mending` | is hp it gets back each second, beside what it regains by itself |
| `step-noise` | multiplies how loud its steps are |
| `hearing` | multiplies how faint a noise it hears |
| `vision` | multiplies how far it sees |

- **Of several effects that multiply one number only the strongest counts,** and of
  those that lower it the strongest too. So haste and berserk rage are no quicker
  than haste. `mending` and `mitigation` add up.
- **`uses`** is what is `left` of an effect that is used up. The rule in question spends
  it, inside its own logged effect:

| use | one is spent |
|---|---|
| `dodge` | when a blow or a throw would hit it, which misses instead |
| `cleave` | when a strike of its hits and there is more than one enemy in reach (`cleave` in `action-types.md`) |
| `absorb` | for each hp of physical damage its armour lets through, which it doesn't lose |
| `land` | when an attack of its lands |

- **`span`** ends an effect at `until`, or sooner once it is used up. With `least` it
  goes on until then even so. Without `until` it ends once the creature is whole, but not
  before `least`. With `renews` every blow struck or taken, a miss too, moves `until` to
  that many seconds later, but not past `most`.
- **The same kind again** begins its time anew, adds its uses to those left, and is
  otherwise no stronger.
- It goes with its creature by the stairs. If the clock of the area it arrives in is
  another, its times are moved so that the time left stays the same.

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
undiscovered, with no cap. Skills add no draw to a fight. A sheet says what each comes
to and what a point would make of it (`actions.md`, "Sheet").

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
- **An item has a `look`**, derived like an appearance: `overlay`, `colours` and
  `quality`, as in `equipment`. By itself it is drawn as the picture of that name in
  `content/sprites`, so what is never drawn on a wearer (a potion, a ring) has one
  too: `otherItems` of the same file.
- **A stash is drawn as its most interesting item**, with an asterisk when it holds
  more. Which one that is, is the client's choice (`stashLook.ts`).
- A mob class gives its own appearance. Every other prototype's, and every
  item's look, is in `libs/codex/src/main/resources/appearances.json`. The
  checks in `content/sprites` hold both to its categories.
- Mobs are classes in `libs/codex`: `Mob` → category → faction (an interface,
  since a faction spans categories) → the mob, which names the intelligence
  service that plays it (its prototype's `controller`).
