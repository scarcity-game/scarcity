# world-db

Loads an area, commits an advance of it, reads its log, and holds the world
schema's migrations. Rules: [AGENTS.md](AGENTS.md).

    cd libs/world-db
    mvn -B -f ../../pom.xml -pl libs/world-db -am verify

The tests need Docker (Testcontainers).
