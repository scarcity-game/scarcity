# AGENTS.md: libs/service-controller

What every intelligence service shares, as Spring auto-configuration: being
told a turn, drawing one of its choices, answering with an intent. Contract:
`docs/actions.md` ("Controllers", "Intents", "Turns", "Intelligence services").

world POSTs each turn to `/turn` and takes the answer. The service has no key, no
socket and calls nobody, so any replica can answer any turn. Settings are in
`CommonProperties` and `EndpointProperties`.

## Choices
- One `@Component` implementing `Choice`, with a weight in `controller.weights`.
  Nothing branches on a choice's name.
- **A choice sees only its `Situation`**: no calls out, and no state kept between
  turns. What it must remember goes with the plan (`Plan.withMind`) and comes
  back in `situation.memory()`.
- **An intelligence service writes no choices.** It declares an `Intelligence`
  ([`libs/behaviour`](../behaviour/AGENTS.md)), which gives one for each action.
- Movement choices check their step with `Situation.clearStep`; fighting ones find their foe
  with `Hostiles`.

## A turn
1. **Every eligible choice plans first**: those the entity can take, by its `actions` or by what
   it wears or carries, with a weight above 0. Each gives an action, or says why it isn't feasible.
2. One feasible choice is drawn by weight, times what its plan is worth this turn
   (`Plan.withWorth`; 1 unless it says).
3. The intent's `reported` holds the feasible choices, and why the others weren't.
   **No draw is reported.**

**The fallback wait.** Turns are strictly ordered, so an entity whose controller says
nothing stalls its whole area. When nothing is feasible, the answer is a `wait` of
`controller.fallback-wait`. An entity whose actions lack `wait` has no answer
(`unavailable`, a 422). Nothing is benched: the next turn plans and draws afresh.

## The turn endpoint
Only a token from auth with `kind=service` and `sub=world` may call it; anyone else's
gets 403. A wall whose cell wasn't sent is dropped, not an error.

**Never log a token.**

## Adding an intelligence service
1. A module `services/<name>`, as `services/microbe`: pom, Dockerfile, entries in
   `modules.yaml` and `config/docker/maven-deps.Dockerfile`, a k8s directory. Depend on
   `service-controller`, `behaviour`, `observability` and `spring-boot-starter-validation`; in test scope
   on the test jars of this module and of `behaviour`.
2. Its `Intelligence` bean: which behaviours it has, in what order.
3. `application.yml`: `controller.principal`, `jwk-set-uri`, `weights`
   and `behaviours`. Leave `seed` unset in the cluster, or replicas repeat each other's draws.
4. k8s: at least 2 replicas, `maxUnavailable: 0`, a readiness probe, and a Service on
   8080.
5. Tell world the principal's base URL (`docs/actions.md`, "Intelligence services").
6. Test `POST /turn` with real tokens from `TestJwks`, as `MicrobeAppTest` does.
