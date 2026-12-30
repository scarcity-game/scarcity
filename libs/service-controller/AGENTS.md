# AGENTS.md: libs/service-controller

What every service that plays entities shares, as Spring auto-configuration: being
told a turn, drawing one of its choices, answering with an intent. Contract:
`docs/actions.md` ("Controllers", "Intents", "Turns", "Intelligence services") and
`docs/websocket.md`.

## Modes
`controller.mode` picks one per service:
- **`socket`** (the default): the service exchanges its API key for a token, hears
  its turns on a WebSocket to subscriptions, reads the area from world and posts the
  intent. **Run one replica per principal**: a second would be told the same turns.
- **`endpoint`** (an intelligence service): world POSTs each turn to `/turn` and
  takes the answer. No key, no socket, no calls out. Any replica can answer any turn.

Settings are in `CommonProperties`, `ControllerProperties` (socket) and
`EndpointProperties`; each mode's are validated only when it is on.
`spring-security-oauth2-jose` is optional here, so socket services don't get Spring
Security.

## Choices
- One `@Component` implementing `Choice`, with a weight in `controller.weights`.
  Nothing branches on a choice's name.
- **A choice sees only its `Situation`**: no calls out, and no state kept between
  turns. What it must remember goes with the plan (`Plan.withMind`, endpoint mode
  only) and comes back in `situation.memory()`.
- Work shared by several choices may be kept for that one `Situation`, as
  `libs/hunting` does.
- **A mob's choices go through `Slumber`** (`unless`), and its `choice()` is one of
  them, so that `sleep` is the only one feasible when it falls asleep. Every answer has
  to carry `Slumber.awake`'s mind, or the mob never sleeps.
- Movement choices check their step with `Situation.clearStep`; fighting ones find their foe
  with `Hostiles`. In socket mode the faction relations are the standard ones, not the
  game's.

## A turn
1. **Every eligible choice plans first**: those the entity can take, by its `actions` or by what
   it wears or carries, with a weight above 0. Each gives an action, or says why it isn't feasible.
2. One feasible choice is drawn by weight, times what its plan is worth this turn
   (`Plan.withWorth`; 1 unless it says).
3. The intent's `reported` holds the feasible choices, and why the others weren't.
   **No draw is reported.**

**The fallback wait.** Turns are strictly ordered, so an entity whose controller says
nothing stalls its whole area. When nothing is feasible, the answer is a `wait` of
`controller.fallback-wait`; in socket mode also when world refuses the drawn intent
with a 422. An entity whose actions lack `wait` has no answer (`unavailable`, 422 from
an endpoint). Nothing is benched: the next turn plans and draws afresh.

## Socket mode
- With no `controller.area` the service subscribes to the turn feed: its turns in
  every area.
- subscriptions repeats a turn until it is played, and that repeat is the only retry.
  `ok`, `fallback`, `conflict`, `stale` and `resting` settle a turn; after any other
  outcome the next repeat plays it again.
- A turn whose version is behind the entity's is still played if the area says the
  entity is up. Otherwise a stale frame would stall the area for good.
- There is no re-auth on an open socket. When its token is due for renewal a second
  socket opens, and the first closes once the second is subscribed.
- `TurnGate` may rest a turn and `TurnDelay` may delay it. Both are optional beans.

## The turn endpoint
Only a token from auth with `kind=service` and `sub=world` may call it; anyone else's
gets 403. A wall whose cell wasn't sent is dropped, not an error.

**Never log an API key or a token**, in either mode.

## Adding an intelligence service
1. A module `services/<name>`, as `services/microbe`: pom, Dockerfile, entries in
   `modules.yaml` and `config/docker/maven-deps.Dockerfile`, a k8s directory. Depend on
   `service-controller`, `observability`, `spring-boot-starter-validation` and
   `spring-security-oauth2-jose`; in test scope on this module's test jar.
2. Its choices.
3. `application.yml`: `controller.mode: endpoint`, `principal`, `jwk-set-uri` and
   `weights`. Leave `seed` unset in the cluster, or replicas repeat each other's draws.
4. k8s: at least 2 replicas, `maxUnavailable: 0`, a readiness probe, and a Service on
   8080.
5. Tell world the principal's base URL (`docs/actions.md`, "Intelligence services").
6. Test `POST /turn` with real tokens from `TestJwks`, as `MicrobeAppTest` does.
