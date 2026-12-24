# brawler

Plays the fighters: world POSTs it each one's turn and it strikes the nearest
creature it is hostile to, goes after it round walls, searches, roams or waits. See [AGENTS.md](AGENTS.md).

From the repo root:

```bash
mvn -ntp -q -pl services/brawler -am verify
docker build -f services/brawler/Dockerfile -t scarcity-brawler .
```

Run it with auth on 8080 (world's token is checked against its keys):

```bash
mvn -ntp -q -pl services/brawler -am package -DskipTests
SERVER_PORT=8092 MANAGEMENT_SERVER_PORT=8093 \
  java -jar services/brawler/target/scarcity-brawler.jar
```
