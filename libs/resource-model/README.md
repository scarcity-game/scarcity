# resource-model

Stores resources in Postgres, publishes their changes and serves the read-only
resource API. Rules and wiring: [AGENTS.md](AGENTS.md).

    cd libs/resource-model
    mvn -B -f ../../pom.xml -pl libs/resource-model -am verify

The tests need Docker (Testcontainers).
