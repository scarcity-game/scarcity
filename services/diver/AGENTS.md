# AGENTS.md: services/diver

Plays the diver, the dive game's npc: the entity whose `controller` is
`{"kind":"service","principal":"diver"}`. It walks to the stairs down and takes them,
level after level. It is a socket-mode controller: turns, token, socket and outcomes
are [`libs/service-controller`](../../libs/service-controller/AGENTS.md)'s. Settings
and their meaning: `src/main/resources/application.yml`.

- It takes the **turn feed** (`controller.area` blank), so it hears its turns in levels
  made after it started.
- **Exactly one choice is feasible each turn**: `traverse` with the nearest stairs down
  in reach, `step` while there is a way to them, else `wait`. The weights only switch
  one off (0). Stairs up are never a target.
- The way is planned again every turn ([`libs/pathfinding`](../../libs/pathfinding/AGENTS.md)),
  so a step cut short costs nothing. The last leg stops short of the stairs' centre,
  within reach.
- **Waiting avoids a deadlock.** Turns are strictly ordered, so when a creature blocks
  the only way, the diver must wait to give it its turn to move. One that sleeps never
  moves, so the diver plans as if it weren't there: the noise of its steps wakes it.
- **The last depth:** on a level at `diver.max-depth` or deeper, `DepthLimit`, a
  `TurnGate`, rests every turn. The diver stays up and the level stands still until the
  owner abandons the game or the sweep closes it
  ([`docs/games.md`](../../docs/games.md), "Game status").
- **The arrival pause** (`diver.arrival-pause`, wall time, so people can watch) is taken
  once per area, on the diver's first turn there. `controller.think` is 0; don't add
  a pause to every turn.
- **One replica**, strategy `Recreate`: two would both be told every turn.

Build and test, from this directory (needs Docker):
`mvn -B -f ../../pom.xml -pl services/diver -am verify`. `PlaysTheDiveTest` runs the
jars of auth, world, subscriptions and microbe.
