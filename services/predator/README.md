# predator

Plays the hunting beasts: wolves, big cats, spiders, serpents, drakes. It is
an intelligence service: world POSTs it each beast's turn (`POST /turn`, with
world's service token).

- **Hunts**: strikes the nearest creature it is hostile to when that is in
  reach, else goes to it round walls, else looks where it last saw one, else
  roams.
- **Closes in with its pack** (canines, lions): near its quarry it holds back
  until the others are as near, for a few seconds at most.
- **Flees** when badly hurt: out of its foes' sight, where it rests until it
  has healed, then hunts again. Cornered, it fights.

It keeps no state: what a beast has in mind goes back to world with the
answer and comes with its next turn. So any replica answers any turn.

See [AGENTS.md](AGENTS.md) for the rules, the configuration and the tests.

```
mvn -B -f ../../pom.xml -pl services/predator -am verify
docker build -f services/predator/Dockerfile -t scarcity-predator .   # from the repo root
```
