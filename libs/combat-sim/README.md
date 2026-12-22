# combat-sim

Seeded fights between archetypes, through the real combat rules
(`libs/combat`) and engine (`libs/world-engine`), in memory (#1480, epic
#238). Its output, [`fights.md`](fights.md), is the committed report the
combat constants are tuned against: a PR that changes a rule, a constant or
the roster shows the before and after in its diff.

The roster (`src/main/resources/combat-sim/roster.json`): the creatures (species
of the game, fought as it spawns them, with their kits), the game's character (a human fighter adventurer) at each
level with each loadout, and the win rates the fighter should have. See [AGENTS.md](AGENTS.md) for how it works.

[`floors.md`](floors.md) is a second report (#1507): what lives on each floor
of the main dungeon, by the spawn table (`libs/codex`, `spawns.json`), and how
the character fares against it at the level it would have there.

## Regenerating the report
`FightReportTest` fails when `fights.md` is stale, `FloorsReportTest` when
`floors.md` is. To rewrite both:

    cd libs/combat-sim
    mvn -B -f ../../pom.xml -pl libs/combat-sim -am install -DskipTests
    mvn -B -f ../../pom.xml -pl libs/combat-sim test \
      -Dcombat.sim.write=true

A larger run (not committed) goes to `target/fights-<n>.md`:

    mvn -B -f ../../pom.xml -pl libs/combat-sim test \
      -Dcombat.sim.fights=5000

No Docker needed.
