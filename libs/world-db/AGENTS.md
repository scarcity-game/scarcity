# AGENTS.md: libs/world-db

Loads an area into model objects, commits its advance, and owns the world schema.
Contract: `docs/resources.md` ("Versions", "Change notifications over Postgres
`LISTEN/NOTIFY`") and `docs/log.md`. No Spring beans: classes take their
collaborators in constructors.

**One advance is one transaction, the caller's.** No method here starts one:

    AreaHead head = areaLock.begin(areaId, now);
    AreaSnapshot snapshot = areaRepository.load(areaId);
    AdvanceResult result = new Engine(catalogue).advance(snapshot, intent, rng, head.nextSeq());
    areaRepository.commit(head, snapshot, result, traceparent);

- **Take the lock first.** `AreaLock` locks the area's `area_log_head` row, so
  advances of one area run one at a time and its log has no gaps. A wait shows up
  at `begin`.
- **The engine owns the versions.** A store that writes another one means someone
  wrote the area without its lock: `IllegalStateException`, and the transaction
  fails.
- Each resource is written once. An entity whose items changed is written with
  them, in one version bump.
- `commit` also publishes the batch, appends the log, prunes it after a snapshot,
  offers the area's turn to `TurnOutbox`, and adds to the game's totals. A crossing commits without
  publishing and calls `publishReload` for the area arrived in.
- An area with a user's living character in it is published and logged as that
  character's view (`docs/resources.md`, "What a player sees"; `ShownAreas`). A
  change written outside `commit` doesn't reach the view.
- A game's status is only written through `GameStatuses`, which also records it as a
  notable event of the game.
- Batches go through `ChangePublisher`; never call `pg_notify`.
- A pruned log seq has no root in the snapshot. The engine treats it as its own.

## Migrations
They are in `src/main/resources/db/world`. `services/world` runs them at startup;
other users of the schema only read and write it. **Never edit a released one.**
`V1` began as a copy of `libs/resource-model`'s `resources.sql`, so a change there
needs a new migration here.

Tests commit for real, because `NOTIFY` is delivered only on commit. Each test
seeds its own `Room`.
