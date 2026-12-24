# subscriptions

Holds the game clients' WebSockets and sends each one the changes of the area it
watches. Protocol: [`docs/websocket.md`](../../docs/websocket.md); internals:
[AGENTS.md](AGENTS.md).

From the repo root (the tests need Docker):

```bash
mvn -ntp -q -pl services/subscriptions -am verify
docker build -f services/subscriptions/Dockerfile -t scarcity-subscriptions .
```

Run it with auth on 8080 and world on 8082, on the same Postgres:

```bash
mvn -ntp -q -pl services/subscriptions -am package -DskipTests
SERVER_PORT=8084 MANAGEMENT_SERVER_PORT=8085 WORLD_URL=http://localhost:8082 \
  java -jar services/subscriptions/target/scarcity-subscriptions.jar
```
