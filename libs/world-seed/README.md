# world-seed

Makes the seeded test and dive games, and new arena, descent and orbiter games.
Rules: [AGENTS.md](AGENTS.md).

    cd libs/world-seed
    mvn -B -f ../../pom.xml -pl libs/world-seed -am verify

The tests need Docker (Testcontainers).
