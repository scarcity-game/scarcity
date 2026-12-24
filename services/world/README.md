# world

The game service: serves games, areas and entities, takes players' intents and
runs the advances. See [AGENTS.md](AGENTS.md).

From the repo root (the tests need Docker):

```bash
mvn -ntp -q -pl services/world -am verify
docker build -f services/world/Dockerfile -t scarcity-world .
```

Run it with auth on 8080 and Postgres as in [auth's README](../auth/README.md):

```bash
mvn -ntp -q -pl services/world -am package -DskipTests
SERVER_PORT=8082 MANAGEMENT_SERVER_PORT=8083 \
  java -jar services/world/target/scarcity-world.jar
```

To have mobs played, register the intelligence services with world
(AGENTS.md, "Intelligence services").
