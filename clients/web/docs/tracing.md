# clients/web: browser tracing

Read when changing `src/tracing/`, an OTel dependency or what the browser sends to
`/otlp`. How the SDK is set up is in the comments of `src/tracing/sdk.ts`.

- **Privacy:** spans leave over a public endpoint, so `ScrubbingSpanProcessor`
  (`scrub.ts`) keeps only an attribute allowlist and drops events' attributes and status
  messages. A page URL becomes its route pattern and an API URL
  `/api/<service>/*`, because paths may hold ids. Never record a username, user
  id, body, header, query string or error message. A span that can't be scrubbed
  isn't exported.
- **What is traced:** same-origin `/api` and `/api/...` fetches (whole segment),
  document load and route changes. Only those fetches carry a `traceparent`, and never
  to another origin. WebSocket frames are not traced.
- **Context follows synchronous calls only**, so each fetch is the root of its own
  trace: a login is two.
- **Never in the app's way:** the SDK is a lazy chunk loaded after React mounts,
  and a failure leaves `fetch` untouched. The price: requests made before it loads (the
  session check on a page load) are untraced. Early route changes are buffered.
- **Rate limit:** all clients share one limit on `/otlp`. Hence the batching, the
  short exporter timeout and `CooldownExporter`, which drops exports for a while
  after a failure. Spans are dropped, never queued for later.
- **Versions:** the OTel packages are pinned exactly, and `overrides` in
  `package.json` keeps the transitive ones in step. Bump both together, and avoid
  a release published the same day.
- **Tests** run the real `initTracing` with an in-memory exporter. Order matters:
  stub `fetch`, init, shut down in `afterEach`. Traced requests reach the stub with
  absolute URLs, so mock keys are `${origin}/api/...`. `vite.config.ts` makes the
  OTel packages resolve to their browser code in tests; keep that.
- **The acceptance stack** has no `/otlp` route, so it builds the client with
  `SCARCITY_TRACING=off`.
- **Known limits:** no sampling (add a ratio sampler if the rate limit bites); the
  cooldown is per tab.
