# microbe

Plays the unthinking creatures: world POSTs it each one's turn and it answers with
a strike, a short step or a wait. See [AGENTS.md](AGENTS.md).

From the repo root:

```bash
mvn -ntp -q -pl services/microbe -am verify
docker build -f services/microbe/Dockerfile -t scarcity-microbe .
```

Run it with auth on 8080 (world's token is checked against its keys):

```bash
mvn -ntp -q -pl services/microbe -am package -DskipTests
SERVER_PORT=8090 MANAGEMENT_SERVER_PORT=8091 \
  java -jar services/microbe/target/scarcity-microbe.jar
```
