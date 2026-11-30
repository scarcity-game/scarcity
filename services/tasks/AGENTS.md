# AGENTS.md: services/tasks

Scheduled jobs over the world schema, one run per k8s CronJob run (#578).
Read `docs/resources.md` ("Game status") and the `docs/decisions.md` entry
"scheduled jobs run in `tasks`".

## Shape
- `TasksApplication`: Spring Boot with no web server
  (`spring.main.web-application-type: none`); `main` exits with
  `SpringApplication.exit`, so the code `TaskRun` gives is the process's.
- `Task`: one job. `run()` does it once and returns an `Outcome(changed,
  failed)`; a failed item is counted, not thrown.
- `TaskRun`: an `ApplicationRunner` that runs every `Task` bean once, in
  turn, each whatever the others did, and logs one line per task. The exit
  code is 1 when any task failed on an item or threw.
- `GameSweep`: the game sweep (#503), moved from world. Each playable game
  whose status `Game.swept` changes is written in its own transaction, under
  `GameActivity.lock`, its activity read again; a closed game's turns are
  cleared (`TurnOutbox.none(jdbc).clearGame`). `GameSweepProperties`
  (`tasks.games`): `idle-after`, `close-after`.

A new job is one new `Task` bean, safe to run twice and to overlap a world
advance (take the game row's lock as the sweep does).

## Database
The world schema of `libs/world-db`, which owns its migrations
(`db/world`). `world` runs Flyway; tasks never does and has no Flyway on
its runtime classpath. Hikari sets `schema: world` (the store's tables are
unqualified). Write through `ResourceStore` and world-db's classes, never
with SQL that repeats their rules.

## Observability
Tracing and ECS logs from `libs/observability`. No metrics endpoint: a run
is too short to scrape, so the counts are the log lines, and a failed run is
a failed Job in the CronJob's history.

## Tests
`GameSweepTest` (Testcontainers): Postgres with the world schema made by
Flyway from `classpath:db/world`, as world makes it; the Spring context
starts the app, whose own run sweeps the empty schema. `TaskRunTest`: the
exit code and that every task runs.
