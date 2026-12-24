# AGENTS.md: services/microbe

Plays the unthinking creatures (mice, oozes, fungi, zombies, insects; #1510): every entity whose `controller` is
`{"kind":"service","principal":"microbe"}`, in every area (#170). Which those are is each species'
to say (`Species.intelligence()`, libs/codex), never a list here. microbe is an
**intelligence service** (docs/actions.md, #376): it holds no WebSocket and
calls nobody; world POSTs it each creature's turn (`POST /turn`, a `TurnRequest`)
and the answer is the step or wait. `controller.mode: endpoint`
(libs/service-controller, which has the endpoint, the token check and the
planning; read its AGENTS.md). It keeps no state between turns, so any replica
answers any turn. Java 25, Spring Boot 4.1, package
`com.pessimisticit.scarcity.microbe`. Depends on `libs/service-controller`,
`libs/combat` (`strike` and its reach),
`libs/observability` and `spring-security-oauth2-jose` (to verify world's
token). Lint applies with no baseline entries. One service per kind of
mind: `brawler` plays fighters, `predator` hunting beasts; `grazer` (#1512) follows.

## What it plays
Each choice is a `@Component` implementing `Choice`, weighted in
`controller.weights`:
- `strike` (`StrikeChoice`): the nearest creature it is hostile to (`Hostiles.nearest`, service-controller), when that
  is in reach with no wall between them. The other two are then infeasible, so it always strikes. A mouse has no
  `strike`, so it never fights.
- `step` (`StepChoice`): at most `microbe.step.distance`, or its `stepReach` if that is less (a toadstool's is 0.75 m).
  - **Drift**, for a species with `Species.drifts()` (oozes, fungi, the zombie) that senses prey (the nearest creature
    it is hostile to, within its `vision`, among those world tells it of: the ones in sight): a heading drawn around the straight line to it (gaussian, sd
    `microbe.step.drift-sd`), up to 5 tries for a clear one. It plans no way round walls; brawler does. With its
    prey in reach but behind a wall it wanders.
  - **Wander**, for every other species (insects, mice), and when drifting finds no clear step: a heading drawn
    uniformly from `[0, 2π)` that is clear this turn (`ClearStep.anyHeading`: up to 10 tries). With none clear, step
    isn't feasible and it waits (#316).
- `wait` (`WaitChoice`): `microbe.wait.duration`. It never flees and uses no items.

Metrics `microbe.intents{outcome}`, observation `microbe.turn`.

## Configuration (`application.yml`: `controller` and `microbe`, `@Validated`)
| env var / key | default | meaning |
|---|---|---|
| `controller.mode` | `endpoint` | fixed in `application.yml` |
| `AUTH_JWKS_URI` | `http://localhost:8080/api/auth/.well-known/jwks.json` | auth's keys, to verify world's token (`kind=service`, `sub=world`); k8s `http://auth:8080/api/auth/.well-known/jwks.json` |
| `MICROBE_SEED` | random (logged at startup) | the draws' seed; unset in the cluster |
| `controller.weights` | strike 1.0, step 3.0, wait 1.0 | an unknown name fails startup; 0 = never |
| `microbe.step.distance` | 1.0 | |
| `microbe.step.drift-sd` | 0.4 | radians |
| `microbe.wait.duration` | 1.0 | |

There is no API key, `WORLD_URL`, `SUBSCRIPTIONS_URL` or think time any more.

## Tests
`mvn -B -f ../../pom.xml -pl services/microbe -am verify` (no Docker).
`TestJwks` is service-controller's test-jar.
- `ChoicesTest`: prey in reach is struck and nothing else is feasible; an ooze drifts nearer over many turns, an insect
  doesn't; prey behind a wall or beyond vision; a slow creature's step is within its reach; in a walled room more than
  99% of a mouse's turns have a clear step and every one planned is clear.
- `MicrobePropertiesTest`: the defaults (endpoint mode, JWKS) bind; bad
  values fail startup.
- `MicrobeAppTest`: the wired service, `POST /turn` with a token from a test
  JWKS: a mouse's turn becomes one step with `reported.plan.heading.1`; no token
  is 401, another principal or a `sub=world` without `kind=service` is 403;
  no subscription health indicator.
- There is no end-to-end test here any more (`PlaysTheMiceTest` needed the feed).
  world dispatching to microbe is covered by world's tests and
  `services/diver`'s `PlaysTheDiveTest`, which starts microbe's jar before world.

## Deployment
`k8s-resources/microbe/`: Deployment `microbe`, **2 replicas**, `RollingUpdate`
(`maxSurge: 1`, `maxUnavailable: 0`), readiness on the actuator (8081), and a
Service `microbe:8080` that world calls. `AUTH_JWKS_URI` is the only
setting from the environment; no secret.

## Open follow-ups
- Later behaviours from #170: a mouse that flees harm.
