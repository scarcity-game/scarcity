# predator

Plays the hunting beasts: world POSTs it each one's turn and it hunts, closes in
with its pack, or flees to heal when badly hurt. See [AGENTS.md](AGENTS.md).

From the repo root:

```bash
mvn -ntp -q -pl services/predator -am verify
docker build -f services/predator/Dockerfile -t scarcity-predator .
```

Run it with auth on 8080 (world's token is checked against its keys):

```bash
mvn -ntp -q -pl services/predator -am package -DskipTests
SERVER_PORT=8094 MANAGEMENT_SERVER_PORT=8095 \
  java -jar services/predator/target/scarcity-predator.jar
```
