# grazer

Plays the creatures that wander until confronted: world POSTs it each one's turn, and
it wanders or stands; once confronted it fights back or flees until it has calmed down. See [AGENTS.md](AGENTS.md).

From the repo root:

```bash
mvn -ntp -q -pl services/grazer -am verify
docker build -f services/grazer/Dockerfile -t scarcity-grazer .
```

Run it with auth on 8080 (world's token is checked against its keys):

```bash
mvn -ntp -q -pl services/grazer -am package -DskipTests
SERVER_PORT=8096 MANAGEMENT_SERVER_PORT=8097 \
  java -jar services/grazer/target/scarcity-grazer.jar
```
