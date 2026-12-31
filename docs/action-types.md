# Action types: behaviours, effects and the catalogue

Read this if your module implements, runs or chooses the rules' actions. Game
time, events, controllers and intents are in [`actions.md`](actions.md); the
area log is in [`log.md`](log.md); reasons are in
[`decisions.md`](decisions.md).

Tests compare the tables under "Effect types", "Action types", "Combat action
types" and "Combat effect types" with the code: keep those headings, and one row
per type with its name in backticks in the first column.

## Catalogue
The exact params and result of a type are the `Params` and `Result` records of
its class (`rules` in `libs/world-model`, and `libs/combat`). What every type
must pass to start is in `actions.md`, "Start rules".

### Behaviours
A behaviour picks the next action each time one is needed.

| kind | shape | what it picks |
|---|---|---|
| `repeat` | `{"kind":"repeat","actionSpec":{"type","params"}}` | the same action every time. No draw |
| `random` | `{"kind":"random","choices":[{"weight":1.0,"actionSpec":{"type","params"}}, …]}` | one of the choices, with probability `weight / sum of weights` |

- **A behaviour doesn't look at the area or aim.** Anything smarter is a
  controller's job (`actions.md`, "Controllers"). A new kind is one more
  implementation of `Behaviour`, not a branch in the engine.
- Weights are positive and finite, and there is at least one choice. Every
  choice's type must be one the resource can take, checked before the draw. A
  behaviour that breaks a rule starts nothing.
- Each start in a chain draws again, unlogged.

### Effects
An **effect** is one instant step that changes resources. It can change any
resource in the area, create or destroy one, draw random numbers, start an
action and trigger further effects. Actions set effects off when they start or
end. An action's change to its own resource stays on the action itself.

- An effect and everything it triggers happen at the game time of the event that
  set it off, depth first, in order, before the next event runs. An action
  started by an effect ends in an event of its own.
- Every effect is one entry in the area log, with its cause.
- **Acting upon** a resource interrupts its action (`actions.md`,
  "Interruption"). The engine does that, so no effect needs a rule for it.
- **Creating** a resource gives it an id drawn from the random source.
  **Destroying** one cancels its action in progress, which never ends.
- **Skipping.** An effect whose target is gone, or which can't apply, changes
  nothing and logs `{"skipped": reason}`.
- **A duration can't draw.** Whatever needs a random wait draws it in an effect,
  which starts an action with the wait in its params (`age`).
- An advance of more than 100,000 events and effects is a bug in the rules: it
  fails and rolls back.
- **Draws.** Only `melee-attack`'s, `cleave`'s and `line-attack`'s `hit` and procs ("Procs") and `damage`'s
  `damage` go in the entry's `draws` (`EffectContext.draw`). Every other draw uses
  `EffectContext.random()` and isn't logged (root `AGENTS.md`, "Randomness"). A
  logged draw is `{"for": "hit", "dist": "gaussian", "mean", "sd", "value"}`,
  `{"for": "crit", "dist": "bernoulli", "p", "u", "value"}`: true when `u < p`, or
  `{"for": "damage", "dist": "split-gaussian", "mode", "left", "right",
  "truncate": {"min", "max"}, "value"}`: `min` inclusive, `max` exclusive, and no
  `truncate` when it isn't truncated. `Draw` has the other shapes.
- **A split gaussian** is the lower half of one of sd `left` and the upper half of one of
  sd `right`, joined at the `mode`, its likeliest value, at the same height. So
  `left / (left + right)` of it is below the mode, its density is
  `√(2/π) / (left + right) · e^(−((x − mode) / sd)² / 2)` with the sd of that side, and its
  mean is `mode + √(2/π) · (right − left)`. It takes two numbers from the source, a uniform
  for the side and then a gaussian for the distance.

