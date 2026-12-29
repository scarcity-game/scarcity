# AGENTS.md: services/world

The game service: HTTP, security and wiring over the world libs. It serves the
resource, log, intents, go, rest, odds, sheet, way, where, games and scores APIs and calls the intelligence services.
The game's rules live in the libs, so read the `AGENTS.md` of the one you need:
[`world-model`](../../libs/world-model/AGENTS.md),
[`world-engine`](../../libs/world-engine/AGENTS.md),
[`world-db`](../../libs/world-db/AGENTS.md),
[`world-seed`](../../libs/world-seed/AGENTS.md),
[`resource-model`](../../libs/resource-model/AGENTS.md).

Contracts: [`docs/resources.md`](../../docs/resources.md) (resource API),
[`docs/games.md`](../../docs/games.md) (new games, abandon, status, high scores),
[`docs/actions.md`](../../docs/actions.md) (intents, walks, rests, odds, sheet, ways, where an entity is, intelligence services),
[`docs/log.md`](../../docs/log.md) (log API).

## Rules
- A class is `public` only because another package uses it.
- An intent is one advance in one transaction (`Intents`), its crossings
  included. A rejection rolls back: nothing is written, not even the log head.
- Game time passes only when an intent arrives. There is no scheduler and no
  startup sweep over the areas.
- The `RandomGenerator` bean is the only source of the game's draws. It is a
  `LockedRandom` because `SplittableRandom` isn't thread-safe and requests on
  different areas draw at once; their draws interleave. Never make a second source.
- Whether the caller controls the entity (403) is checked here, not in the engine:
  who is calling is an HTTP matter.
- **Never tell a player what their character can't see.** The resource and log APIs
  read the character's view (`docs/resources.md`, "What a player sees"); every
  other class reads the truth. Answer from `AreaReader.shownWith`, as
  `Walks`, `Rests` and `WayController` do, or check `SeenAreas.hides` for an entity the caller names,
  as `OddsController` does.
- A new step of the advance gets a span through `Spans`
  (`libs/observability`), named `world.<noun>[.<step>]`. A rejection is an answer,
  not an error: it tags the span `scarcity.rejected`.

## Security
- Everything under `/api/world/**` needs a JWT from `auth`; a missing or bad one
  is a bare `401`. A `kind` other than `service`, `user` or none is a `401` too.
- The JWKS is fetched on the first token, so startup doesn't need auth. Known
  limit: while it can't be fetched, a request with a token gets `500`, not `503`.
- world checks no API keys: a service exchanges its key at auth.

## Intelligence services
- `world.intelligence.services` maps a principal to its URL and range
  (`WORLD_INTELLIGENCE_SERVICES_<PRINCIPAL>_BASEURL` and `_RANGE`). A principal
  that isn't registered gets `turn` frames instead. Registering any needs
  `WORLD_API_KEY`.
- An advance asks the service for these turns itself, with the area locked, and
  goes on to the next player's or npc's turn. It stops and commits with the turn
  still up when the service fails, failed within the last `timeout`, or the
  advance has run past `advance-budget`, so no advance holds its lock for long.
- The turn left up is in `turn_outbox`, a row written in the advance's own commit,
  so a restart loses no turn. `TurnDispatcher` claims due rows and asks with no lock
  held; `ifVersion` turns a lost race into a stale turn.
- When a dispatched answer is refused as invalid (422), or the service or world
  fails, the turn is retried with backoff, forever. Every other rejection drops it.
- A stuck turn (`docs/actions.md`) is logged as an error once, when it becomes stuck;
  after that only every 10th attempt logs a warning, as for a service that is down.
  Its reason and params stay in the log and traces: never in an answer to a client.

## Two replicas
Safe because an area's advances run under its log head's row lock, outbox rows are
claimed with `SKIP LOCKED` and a lease, and a concurrent seed loses on the primary
key and is ignored. Keep it so: a pod may hold only state that is safe to
lose, such as the decider's note of which service just failed.

## Database
- world runs the Flyway migrations of schema `world`, which are
  `libs/world-db`'s (`src/main/resources/db/world`); `services/tasks` uses the
  schema too. Never edit a released migration: add a new one.
- `V1__resources.sql` is a copy of `libs/resource-model`'s `resources.sql`, so a
  change to that table needs a new migration in `libs/world-db` too.
- The library's table name is unqualified, so Hikari sets `schema: world`; without
  it the store can't find its table.

## Seeding
With `world.seed.enabled` the test area and a dive game are made at startup when
missing. It is off in k8s, where users make every game.

Build and test, from this directory (needs Docker):
`mvn -B -f ../../pom.xml -pl services/world -am verify`. The suite covers HTTP and
wiring; test engine and database rules in the libs.
