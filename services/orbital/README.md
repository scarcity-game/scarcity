# orbital

Plays the orbiters through the API and WebSocket a player uses, until game time
8 hours. See [AGENTS.md](AGENTS.md).

From the repo root:

```bash
mvn -ntp -q -pl services/orbital -am verify
docker build -f services/orbital/Dockerfile -t scarcity-orbital .
```

Run it with auth on 8080 (with an `orbital` key in its `AUTH_SERVICE_KEYS_DIR`),
world on 8082 and subscriptions on 8084:

```bash
mvn -ntp -q -pl services/orbital -am package -DskipTests
SERVER_PORT=8086 MANAGEMENT_SERVER_PORT=8087 \
WORLD_URL=http://localhost:8082 \
SUBSCRIPTIONS_URL=ws://localhost:8084/api/subscriptions/ws \
ORBITAL_API_KEY=<the key> \
  java -jar services/orbital/target/scarcity-orbital.jar
```
