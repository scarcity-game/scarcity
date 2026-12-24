# AGENTS.md: services/world

Owns games, areas and entities: the thin HTTP service over the world libs
(root `AGENTS.md`, the module table). It serves the resource API, the log API
and the **intents API**, and wires the libs together. The rules live in the
libs, so read the AGENTS.md of the one you need:
[`world-model`](../../libs/world-model/AGENTS.md) (resource objects, actions,
effects), [`world-engine`](../../libs/world-engine/AGENTS.md) (the advance),
[`world-db`](../../libs/world-db/AGENTS.md) (load, commit, lock, log tables),
[`world-seed`](../../libs/world-seed/AGENTS.md) (the test area),
[`resource-model`](../../libs/resource-model/AGENTS.md) (store, resource API,
change batches). Java 25, Spring Boot 4.1, package
`com.pessimisticit.scarcity.world`. Consumers: `subscriptions`, the web
client, `orbital`.

## Packages (#580)
`com.pessimisticit.scarcity.world` is split by area. A class is `public` only because another package uses it;
the rest is package-private, so the public members are the seams. One `@Configuration` per package that builds beans.
- `world` (root): `WorldApplication` (clock, random source), `WorldConfig` (the catalogue and the database side:
  world-db's beans, shared by every package), `SecurityConfig`, `WorldBuildProperties`, `WorldRandomProperties`,
  `WorldSeedProperties`, `LockedRandom`, `RejectionAnswer`.
- `world.games`: `Games`, `GameController`, the profiles (`GameProfile` and its subclasses), `GameAbandon`;
  `GamesConfig` (the `Seeder` and the startup seeding).
- `world.play`: `Intents`, `IntentController`, `IntentRequest`, `OddsController`, `GamePlay`, `GameEnd` (a death that ends its game, #1508), `AreaAdvance`, `AreaLocks`, `Crossing`,
  `Engines`, `Callers`.
- `world.levels`: `LevelMaker`, `LevelLog`, `LevelProperties`, `LogController`.
- `world.intelligence`: the client, decider, properties, turn contexts, dispatch and dispatcher, `WorldServiceToken`;
  `IntelligenceConfig`.
Tests sit in the package of the class they test. `WorldTest` and `TestSupport` (the shared Testcontainers base and
tokens) stay in the root test package, public (members `protected`), for the subclasses in the other packages.

## Contract

### Ports and paths
- HTTP 8080. Resource API under `/api/world/resources` (`scarcity.resource-api.prefix`),
  served by the library's controller (list `?type=`, `/{id}/children`, `/{id}`; paging,
  ETag/304, errors: see the library's AGENTS.md).
- An area with a user's character in it is served as that character's view (docs/resources.md, "What a player sees",
  #1554): `WorldConfig` gives the resource API a store over `shown_resource`. Every other class reads the truth: check
  `SeenAreas.hides` before answering a player about something it names (`OddsController`).
- `GET /api/world/log` (`LogController`): checks the parameters (`area`
  required, `after` >= 0, `limit` >= 1 and clamped to 500, empty `kind` = all;
  400 `{"error"}` otherwise) and reads with world-db's `AreaLogReader`
  (`docs/log.md`, "Reading the log").
- `POST /api/world/intents` (`IntentController`): below.
- `GET /api/world/odds/strike` (`OddsController`; contract: `docs/actions.md`, "Odds"): loads the
  committed area without its lock, in a read-only transaction, and answers with combat's `StrikeOdds`.
- `POST /api/world/games` and `GET /api/world/games/profiles` (`GameController`, #455; contract:
  `docs/resources.md`, "New games"): the body is read strictly with `WorldJson` (400 `{"error"}`), a
  service principal is a 403. `Games` makes the arena (world-seed's `ArenaGame`) from the one random
  source in one transaction: creates every resource, begins the area's log (`LevelLog.start` with the
  arena's `generation` and draws) and refreshes its queue.
- Actuator on **8081** (`management.server.port`, port name `metrics`): `health`
  (liveness/readiness probes enabled; readiness includes `db`) and `prometheus`. Unauthenticated,
  never in a Service or route. Tracing and metrics from `libs/observability`.

### Security
Everything under `/api/world/**` needs `Authorization: Bearer <JWT>` minted by `auth`:
RS256, signature checked against `AUTH_JWKS_URI`, `iss` must be `scarcity-auth`
(`scarcity.world.jwt-issuer`), `exp` checked. Failure: **401, empty body** (with
`WWW-Authenticate`), no redirect, no CSRF, stateless. The JWKS is fetched lazily on the
first token, so startup does not need auth. Known limit: if the JWKS can't be fetched,
Spring Security answers **500** (not 401/503) to requests carrying a token (tested in
`LazyJwksTest`). `sub` names the caller for intents (below).

A **service principal** (such as `orbital`) uses a JWT too: it exchanges its API key at auth's
`POST /api/auth/service-token` for a token with `sub=<principal>` and `kind=service`. World
holds no keys; an `X-Api-Key` header is ignored (so alone it is a 401). A `kind` other than
`service`, `user` or none is a **401** (`SecurityConfig.knownKind`).

### Intents (contract: `docs/actions.md`, "Intents")
`IntentController` reads the body as `IntentRequest` with `WorldJson` (strict:
unknown keys, a missing `entity`, `action` or `params` are 400) and maps the
caller with `Callers`: a JWT with `kind=service` is `Controller.Service(sub)`, any other JWT
is `Controller.User(sub)`, and anything else is an error. `Intents.post` runs one transaction in
a `world.advance` span, and `AreaAdvance.run` does the work:

1. `store.areaOf(entity)` (404 if none), then `AreaLocks.begin(area)`
   (`AreaLock.begin` at the clock's now);
2. `AreaRepository.load`; the entity must be in the area (404);
3. the entity's `controller` must equal the caller (403);
4. `Engine.advance(snapshot, intent, rng, head.nextSeq(), catalogue)`: the
   engine checks `ifVersion` (409), an action in progress (409) and the start
   rules (422);
5. `AreaRepository.commit(head, snapshot, result, null)`: the publisher puts
   the current span's traceparent (`world.area.commit`) on the batch.

Spans (#592): each step of the advance is a child of `world.advance`, through
`Spans` (`libs/observability`): `world.advance.lock` (1), `world.area.load` (2), `world.engine` (4),
`world.area.commit` (5), `world.game.acted`, `world.crossing` (its own lock,
load, `world.crossing.make`, `world.engine.warm-up` and commit), and
`world.advance.tx-commit` (the database commit). Inside `world.engine`, each
intelligence turn is `world.intelligence.turn` (tags `scarcity.principal`,
`scarcity.entity`), with `world.intelligence.context` (the request) and
`world.intelligence.call` (JSON, the HTTP client span, parsing). Time in
`world.engine` outside those is the engine's own. A rejection tags
`scarcity.rejected` on the span it passes through (`RejectionAnswer`, a
`SpanAnswer`); only other exceptions are errors. Name a new step's span `world.<noun>[.<step>]`.

A rejection is an `IntentRejected`, which rolls back: nothing is written, the
head row included. 200 is `{"area", "time", "logSeq", "version"}` (`version`
is the entity's after the advance, null if it was destroyed). Errors are
`{"error": "…"}`. Nothing runs without an intent: there is no scheduler.
Behaviours that can't start are logged as warnings (`AdvanceResult.blocked`).

Randomness: the `RandomGenerator` bean (`WorldApplication`) is the only
source. It is a `SplittableRandom`, which isn't thread-safe; that is fine
while advances of the one area run one at a time under its lock. A second
area needs a generator per area.

Metrics: `world.intents` (counter, tag `outcome`: `ok`, `malformed`,
`unknown_entity`, `not_controlled`, `stale`, `busy`, `invalid`, `error`) and
`world.advance.events` (distribution summary: the `action-start` and
`action-end` entries of one advance).

### Intelligence services (contract: `docs/actions.md`, "Intelligence services")
Each advance first decides these turns itself: `Engines` passes the engine an
`IntelligenceDecider`, which asks the service with the area as the advance
has it (`TurnContexts.of(AreaView, …)`). The advance goes on to the next
player's or npc's turn, so a warm-up is one advance (docs/actions.md, "Game
time"). The decider gives up on three conditions: a failure, a failure of
that principal within `timeout`, or a run past `advance-budget`. The advance
then commits with the turn up, and the outbox below takes it from there.

world POSTs the turns of entities played by a registered intelligence service
(`world.intelligence.services`, `IntelligenceProperties`) to the service's
`/turn` (#373). Every commit of an area (`AreaRepository.commit`) writes or
clears the area's row in world-db's `TurnOutbox` (`turn_outbox`, V16), and an
after-commit hook wakes `TurnDispatcher`, which also polls every `poll`. It
claims due rows with `FOR UPDATE SKIP LOCKED` and a lease, and `TurnDispatch`
then does one turn:
- reads the committed area (no lock);
- builds the context (`TurnContexts`: cells and their walls within `range`, the entities the mob perceives, world-model's `Sight`,
  and the walls of those cells);
- keeps what each mob remembers (docs/actions.md, "Memory"): world-db's `MobMemories` loads an area's (`mob_memory`,
  V26) and saves the changed ones after `AreaRepository.commit`, in its transaction; `AreaMemories` holds them for one advance,
  whose decider reads and changes them, and `IntelligenceDecider.observe` does it for the turn whose intent runs it.
  A mob is sent only the cells it perceives or has seen (`AreaMemories.knows`; `mob_seen_cell`, V27, read for a mob when it first has a
  turn in the advance)
- calls the service with world's own token (`WorldServiceToken`, principal
  `world`, #374; `IntelligenceClient`);
- applies the answer through `Intents.post` as the principal, with `ifVersion`.

A 409 drops the turn. Anything else, a 422 included, is retried with
exponential backoff and jitter, forever. The outbox is a
durable table written in every advance's commit, so a restart loses no turn; there is no startup
sweep over the areas (removed, #342). At startup only the areas a fresh seed created have their
queue refreshed, which offers their first turn.

Metrics: `world.turns.dispatched` (counter, tags `principal` and `outcome`:
`applied`, `stale`, `invalid`, `failed`), `world.turns.waiting` and
`world.turns.oldest` (gauges per principal, refreshed every poll). Each
dispatch has a span, `world.turn.dispatch`, tagged with `scarcity.principal`
and `scarcity.attempt`, with `world.intelligence.context`, `world.intelligence.call`
and the `world.advance` that applies the answer inside it.

### Seed
`world.seed.enabled` (default true; `WORLD_SEED_ENABLED=false` in k8s, #581) turns seeding on: in
production users make every game, so nothing is seeded there.
At startup, an `ApplicationRunner` (`GamesConfig`, after Flyway) calls
world-seed's `Seeder.seed()`: the test area if there is no game yet. The ids,
states and versions are world-seed's (its AGENTS.md). `V3__start_clean` emptied
the tick loop's area, so the deployed world was seeded afresh (#111, #112).
Every dive level is generated (#311), depth 0 by the seeder, the ones below by
`Crossing`, both from the service's one random source; `LevelLog` begins each
one's log with a snapshot holding `generation` and every draw (docs/log.md).
`V11__start_clean` emptied the stored 10 x 8 dive levels; `V13__start_clean` emptied the
stashes of the fixed radius 0.5 (a stash's radius now follows its items' mass).

## Configuration
| env var | default | meaning |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/scarcity` | |
| `SPRING_DATASOURCE_USERNAME` / `_PASSWORD` | `scarcity` / `scarcity` | k8s: from secret `postgres-secrets` |
| `AUTH_JWKS_URI` | `http://localhost:8080/api/auth/.well-known/jwks.json` | k8s: `http://auth:8080/api/auth/.well-known/jwks.json` |
| `SPRING_PROFILES_ACTIVE` | | `k8s`: ECS JSON logs on stdout, graceful shutdown, pool 5 |
| `WORLD_BUILD_SHA` | `unknown` | the git sha of this build (`WorldBuildProperties`, `world.build.sha`), put in each new game's `seed` (docs/resources.md, "Games"). The image sets it from the `GIT_SHA` build arg CI passes |
| `WORLD_RANDOM_SEED` | none: a fresh seed each start, logged | the seed of the one random source (`WorldRandomProperties`); tests set it so generated levels repeat |
| `WORLD_LEVELS_MIN_WIDTH`, `_MAX_WIDTH`, `_MIN_HEIGHT`, `_MAX_HEIGHT`, `_SIDE_MIN`, `_SIDE_MAX` | the full ranges (`LevelShape.Ranges.FULL`: 20 to 72 m, 15 to 54 m, 1.0 to 1.7 times the least cell side, #395) | the ranges a generated level's size and cell side are drawn from (`LevelProperties`, `world.levels`); a test narrows them for small quick levels (diver's `PlaysTheDiveTest`: about 20 x 15 m) |
| `WORLD_INTELLIGENCE_SERVICES_<PRINCIPAL>_BASEURL` / `_RANGE` | none: no service registered | an intelligence service (`world.intelligence.services`); k8s registers `microbe` at `http://microbe:8080`, range 8.0 |
| `AUTH_URL` | `http://localhost:8080` | where world exchanges `WORLD_API_KEY` for its service token; k8s: `http://auth:8080` |
| `WORLD_API_KEY` | | world's service principal key, needed once a service is registered; k8s: `service-api-keys`, key `world`. Never logged |
| `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT`, `OTEL_RESOURCE_ATTRIBUTES`, `MANAGEMENT_TRACING_SAMPLING_PROBABILITY` | | as auth |

Properties: `scarcity.resource-api.prefix=/api/world/resources`,
`scarcity.world.log.snapshot-interval-minutes (60)|retention-hours (24)` (world-db's `LogSettings`,
`docs/log.md`), `scarcity.world.jwt-issuer`,
`scarcity.resource-changes.listen` (false: world only publishes).
No volumes. The container is read-only-fs friendly.

## Database
Schema `world`, Flyway (`locations: classpath:db/world`, `schemas`, `default-schema: world`, `create-schemas: true`).
The migrations are libs/world-db's (`src/main/resources/db/world`, #578); world runs them, and `services/tasks`
uses the schema too (the game sweep).
`V1__resources.sql` is a **copy** of `libs/resource-model/.../db/resource-model/resources.sql`
(never edit a released migration; add a new `V<n>__...` for changes). `V2__area_log.sql`
holds world-db's log tables. `V3__start_clean.sql` empties the tables once (the clean start). The library's `resources`
table is unqualified, so the Hikari pool sets `spring.datasource.hikari.schema=world`
(search_path); without it the store can't find the table. Never read another service's schema.
`libs/world-db` and `libs/world-seed` run their tests against these migration files as they are (their `modules.yaml`
`paths` include this directory), so a new migration also rebuilds those libraries.

## Decisions
- Seeding is an `ApplicationRunner` (after Flyway); a concurrent replica seeding at the same
  time loses on the primary key and is ignored (world-seed).
- World runs two replicas with RollingUpdate (#381). Safe because an area's advances run under its
  log head's row lock, the turn outbox is claimed with `SKIP LOCKED`, seeding is
  race-tested (`FreshSeedTest`), and the random source is
  `LockedRandom` (a `SplittableRandom` behind one lock; draws from concurrent requests interleave,
  each still recorded). Per-pod state is only `IntelligenceDecider`'s backoff and the dispatcher gauges.
- Observability package copied from auth with only the package name changed (shared lib: #22).
  The advance's span is a Micrometer `Tracer` span (JDBC spans are dropped inside it by
  the "only inside an observation" rule copied from auth; fine, one span per advance).
- Security: custom `JwtDecoder` (Nimbus, `withJwkSetUri`, `JwtValidators.createDefaultWithIssuer`),
  `anyRequest().permitAll()` outside `/api/world/**` because nothing else is served on 8080.
- The 403 check is the service's, not the engine's: who the caller is is an HTTP matter.

## Run locally
```
docker run -d --name world-pg -p 5432:5432 -e POSTGRES_DB=scarcity -e POSTGRES_USER=scarcity -e POSTGRES_PASSWORD=scarcity postgres:18.6
mvn -B -f ../../pom.xml -pl services/world -am spring-boot:run
```
Point `AUTH_JWKS_URI` at a running auth (it defaults to localhost:8080, which is world itself;
run world with `SERVER_PORT=8082`) and get a token from `POST /api/auth/login`.

## Tests
`mvn -B -f ../../pom.xml -pl services/world -am verify` (Testcontainers postgres:18.6, needs
Docker). This suite is the HTTP and wiring layer; the engine and the database
rules are tested in the libs. `WorldTest` is the shared base (one Spring
context, a JWKS HTTP server from `TestSupport`, the test area truncated and
re-seeded before each test, every published batch collected).
- `IntentApiTest`: a 200 with its body and metrics; one batch with the
  `logSeq` and a traceparent, and the log `snapshot` → `intent` →
  `action-start`; every status (400, 401, 403, 404, 409 stale and busy, 422)
  writes nothing; two concurrent intents on one version give 200 and 409; a
  service principal only for what it controls; nothing advances for 2 s without intents. The user-controlled
  entity is test-inserted (`HERO`).
- `ResourceApiTest`: JWT enforcement (no token, junk, wrong key, wrong issuer,
  expired), the seeded area with ETag/304, actuator on the management port.
- `LogApiTest`: paging, `kind`, the 500 clamp, bad parameters, an unknown area.
- `ServiceTokenTest`: a `kind=service` token posts for its own entity, is logged as the
  service and reads; another principal's or a user's entity is 403; a user token whose
  `sub` is `orbital` isn't the service; an unknown `kind` and a bare `X-Api-Key` are 401.
  `TestSupport.serviceToken` mints them as auth does.
- `LazyJwksTest`: starts with an unreachable JWKS.

## Open follow-ups
- Map a JWKS fetch failure to 503 instead of 500.
- No ECS-logging test (auth has one in a separate JVM); checked by running the image with the k8s profile.
