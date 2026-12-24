# diver

Plays the diver, the dive game's npc that always goes down, through the API and
WebSocket a player uses. See [AGENTS.md](AGENTS.md).

From the repo root (the tests need Docker):

```bash
mvn -ntp -q -pl services/diver -am verify
docker build -f services/diver/Dockerfile -t scarcity-diver .
```

Run it with auth on 8080 (with a `diver` key in its `AUTH_SERVICE_KEYS_DIR`), world on
8082 and subscriptions on 8084. A level waits for each mob's turn, so microbe, brawler
(also as `grazer`) and predator must run too and be registered with world
([world's AGENTS.md](../world/AGENTS.md), "Intelligence services"):

```bash
mvn -ntp -q -pl services/diver -am package -DskipTests
SERVER_PORT=8088 MANAGEMENT_SERVER_PORT=8089 \
WORLD_URL=http://localhost:8082 \
SUBSCRIPTIONS_URL=ws://localhost:8084/api/subscriptions/ws \
DIVER_API_KEY=<the key> \
  java -jar services/diver/target/scarcity-diver.jar
```
