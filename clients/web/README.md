# Scarcity web client

The browser client for [Scarcity](../../README.md), an online turn-based
roguelike. It renders game state and sends player intents; the server decides all
outcomes. React, TypeScript and Vite, served in production as static files by
nginx. It is made for desktop browsers, in a window of at least 1280x640.

Rules for changing it are in [`AGENTS.md`](AGENTS.md); the screens are listed in
[`src/routes.tsx`](src/routes.tsx).

## Develop

Node 24 (see `.nvmrc`):

```bash
nvm use
npm ci
npm run dev
```

The dev server is on <http://localhost:5173>. It proxies `/api` to
`http://localhost:8080`, where a locally run service listens; to log in, run
`services/auth` there (see [its README](../../services/auth/README.md)). With
services on ports of their own:

```bash
SCARCITY_API_TARGET=http://localhost:8081 \
VITE_WORLD_PROXY=http://localhost:8082 \
VITE_CHAT_PROXY=http://localhost:8084 \
VITE_SUBSCRIPTIONS_PROXY=http://localhost:8083 \
npm run dev
```

To send traces to a local collector (off in dev by default):

```bash
SCARCITY_TRACING=on SCARCITY_OTLP_TARGET=http://localhost:4318 npm run dev
```

Every variable is in `AGENTS.md`, "Configuration".

## Check

```bash
npm run lint        # ESLint and Prettier
npm test            # Vitest once, in jsdom; needs no service
npm run test:watch
npm run build       # type-checks everything, tests included, then writes dist/
```

CI runs lint, test and build. Pictures for a PR:
[`screenshots/README.md`](screenshots/README.md).

## Docker

The build context is the **repo root**, because the client bundles
`content/sprites`. Run it from there, with the production settings (read-only
root filesystem, `/tmp` the only writable path):

```bash
docker build -f clients/web/Dockerfile -t scarcity-client-web:dev .
docker run --rm -p 18080:8080 \
  --read-only \
  --tmpfs /tmp \
  --cap-drop ALL \
  --security-opt no-new-privileges \
  --user 101:101 \
  scarcity-client-web:dev
```

<http://localhost:18080/> serves the app and `/health` returns `200 ok`. `/api`
is 404 here: in production the Gateway routes it to the services.