### Effect types
| type | what it does |
|---|---|
| `create` | Creates an entity in the area, then its items as its children, then starts an action on it if one is given. |
| `destroy` | Destroys the target. |
| `die` | The target's hp reached 0. Drops what it carries (`settle` of each item, unequipped), then destroys it. A creature with a `body` leaves a `corpse`, which starts to age (`creatures.md`, "Corpses"). The creature whose action killed it, if another, counts one more of its `kills`. The death is reported to `world`, which may close the game (`games.md`, "Game status"). A target with attributes triggers `experience`. |
| `next-stage` | Moves something that ages on to its next stage ("Ageing"). It keeps its id, position and keys. A rotten corpse without bones is destroyed instead. |
| `bleed` | Blood from a wound ("Blood"). |
| `settle` | Puts an item to rest at a point: in the nearest stash whose position is within twice its radius, ties by id, else in a new one there. Then `stack` onto an item like it, else `create-item` (`items.md`, "Items and stashes"). |
| `create-item` | Creates an item, with a new id, in a stash or a creature. The holder is written too. |
| `stack` | Adds an item's `mass`, and `count` for a counted one, to an item like it: same prototype, neither `unique`. |
| `take` | Moves an item from its stash to an entity: `stack`, else `create-item` with a new id. A stash left empty is destroyed with it. |
| `drop` | An item leaves the creature that carries it, unequipped, and `settle`s at the creature's position. |
| `equip` | Marks an item equipped. First unequips every other item that shares one of its slots. |
| `unequip` | Marks an item not equipped. It stays carried. |
| `drink` | One of a potion is gone from the creature that carries it, and what the potion does (its `draught`: `items.md`, "Potions") is triggered on that creature. |
| `heal` | Gives a creature back an `amount` of hp at once, up to its max hp: `flat`, or `share` of its max hp if that is more. |
| `affect` | What `effectTemplate` says works on a creature from now on, together with what is left of the same kind (`creatures.md`, "Timed effects"). The result has the effect as it is then. |
| `gain-max-hp` | Raises a creature's `maxHp` by a `share` of it for good. `hp` keeps its share (`creatures.md`, "Max hp"). |
| `gain-strength` | Raises a creature's `strength` for good, and its `maxHp` with it (`creatures.md`, "Max hp"). |
| `gain-experience` | Gives a creature the experience that `levels`, a share of a level, takes at its character level. It counts as `experience`'s does, `level-up`s included. |
| `break` | A thrown item that landed: with chance `p` it is the `debris`, of its mass, else the `item` it was. Either way it `settle`s there. |
| `depart` | Removes an entity and its items from the area and reports a departure by the stairs (`actions.md`, "Crossing areas"). Stairs with a null `to`, and the others that lead to the same place, are linked here to the ids of the area to be made. A player or npc leaves `taken` on the stairs, the trail mobs follow. The result always has `toStairs`, `toArea` and `made` (a first visit). |
| `appear` | Replaces a placeholder by the entity it holds, with its items, all with the ids they had. If someone stands there, it appears beside them. Its own `taken` on stairs in this area is cleared. |
| `dig` | Turns a `wall` cell into `floor` through `CellMesh`, and keeps the wall entities in step: `rock` that now touches floor becomes a wall, with an entity in the area's material (`areas.md`, "Cells"). Every cell the mesh changes is logged. |
| `fill` | The reverse, for a `floor` cell. A wall left touching no floor becomes `rock` and loses its entity. |
| `experience` | What a death gives the living: `challenge × (1 + speed) / 2 × 1.3^level`, of the dead one's exact `level` and its own `speed` (`creatures.md`, "Experience"), split among every entity in the area that has attributes and is hostile to it, whether or not it fought. Weights are the exact `level` cubed (`Progression.SPLIT_POWER`). A share is added to `level` at the cost of the level reached (`creatures.md`, "Attributes and factions"), so a big one crosses several. Triggers one `level-up` per whole level crossed. |
| `level-up` | Adds 2 to `skillPoints`, the entity's `attributeGains` to its attributes, and to `maxHp` its `hpPerLevel` (without one, 10% of its max hp) and what those gains make of it. `hp` keeps its share (`creatures.md`, "Max hp"). |
| `discover-skill` | Adds a skill at 0.0, the first time an entity does what the skill is for (`creatures.md`, "Skills"). The rule that does the thing triggers it. It never resets a skill. |
| `raise-skill` | Spends skill points on a discovered skill, which rises by the points times the entity's aptitude. The only way a skill rises. Raising `toughness` rescales `maxHp`. |
| `noise` | Something sounds: `kind` (`step`, `fight`, `yell`), `loudness` a metre away, `from`, `to` when it sounds along a leg walked, `by` who made it, `voice` what a mob's yell sounds like (`howl`; absent: a plain yell). Triggers `hear` for each creature a user plays that hears it, but its maker, and puts what a mob hears in its memory (`actions.md`, "Hearing"). Changes nothing, so it interrupts nobody, but a dormant mob that hears it wakes. |
| `hear` | What one listener learns of a noise: `kind`, `loudness` where it is, `direction`, `voice`, and whether it sees what made it (`seen`). The first one from out of sight triggers `discover-skill` of `listening`. |

