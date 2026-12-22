# AGENTS.md: libs/combat-sim

The fight simulation (package `com.pessimisticit.scarcity.combat.sim`;
#1480, epic #238, its comment "Combat model v2"). It runs fights through the
real catalogue (`Combat.standard()`) and engine (`Engine.advance`), so it
measures the rules as the game plays them, not a copy of their math.

**Pure.** It depends on `libs/combat` and `libs/world-engine` (the enforcer
rule `pure-combat-sim` bans Spring, JDBC and `resource-model`). No Docker.
It is its own module because `libs/combat` can't depend on the engine
(`libs/combat/AGENTS.md`).

## How a fight runs
`Duel` makes both sides as the game makes them (a `Combatant` each: `Foe` or `FighterBuild`), puts them in reach of
each other in an empty arena, and runs one advance with a `Decider` that has each strike the other on its every turn,
until one dies or `Duel.TIME_LIMIT` (600 game seconds, a draw). Nobody moves: this is the combat math alone, not
reach, speed or pathing. The first striker is a coin flip. Every draw is unlogged.
- **A creature is a species** (`Foe`): a `mob` prototype of `libs/codex` named in the roster, nothing of
  its values written there. It is made as `spawn-make` makes a mob: radius, mass, attributes, natural weapon,
  natural armour and skills (each above 0) drawn around the species' (`Draws.vary`); its hp the species' times its
  toughness factor (`Growth.toughenedAtMaking`);
  then its kit drawn (`Kit.draw`: each piece by its chance, qualities included, equipped where it fits). So the same
  species fights with different gear from fight to fight, as it does in the game. Its speed and `hpPerLevel` are not
  drawn (they play no part in a fight); it has no blood (a bleed would only add stains) and only `strike` to do.
- **The character** (`FighterBuild`): the game's own, made by `Characters.make` from the roster's race, class and
  background (`libs/codex`), so the simulation fights what a user plays and tunes the race, class and background
  values (#1518). At a level it is grown by the game's rules: `Growth.levelledUp` once for each character level after
  the first (hp per level times its toughness factor, attribute gains, skill points), its level then set exactly, then
  its loadout's points spent by `Growth.raised` (each point its aptitude in levels; toughness rescales hp), a skill
  it has not discovered found at 0 first. Its gear is its background's kit as drawn, or its loadout's items made as a
  kit's are (mass, then weapon and armour varied), all equipped, the main-hand weapon wielded
  (`Creature.withWielding`, as the engine keeps it) and its armour worn (`Creature.withWornProtection`), so both
  mitigate and encumber as in the game. It has no blood.

## The report
`Simulation(roster, fights, seed).report()`: every matchup of the roster
(`Roster.matchups()`), each from its own split of one `SplittableRandom`,
so the same roster, count and seed give the same report.
- The creatures: each species' level, hp, attributes, natural weapon, natural armour and kit.
- The target matrix: the fighter at each level with the loadout its `targets` entry names
  against each creature, measured / target. Creatures are columns in the roster's order, by level,
  the level under each name, so the matrix reads by tier. A cell is on target when
  |Φ⁻¹(measured) − Φ⁻¹(target)| ≤ `Probit.TOLERANCE` (0.25): the normal
  scale gives ±10 points around 50% and much less near 0% and 100%.
  Measured is `(wins + ½) / (fights + 1)`; targets of 0 or 1 are judged as
  0.001 or 0.999.
- Every loadout, creature against creature, and a details table (each
  side's P(hit) and damage per hit, kill-time percentiles).

Targets don't fail the build: they are what combat tickets tune toward.
`FightReportTest` fails only when the committed `fights.md` isn't what the
current rules produce; regenerate it (README.md).

`Floors(spawnTable, roster, floors, fights, seed).markdown()` is `floors.md`: each floor's species by chance, the
character's level if it killed everything above alone, and its share of single fights won, at full hp, against mobs
drawn from the floor. Tune `MainDungeon` (libs/codex) against it. It leaves out regaining hp, groups and the floor's kit qualities.

## Changing the roster
`roster.json`:
- `creatures`: species names (`mob` prototypes of `libs/codex`), by level. A species' tier is its level:
  below about 2.5 the first, about 3 to 5.5 the second, 7 and up the third. The mix should span damage types and
  armour kinds (`fights.md`, "Creatures"). A creature is only its species; to fight a changed creature, change
  the species (its game values and kit are `libs/codex`'s).
- `character` (`CharacterChoice`): the race, class and background the character is made of; `fighterLevels` the levels
  it is run at. To tune it, change the race, class or background in `libs/codex` (`codex.character`).
- `loadouts` (`Loadout`): `items`, item prototypes (a quality prefix names a quality: `fine-longsword`; absent: the
  background's kit), and `points`, the skill points it has spent by each fighter level, by `Roster.levelKey`: an
  illustrative spend of the 2 points (`Progression.SKILL_POINTS_PER_LEVEL`) of each level after the first, each point
  raising a skill by the character's aptitude for it; the `Roster` refuses a spend over the points the level has. A
  level it names none for has spent none. `tough` is `sword-and-board`'s kit with points moved into `toughness`.
- `targets` (`Target`), by fighter level: the `loadout` whose results are judged at that level (the starter kit at
  level 1; the sword-and-board kit from level 3, once it is found) and `wins`, P(fighter wins) against every creature.
  Targets are the design (a level 1 fighter beats level 1 creatures 60 to 80%, struggles against tier 2 and rarely
  beats tier 3; each tier is comfortable 3 to 5 levels on), not the current rates.

Regenerate the reports in the same PR.
