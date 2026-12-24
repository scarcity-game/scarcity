# clients/web-acceptance-tests: module agent notes

**Kind:** test · **Stack:** Node 24, TypeScript, Playwright (Chromium only), docker
compose · **Deploys:** nothing · **Tests:** `clients/web` through the browser,
against `services/auth`

## Purpose
End-to-end tests on a local stack routed like production. They catch what unit
tests with a stubbed `fetch` can't: the Gateway's routing, the client's nginx,
the real auth API and its errors, reloads and redirects. How to run and debug
them: [`README.md`](README.md).

This module only **reads** the others. If a test needs a change in `clients/web`
or `services/auth` (a stable locator, say), report it to the root agent.

## The stack
- `npm test` (`scripts/run.sh`) is the single entry point, locally and in CI. It
  always tears the stack down.
- `stack/gateway.conf` stands in for `k8s-resources/platform/httproute.yaml`, but
  routes only `/api/auth` and the client. **A test that needs another service adds
  the service to `stack/compose.yaml` and its route to `gateway.conf`** (exact
  path and prefix, as a PathPrefix matches whole segments), and its build cache to
  `stack/compose.cache-gha.yaml`.
- **Never `--pull`**, `pull_policy: always` or `docker compose pull`: on the
  maintainer's Mac they open macOS permission dialogs.
- Only the gateway is published, on loopback. Everything is throwaway: test
  credentials, a database on tmpfs, an ephemeral JWT key.
- Playwright is pinned to the version `clients/web` uses.

## Writing tests
- Each test makes its own user with `uniqueUsername()`: tests run in parallel
  against one database.
- Use accessible locators, `getByLabel` with `exact: true` ("Password" also
  matches "Confirm password"). Scope header controls to the `Account` navigation.
- Set up through the API (`createUser`) unless the UI path is what is tested.
- Assert on text the user sees from the real server.