### Action types
Durations are in seconds, at the usual pace: whatever makes an entity quicker divides them, but
for `wait` and `sleep` (`creatures.md`, "Timed effects"). `decay`, `age` and `arrive` are started by
effects or behaviours, never chosen by a controller.

| type | timing | duration | params and rules |
|---|---|---|---|
| `step` | `channel` | distance / `speed`, as timed effects change it on the way | `to`: `{x, y}`. Moves in a straight line until it gets there or is interrupted, by an effect or by its first contact (`actions.md`, "Interruption"). With `upTo` (optional: `{entity, gap}`, metres) it ends sooner, once it is that near to that entity. Refused: a zero-length step, one longer than the entity's **reach** (`speed` × 5 s, its derived key `stepReach`), one that starts touching an obstacle it moves toward, and any by an entity with a `polygon`. A `to` inside or beyond an obstacle is allowed. One that starts overlapping can step out. |
| `rest` | `none` | `params.duration`, at most 60 s | A `wait` that also ends when its entity hears something or a mob comes into its sight (`actions.md`, "Interruption"). With `untilWhole: true` it ends once the entity has all its hp back, and is refused if it has. A character's; mobs `wait`. |
| `wait` | `none` | `params.duration` | Nothing happens. |
| `traverse` | `end` | 1.0 | `stairs`: stairs within 1.0 m, centre to centre, not stairs up with a null `to`. What the entity carries goes too. Triggers `depart`. |
| `pick-up` | `end` | 1.0 | `item`: in a stash whose position is within 1.0 m of the entity's. Triggers `take`. |
| `drop` | `end` | 0.5 | `item`: one the entity carries, equipped or not. Triggers `drop`. |
| `equip` | `end` | 1.0 | `item`: one it carries, not equipped, all of whose `slots` it has (`items.md`, "Equipment"). Triggers `equip`. |
| `unequip` | `end` | 1.0 | `item`: one it has equipped. Triggers `unequip`. |
| `drink` | `start` | 1.0 | `item`: a potion it carries, one of a stack. Offered by the potion (`items.md`, "Potions"). Quiet. A blow doesn't stop it: the potion works at the start. Triggers `drink`. |
| `train` | `end` | 0 (instant) | `skill`: one it has discovered. `points`: a whole number from 1 to its unspent `skillPoints`. Triggers `raise-skill`. It doesn't cost the turn. A point spent can't be taken back. |
| `yell` | `start` | 0.1 | none. Triggers a loud `noise` where the entity stands. Every character can, and the mobs whose species has a voice (`Species.voices`). |
| `sleep` | `none` | no end | none. The entity is dormant until something wakes it (`actions.md`, "Dormant mobs"). Every species has it (`Species`). |
| `dig` | `end` | 1.0 | `cell`: a `wall` cell. Triggers the `dig` effect. For debugging and tests: no prototype lists it. |
| `fill` | `end` | 1.0 | `cell`: a `floor` cell. The same, with the `fill` effect. |
| `decay` | `end` | `params.duration` | Triggers `destroy` of itself. |
| `age` | `end` | `params.duration` | One stage of something that ages. Triggers `next-stage` of itself. |
| `arrive` | `end` | `params.duration` | A placeholder's. Triggers `appear` of itself. |

### Kits
A mob is made with gear from its prototype's kit: `kits.json` in `libs/codex`.
Each piece comes with its chance `p`, and is `count` of the item (1 when
absent). A piece the mob gets is equipped when the mob has all its slots and no
earlier piece took one, else only carried, so the order in the file matters.
Every piece must fit its creature's category, and a species must have the skill
of every weapon its kit can give it. A tougher tier of a family gets better gear
(`quality`), not only more. The jewellery of a mob's kit is enchanted as on the floor, by
the area's depth (`items.md`, "Enchantments").

