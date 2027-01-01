# AGENTS.md: libs/resource-model

The resource store, change notifications and the read-only resource API, as Spring
auto-configuration, and raw payloads on named channels. Contract: `docs/resources.md`. The resource classes themselves
are in `libs/world-model`.

- **Never call `pg_notify` or `LISTEN` yourself, do version arithmetic, or write a
  resource controller.** This library is the only place for them.
- **Write and publish in one transaction, yours.** The store opens none, and
  nothing enforces that you did. Notifications go out on commit.
- For several children of one parent use `applyChildren`: one version bump, and it
  checks everything before it writes. A loop of `create` or `delete` bumps the
  parent each time.
- A row's children are matched by `parent_id BETWEEN r.id AND r.id`. Don't turn
  it back into `=`: with a few big areas the planner then scans the table once per
  row returned, fresh statistics or not.
- A created resource starts at version 1, but one that already has an id and a
  version keeps it, so an entity that changes area continues its sequence.
- Notifications sent while a subscriber is disconnected are lost, and nothing
  tells it to resync. Consumers find gaps with the version checks.
- Only `BatchTracing` may touch `io.micrometer.tracing`: it is an optional
  dependency.
- The resource API makes no JWT checks. The service secures it.
- `src/test/resources/golden/version-checksums.json` is shared with `clients/web`'s
  tests. Change both sides together.

## Named channels
- Besides areas' batches: `ChannelPublisher` and `ChangeSubscriber.subscribe` carry raw payloads, under
  Postgres's 8000 bytes, on a `Channel` whose name can't be an area's.
- A service with no resources excludes `ResourceModelAutoConfiguration` and `ResourceApiAutoConfiguration`;
  publishing on named channels stays.

## Wiring in a service
1. Depend on `resource-model`, and add `libs/resource-model` to the service's
   `paths` in `modules.yaml`. `spring-boot-starter-webmvc` and `micrometer-tracing`
   are optional here: bring your own.
2. Copy `src/main/resources/db/resource-model/resources.sql` into the service's own
   Flyway migration. The table is unqualified, so it lives in the service's schema.
3. Set the properties you need:
   - `scarcity.resource-api.prefix`: where the controller is mounted (default
     `/resources`).
   - `scarcity.resource-changes.listen`: `true` makes a `ChangeSubscriber` (default
     `false`).
   - `scarcity.resource-changes.url`, `.username`, `.password`: its own connection.
     Without a URL it copies a Hikari data source's settings; from any other data
     source it takes one connection and never returns it.
