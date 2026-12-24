# AGENTS.md: services/brawler

Plays the fighters: every entity whose `controller` is
`{"kind":"service","principal":"brawler"}`, in every area (#454, epic #449).
brawler is an **intelligence service**, built like `services/microbe`
(docs/actions.md, "Intelligence services"). It holds no WebSocket and calls
nobody. world POSTs it each fighter's turn (`POST /turn`, a `TurnRequest`),
and the answer is a strike, a step (chasing or roaming) or a wait. Configuration:
`controller.mode: endpoint` (libs/service-controller has the endpoint, the
token check and the planning; read its AGENTS.md). It keeps no state between
turns, so any replica answers any turn.

Java 25, Spring Boot 4.1, package `com.pessimisticit.scarcity.brawler`.
- Depends on `libs/service-controller`, `libs/hunting` (`Quarry`, `Trail`, `Roaming`, `Paths`; `BrawlerConfig`
  makes them), `libs/combat` (`Strike`'s `reach`, `gap`, `specFor`), `libs/observability` and
  `spring-security-oauth2-jose`.
- Lint applies with no baseline entries.

## Whom it fights
The **quarry** (`Quarry`) is the nearest creature in the turn's range that the
fighter is hostile to under the turn's `factions`, the game's relations
(docs/resources.md, "Factions"; `Factions.hostile`). That means either:
- one of its `foes`, or
- a creature whose side (its faction, or `player`) is in its own faction's
  `hostileTo`.

A creature is a mob, an npc or a player that is damageable and has a radius; never a fixed entity (a damageable pillar). Ties on distance are broken
by id. Kin of the same faction are never the quarry unless they attacked it.

## What it plays
Each choice is a `@Component` implementing `Choice`. The choices never overlap:
exactly one is feasible each turn, and the weights in `controller.weights` only
switch one off (0).
- `strike` (`StrikeChoice`): the quarry, when it is within reach edge to edge
  and no wall is between them (`Strike.inReach`).
- `step` (`StepChoice`, one choice because weights are by action name; it holds a `ChaseChoice` and a
  `RoamChoice`, never feasible together).
- Chase (`ChaseChoice`): when the quarry is out of reach and there is a way.
  - The way is `Pathfinder.path` to the **stand point**, where the gap is half
    the fighter's reach, on the line from the quarry to the fighter. With a
    wall in the way of the fighter's body between that point and the quarry, it
    is the first of seven others round the quarry (45° apart, nearest first) with none.
  - It steps toward the first waypoint, at most `Step.reach` and at most
    `brawler.step.max-distance`.
  - The way is planned again every turn.
- Follow (`Trail`, #1505): with no quarry in sight, and stairs in sight that someone it is hostile to left by less than
  10 s ago (`Pursuit.trail`, `docs/actions.md`, "Pursuit"), it steps toward the stairs as it does toward a quarry. It
  comes before searching; a mob that doesn't see the stairs searches first, and sees them from there.
- Search (`Roaming`, #1552): with nobody to fight in sight, it goes along the way to where it last saw a foe, the latest
  in the turn's `memory`, if that was at most `brawler.search.max-age` (60) game seconds ago. world forgets the place
  once the brawler has been there without finding it, so it looks there once and then roams.
- Roam (`RoamChoice`, #477): with **no quarry in range** (the range is only 8 m and dens can be
  farther apart, so mobs would never meet), it steps toward a drawn point (`Roaming`, planned once per turn).
  - Up to 5 tries (`heading.n`, `distance.n` in the intent's `reported`); each is a heading `uniform(0, 2π)`
    and a distance `uniform(limit/2, limit)`, where `limit = min(Step.reach, brawler.step.max-distance)`.
  - The first point with a `Pathfinder.path` to it wins; the step goes toward the path's first waypoint.
  - Stateless, so a random walk: the point is drawn again each turn. (A heading kept between turns would
    spread them faster; it needs state, see follow-ups.)
- `traverse` (`TraverseChoice`): those stairs, once they are within `Traverse.REACH`.
- `wait` (`WaitChoice`): with no quarry and nowhere to roam to (no speed, or no way to any of the 5 points),
  or a quarry out of reach with no way to it.

The quarry and its way are found once per turn and shared by the choices,
like diver's `Stairway`.

Metrics `brawler.intents{outcome}`, observation `brawler.turn`, and `brawler.path`
(tag `purpose`: `quarry`, `trail`, `search`, `roam`) around each pathfinding search (`Paths`, #592).

## Configuration (`application.yml`: `controller` and `brawler`, `@Validated`)
| env var / key | default | meaning |
|---|---|---|
| `controller.mode` | `endpoint` | fixed in `application.yml` |
| `AUTH_JWKS_URI` | `http://localhost:8080/api/auth/.well-known/jwks.json` | auth's keys, to verify world's token; k8s `http://auth:8080/api/auth/.well-known/jwks.json` |
| `BRAWLER_SEED` | random (logged at startup) | the draws' seed; the roam's draws |
| `controller.weights` | strike, traverse, step, wait 1.0 | 0 switches one off |
| `brawler.step.max-distance` | 2.0 | the longest step it plans |
| `brawler.wait.duration` | 1.0 | |

## Tests
`mvn -B -f ../../pom.xml -pl services/brawler -am verify` (no Docker).
- `ChoicesTest`:
  - exactly one choice is feasible each turn
  - a quarry in reach is struck; one out of reach is chased; the last step stops in reach
  - a quarry in reach behind a wall is walked round to, then struck
  - it goes to the stairs its quarry left by and takes them, but not after one it isn't hostile to, nor with a quarry here
  - a giant goes through a gap as wide as the area's passage, and round it with none
  - it goes for the nearest
  - kin and sides its faction isn't hostile to are left alone (under the arena's relations and under the standard ones)
  - a neutral strikes back at a foe
  - with nobody in range it roams, reporting its draws; with no speed it waits
  - two fighters 15 m apart (past the 8 m range) meet by roaming and one strikes the other (a simulated
    turn loop in a ring of walls; no world)
- `BrawlerAppTest`: the wired service, `POST /turn` with a token from a test
  JWKS.
  - A goblin's turn beside a beast, under arena relations, becomes a strike.
  - No token is 401; another principal is 403.

## Deployment
`k8s-resources/brawler/`:
- Deployment `brawler`, 1 replica (only arenas have fighters), `RollingUpdate`
  (`maxSurge: 1`, `maxUnavailable: 0`).
- Readiness on the actuator (8081).
- A Service `brawler:8080`, registered with world as
  `WORLD_INTELLIGENCE_SERVICES_BRAWLER_*` (range 8.0).
- No secret: world calls brawler, never the other way round.

## Open follow-ups
- Dens spawn mobs with `spawn.controller`; the arena (#455) sets it to
  brawler.
- Roaming is a memoryless random walk; remembering a heading (or heading for the last-seen den) would
  cover an arena faster, but needs state between turns or a field in the turn request.
- `foes` isn't pruned (docs/decisions.md, 2026-11-27).