### Ageing
Corpses and stains change as game time passes. Each stage is a prototype.
`ageing.json` in `libs/world-model` says what each becomes and after how long. A
prototype it doesn't list lasts. The effect that makes a stage draws its wait
and starts `age`. Game time passes only when someone acts, so a corpse in an
area nobody is in keeps.

### Blood
A creature with a `bloodColor` that loses hp may splatter: when the fraction of
its hp lost beats a random threshold (`Bleed`). The further it beats it, the
bigger the stain and the further it goes. It flies on along the line of the
blow, about, and lands `on` the first wall in its way or on the floor. The stain
is a `blood` entity and starts to age (`creatures.md`, "Stains").

### Combat (`libs/combat`)
`Combat.standard()` is the catalogue above plus these, and is what
`services/world` runs. Every rule that decides whether something is hit and how
much it is hurt lives here, thrown hits too. `libs/world-model` holds the state
they change.

Every stat, skill and item value enters by the curve `1 + ln(1 + x / k)`
(`Soft`), so there are no caps and no certain hits or misses. The constants `k`
are in the rules' classes. A skill's factor is 1 when it isn't discovered.

Every blow and every throw triggers `noise` last, after its damage (`actions.md`,
"Hearing"; how loud: `Din`).

#### Combat action types
| type | timing | duration | params and rules |
|---|---|---|---|
| `strike` | `start` | the weapon's `strikeTime`, longer for a wielded item heavy for the striker's strength, divided by the weapon skill's factor | `target`: another entity with a `radius`, within the weapon's `reach` edge to edge, with no wall or other `fixed` obstacle on the line between the centres. A creature on the line doesn't matter. The striker needs attributes and a radius. The weapon is what it wields, else its `naturalWeapon`, else a fist (`items.md`, "Weapons"). Triggers `melee-attack`, or `cleave` while it has cleaves left. |
| `bash` | `start` | 1.2, divided by the `shields` skill's factor | `target`: as for `strike`, within 0.2 m. The basher needs an equipped shield, which offers the action. A blow with the shield: bludgeoning, harder with its mass. Triggers `melee-attack`. |
| `throw` | `start` | 2.0, divided by the `throwing` skill's factor | `item`: a throwable item it carries (`items.md`, "Weapons"), equipped or not; one of a stack is thrown. `target`: another entity with a `radius`, within the item's range edge to edge, with no wall or other `fixed` obstacle on the line between the centres, as for `strike`. The range is 8 m × the thrower's strength and dexterity, as the item's `finesse` splits them. The thrower needs a radius. Triggers `line-attack`. |

