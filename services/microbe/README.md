# microbe

Plays the unthinking creatures: mice, oozes, fungi, zombies and insects. It is
an intelligence service: world POSTs it each creature's turn (`POST /turn`,
with world's service token), and it answers with a strike at something hostile
in reach, a short step (toward its prey for those that drift, else in a random
direction), or a wait. It keeps no state, so several replicas run behind one
Service.

See [AGENTS.md](AGENTS.md) for the choices, the configuration and the
tests, and [`libs/service-controller`](../../libs/service-controller/AGENTS.md)
for a turn and the socket.

```
mvn -B -f ../../pom.xml -pl services/microbe -am verify
docker build -f services/microbe/Dockerfile -t scarcity-microbe .   # from the repo root
```

Run it locally with auth's keys (world's token is checked against them):

```
AUTH_JWKS_URI=http://localhost:8081/api/auth/.well-known/jwks.json \
SERVER_PORT=8086 \
MANAGEMENT_SERVER_PORT=8087 \
  mvn -B -f ../../pom.xml -pl services/microbe -am spring-boot:run -DskipTests
```
