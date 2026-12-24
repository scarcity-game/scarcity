# AGENTS.md: services/predator

Plays the hunting beasts: every entity whose `controller` is
`{"kind":"service","principal":"predator"}`, in every area (#1511). Which
those are is each species' to say (`Species.intelligence()`, libs/codex).
predator is an **intelligence service**, built like `services/brawler`
(docs/actions.md, "Intelligence services"): no WebSocket, no calls out, no
state, no secret. Java 25, Spring Boot 4.1, package
`com.pessimisticit.scarcity.predator`. Depends on `libs/hunting` (`Quarry`,
`Trail`, `Roaming`, `Paths`, `Leg`), `libs/service-controller`, `libs/combat`,
`libs/observability` and `spring-security-oauth2-jose`. No lint baseline
entries.

## What it plays
`Hunter` plans one action a turn and what the beast has in mind after it; `HuntChoice` offers
that action under its name, so exactly one choice is feasible.

**The mind** (`Mind`, libs/world-model; docs/actions.md, "Memory") is all it keeps between turns: `mode`,
`since`, `nerve`, `goal`. A beast with none yet starts as `hunt`, and its
`nerve` is drawn then, once: `Species.fleesBelow()` varied by 20%.

- **hunt**: the nearest creature it is hostile to of those world tells it of.
  In reach with no wall between (`Strike.inReach`): `strike`. Else `step` along the way to it, at most `step.max-distance`. With nobody in
  sight: after one that left by stairs it sees (`Trail`: `step`, then `traverse`), else to where it last saw a foe (at most `search.max-age` ago), else it roams (libs/hunting).
- **gather**, for a species that `packs()`, unhurt, within `pack.distance` of its
  quarry while another of its species it can see is farther from it: `wait`, for at most `pack.patience`.
- **pounce**: done waiting, or hurt, or it has struck: as hunt, without gathering again until its quarry is out
  of sight.
- **flee**, from hp below `nerve` until hp is `flee.until` of its max (`Flight`, `Cover`; no draws):
  - Hidden from every place it sees or last saw a foe: `wait`, and heal.
  - Else a step toward `goal`, a hiding place, as long as it still hides it; or a new one: the
    nearest floor cell it knows that is out of their sight, fits it, and is nearer to it than to any of them (8 tried).
  - Else the clear step, of 16 directions, that ends farthest from the nearest foe, if that is farther than now.
  - Else it is cornered: `strike` if it can, or `wait`.

Metrics `predator.intents{outcome}`, observations `predator.turn` and
`predator.path` (`purpose`: `quarry`, `trail`, `search`, `flee`, `roam`).

## Configuration (`application.yml`: `controller` and `predator`, `@Validated`)
| env var / key | default | meaning |
|---|---|---|
| `AUTH_JWKS_URI` | `http://localhost:8080/api/auth/.well-known/jwks.json` | auth's keys, to verify world's token |
| `PREDATOR_SEED` | random (logged at startup) | the draws' seed: nerve, roaming |
| `controller.weights` | strike, traverse, step, wait 1.0 | 0 switches an action off |
| `predator.step.max-distance` | 2.0 | metres |
| `predator.search.max-age` | 120.0 | game seconds |
| `predator.pack.distance`, `.patience` | 4.0, 6.0 | metres, game seconds |
| `predator.flee.until` | 0.8 | share of max hp |
| `predator.wait.duration` | 1.0 | game seconds |

## Tests
`mvn -B -f ../../pom.xml -pl services/predator -am verify` (no Docker).
- `HunterTest`, in `Den` (a walled room with a wall across it, each turn told as world tells it): a quarry in reach,
  chased, and hunted down round the wall; a hurt beast hides, rests and hunts again; its hiding place is kept while it is good;
  cornered; following by the stairs; packs; nerve; no blow through a wall.
- `PredatorAppTest`: the wired service, `POST /turn` with a token from a test JWKS.

## Deployment
`k8s-resources/predator/`: Deployment `predator`, 1 replica, `RollingUpdate`,
and a Service `predator:8080`, registered with world as
`WORLD_INTELLIGENCE_SERVICES_PREDATOR_*` (range 8.0).