#### Combat effect types
| type | what it does |
|---|---|
| `melee-attack` | One blow. First the source joins the target's `foes`, hit or miss (`creatures.md`, "Factions"). The `hit` draw is a gaussian with mean `ln(accuracy / evasion)` and sd 0.7, and hits above 0: even odds when they are equal. A hit is **crushing** when its accuracy beats twice the evasion with luck that counts for 0.33 ÷ 0.7 of what it does for the hit: `mean + (draw − mean) × 0.33 / 0.7 > ln 2`, so above `mean + (ln 2 − mean) × 0.7 / 0.33`, or above 0 if that is lower. So 1.8% of blows are crushing when accuracy and evasion are equal, 50% at twice the evasion, and every hit from 3.7 times on. **Accuracy** is the weapon's × dexterity × weapon skill. **Evasion** is size (smaller is harder to hit) × dexterity × `dodging` × equipped shields (with the `shields` skill) × mobility (0.25 for a target with no `speed`) ÷ encumbrance (what it wears, for its strength, eased by the `armour` skill; the main-hand weapon doesn't count) × what works on it (`creatures.md`, "Timed effects"). It then triggers `discover-skill`: the weapon's skill for the source; for a target with attributes `dodging`, and `armour` and `shields` when it wears body armour or a shield. A hit triggers `damage`, unless the target has a dodge left, which it spends (`dodged` in the result; `creatures.md`, "Timed effects"), with mode weapon damage × strength and dexterity (split by the weapon's `finesse`: `items.md`, "Weapons") × weapon skill. Its `left` and `right` are 0.1 of the mode, `left` ÷ the curve of the strength the weapon takes (strength × (1 − `finesse`)), `right` × the curve of the dexterity it takes (dexterity × `finesse`), so a strong one's blows seldom fall short and a deft one's sometimes do far more. A crushing hit does 1.5 times that, mode and both sds, and has `crushing: true` in the result. What the hit sets off of the weapon's procs ("Procs") multiplies it too. Its `damage` names the source as `striker`, which a throw's doesn't. |
| `cleave` | A strike at every enemy in reach (`creatures.md`, "Timed effects"). The `hit` draw of `melee-attack` is made against the target, then against each other creature within the weapon's reach that the striker would attack or that would attack it, by id; a neutral one is left alone. If any hits, all are hit, each with its own procs and `damage`, crushing for those whose own draw was. One `noise`. |
| `line-attack` | A throw. The item leaves the thrower and **gets there at once:** it is never an entity, and its flight takes no game time. A target with hp is attacked as by `melee-attack` (`foes`, the `hit` draw, `discover-skill`), with the item's `accuracy` and the `throwing` skill; one with none is always hit and takes nothing. A hit triggers `damage` with mode 5.0 × √(kg) × strength and dexterity (split by `finesse`) × throwing skill, spread as a blow's is, and 1.5 times that when crushing; a thrown weapon has its procs. A thrower without attributes counts each as 1. Hit or miss, the item lands at the target's near edge: `break` for one that can break (a pebble), else `settle`. Its `result` has the entity `hit`, null for a miss, the `point`, and the name of what was `thrown`. |
| `damage` | Lowers the target's `hp`, first brought up to date with what it regained, by the `damage` draw after armour and after what a shell absorbs of it (`absorbed` in the result; `creatures.md`, "Timed effects"). The draw is split by the blow's `damageTypes`, and each part is divided by the curve of the target's armour against that type (`items.md`, "Armour"). Armour adds no draw. Losing hp holds regeneration back (`creatures.md`, "Regeneration"). It triggers, in order: `bleed` for a creature with blood that lost hp, `discover-skill` of `toughness` for one that lives, `die` at 0 hp. The target's charges may answer it ("Answers to damage"). |
| `feel` | What a user's creature learns of an attack by one it doesn't perceive: `direction` and whether it `hit` (`actions.md`, "Unseen attacks"). Triggered by the attack, before its damage. Changes nothing. |

#### Answers to damage
A worn charge that does something about damage (an amulet's, `items.md`,
"Enchantments"); the rule is one class for each (`Answer`, `Answers`). `damage` asks them,
each that answers spends one charge, and its result names them (`answers`, absent for none).

| answer | what it does |
|---|---|
| `save-soul` | Damage that, after armour and shell, would leave the target at 0 hp or less is negated: hp, shell, blood and regeneration stay as they were (`hpAfter` is `hpBefore`). |
| `swing-back` | After a melee blow (a `damage` with a `striker`: `melee-attack`, `cleave`, a bash; never a throw) that cost the target hp and left it alive, if the striker is there and within the reach of the target's weapon, as for a `strike`: the target's own `melee-attack` at it, with its draws and noise. Otherwise the charge is kept. |

- What an answer sets off is **its wearer's own**: it takes no time, doesn't interrupt the
  wearer's action, and a kill by it is the wearer's.
- A blow struck back is a melee blow too, so it may set off the other's; the charges end it.
  Of those a `cleave` hits, each answers for itself.

#### Procs
A **proc** is something a weapon does on some of its hits. A weapon lists its own, each with
its chance (`procs`: `items.md`, "Weapons"); the rule is one class for each, found by that name
(`Proc`, `Procs`).

- For a hit that isn't dodged, each proc of the weapon that works for the striker is drawn by
  itself, in the order of their names, after every `hit` and before the `damage`: a logged
  bernoulli `for` the proc's name, true or not. A miss, and a proc that doesn't work for the
  striker, take no draw.
- Those set off are listed by name in the attack's result (`procs`; for a `cleave`, that of the
  one struck), absent for none.
- What procs multiply the damage by multiplies with each other and with a crushing hit's 1.5.
  What a proc sets off runs after the `damage`.

| proc | what it does |
|---|---|
| `crit` | Doubles the damage: the mode and both sds of its draw, so 3 times for a crushing hit. Only for a player's character, whoever plays it. Every weapon item has a chance of it (`items.md`, "Quality"). |
