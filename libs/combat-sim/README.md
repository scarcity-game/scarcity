# combat-sim

Seeded fights between the game's creatures and its character, through the real
rules. Rules: [AGENTS.md](AGENTS.md).

    cd libs/combat-sim
    mvn -B -f ../../pom.xml -pl libs/combat-sim -am verify

## Rebalancing
Only when asked for (root `AGENTS.md`, "Balance"). This rewrites `fights.md`,
`floors.md` and the `.challenge(…)` line of every species' class in `libs/codex`:

    mvn -B -f ../../pom.xml -pl libs/combat-sim -am install -DskipTests
    mvn -B -f ../../pom.xml -pl libs/combat-sim test \
      -Dcombat.sim.write=true

When a challenge changed, run both again: `floors.md` counts experience with the
compiled ones.

A larger run, written to `target/` and not committed:

    mvn -B -f ../../pom.xml -pl libs/combat-sim test \
      -Dcombat.sim.fights=5000
