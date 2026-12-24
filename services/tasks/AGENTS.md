# AGENTS.md: services/tasks

Scheduled jobs over the world schema, one run per k8s CronJob run: the app starts, runs
every task once and exits. Read [`docs/games.md`](../../docs/games.md), "Game status".

## Rules
- A new job is one new `Task` bean. `run()` does it once and returns an `Outcome`; a
  failed item is counted, not thrown. `TaskRun` runs each task whatever the others did,
  and exits 1 when any of them failed.
- Every task must be **safe to run twice and to overlap a world advance**: lock the game's
  row (`GameActivity.lock`) and read its state again under the lock before writing. A
  failed run isn't retried; the next one carries on.
- One transaction per game, or per area deleted, so a run cut short loses nothing.
- The sweep runs before the archiver (`@Order`). A game that closes has its turns cleared
  from the turn outbox in the same transaction.
- The archiver marks a game archived before it deletes its areas, one at a time, until
  `tasks.archive.budget` is spent. The budget must stay under the CronJob's
  `activeDeadlineSeconds`. The game row stays.

## Database
The world schema belongs to [`libs/world-db`](../../libs/world-db/AGENTS.md). `world` runs
its migrations; tasks never does, and has no Flyway on its runtime classpath. Hikari sets
`schema: world` because the store's table names are unqualified. Write through
`ResourceStore` and world-db's classes, never with SQL that repeats their rules.

## Observability
There is no metrics endpoint: a run is too short to scrape. The counts are log lines, one
per task, and a failed run is a failed Job.
