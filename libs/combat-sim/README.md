# combat-sim

Seeded fights between the game's creatures and its character, through the real
rules. Rules: [AGENTS.md](AGENTS.md).

    cd libs/combat-sim
    mvn -B -f ../../pom.xml -pl libs/combat-sim -am verify

## Regenerating the report
This rewrites `fights.md` and `floors.md`:

    mvn -B -f ../../pom.xml -pl libs/combat-sim -am install -DskipTests
    mvn -B -f ../../pom.xml -pl libs/combat-sim test \
      -Dcombat.sim.write=true

A larger run, written to `target/` and not committed:

    mvn -B -f ../../pom.xml -pl libs/combat-sim test \
      -Dcombat.sim.fights=5000
