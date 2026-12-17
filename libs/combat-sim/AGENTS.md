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
`Duel` builds both archetypes as the game makes a creature (attributes, natural weapon and
hp drawn around the roster's values with `Draws.vary`, unlogged), puts them
in reach of each other in an empty arena, and runs one advance with a
`Decider` that has each strike the other on its every turn, until one dies
or `Duel.TIME_LIMIT` (600 game seconds, a draw). Nobody moves: this is the
combat math alone, not reach, speed or pathing. The first striker is a coin
flip. Skills (each above 0) are drawn around the roster's like attributes (`Draws.vary`, unlogged). The fighter's loadout is equipped, its items' weapons varied as the game
makes them, and its main-hand weapon wielded (`Creature.withWielding`, as the
engine keeps it); its armour is worn (`Creature.withWornProtection`, as the engine keeps it) and mitigates the blows it takes (`damage`).

## The report
`Simulation(roster, fights, seed).report()`: every matchup of the roster
(`Roster.matchups()`), each from its own split of one `SplittableRandom`,
so the same roster, count and seed give the same report.
- The target matrix: the fighter with `targetLoadout` against each creature,
  measured / target. A cell is on target when
  |Φ⁻¹(measured) − Φ⁻¹(target)| ≤ `Probit.TOLERANCE` (0.25): the normal
  scale gives ±10 points around 50% and much less near 0% and 100%.
  Measured is `(wins + ½) / (fights + 1)`; targets of 0 or 1 are judged as
  0.001 or 0.999.
- Every loadout, creature against creature, and a details table (each
  side's P(hit) and damage per hit, kill-time percentiles).

Targets don't fail the build: they are what combat tickets tune toward.
`FightReportTest` fails only when the committed `fights.md` isn't what the
current rules produce; regenerate it (README.md).

## Changing the roster
`roster.json`: `creatures` (an `Archetype` each: a `base` mob prototype
for class, body and slots, then name, level, strength, dexterity,
intelligence, hp, radius, mass, and optionally `naturalProtection` and `skills`, else the base's: a mob species gives a few, so a creature dodges and strikes as the game's does), the `fighter`, its `fighterLevels`, `fighterSkills` (the fighter's skills at each level, by `Roster.levelKey`: an illustrative spend of its skill points, `swords` and `clubs` both given since the loadouts share one map; level 1 has none),
`loadouts` (item prototypes), `targetLoadout` and `targets` (by level, as
`Roster.levelKey` writes it, then creature key). Regenerate the report in
the same PR.
