# AGENTS.md: services/chat

The chat rooms, one per game. Contract: [`docs/chat.md`](../../docs/chat.md). It publishes only through
[`libs/resource-model`](../../libs/resource-model/AGENTS.md) and holds no socket: `subscriptions` delivers.

- **A message's text is in no log line, span or metric.** Spring MVC and Jackson quote bodies in debug logs and
  errors, so the controller reads the body itself, and records holding text leave it out of `toString`.
- A game is one that `world` shows the caller (`GameDirectory`, which remembers those found). Ask before any
  database work, so no transaction waits on world.
- The limit is counted in `revisions` under an advisory lock on the user, so it holds over pods and parallel requests.
- A message changes only under its row's lock, and is read after the lock is taken, in a statement of its own.
- Times are the database's `statement_timestamp()`, never a pod's clock.
- A `NOTIFY` payload is under 8000 bytes: keep the longest text's frame within it.
