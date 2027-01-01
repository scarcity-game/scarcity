<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/brand/banner-dark.svg">
  <img alt="Scarcity" src="docs/brand/banner-light.svg">
</picture>

# Scarcity

An online, turn-based, permadeath roguelike in the tradition of
[Dungeon Crawl Stone Soup](https://github.com/crawl/crawl). It has procedurally
generated areas, items and structure, and every action costs time.

Live at **https://scarcity.pessimistic-it.com**.

## How it differs from DCSS

| | DCSS | Scarcity |
|---|---|---|
| Numbers | Integers, grid squares | Floats for most values: positions, distances, stats, HP, probabilities |
| Play | Offline or online | **Online only.** Clients (browser or desktop) need a connection to the central server |
| Information | Terse ("1-5 damage") | **Information dense.** Detailed play logs, and the exact distributions behind every roll ("Gaussian, μ=4.2, truncated to [1, 5)") |

What it shares with DCSS: procedural generation, turns, permadeath, and actions
that take varying amounts of time.

### Future ideas
- **Wall-clock turns.** In-game time is pinned to real time. If you haven't picked an action when your turn comes, you lose it.
- **Shared worlds.** Multiple players in one world.

## Repository layout

This is a monorepo. Each top-level group holds **modules**. A module is a library, a content pack, a service or a client.

```
services/      independently deployed microservices (Java 25 / Spring Boot 4 by default)
  auth/        users, bcrypt passwords, JWT minting + JWKS
  chat/        player chat (OOC)
libs/          shared libraries (e.g. the game rules, area generation, the resource model)
content/       art and other content (the sprites)
clients/       game clients
  web/         React + Vite browser client, for desktop
k8s-resources/ Kubernetes manifests for everything deployed (namespace `scarcity`)
modules.yaml   module registry: CI builds, tests, and deploys what is listed here
AGENTS.md      how humans and agents work in this repo; start here
docs/          cross-module contracts and the reasons behind them
```

## Architecture in one paragraph

Services are microservices that share the `scarcity` Kubernetes namespace.
They talk to each other over plain HTTP. When a user starts an action, each
call carries that user's JWT. `auth` mints the JWTs (RS256) and publishes a
JWKS so other services can verify them without calling back. Every game object
is a **resource**: it has an id, a kind and a version, and it may contain other
resources (game → area → entity → item). Clients load an area over REST, then
subscribe to it over a WebSocket that carries each change. Versions and a
checksum tell a client when it missed something and should read it again.
Persistence is Postgres, backed up nightly. See
[AGENTS.md](AGENTS.md) for the rules, [docs/resources.md](docs/resources.md)
and [docs/websocket.md](docs/websocket.md) for the contracts, and
[docs/decisions.md](docs/decisions.md) for why.

## Local development

Prerequisites: JDK 25, Maven 3.9+, Node 24, Docker with the Compose plugin
(Testcontainers, local Postgres, the e2e stack).

**macOS + Docker Desktop:** point Testcontainers at the socket directly.
Otherwise it probes Docker Desktop's app container and macOS shows
"iTerm would like to access data from other apps" on every test run.

```bash
echo "docker.host=unix://$HOME/.docker/run/docker.sock" >> ~/.testcontainers.properties
```

Maven must run on JDK 25: check with `mvn -v`. If it picks another JDK
(brew's `mvn` may), point `JAVA_HOME` at a JDK 25 in your shell profile:

```bash
# macOS
export JAVA_HOME="$(/usr/libexec/java_home -v 25)"
# Fedora / RHEL
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk
# Debian / Ubuntu
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
```

The commands in the module docs assume this is done.

```bash
# all Java modules
mvn -ntp -q verify

# a single service
mvn -pl services/auth -am spring-boot:run

# web client (proxies /api to localhost:8080)
cd clients/web
npm ci
npm run dev
```

## Deployment

Every push to `main` runs [.github/workflows/ci.yaml](.github/workflows/ci.yaml).
It builds and tests the modules in `modules.yaml` that changed, pushes images to
`ghcr.io/scarcity-game/scarcity-<module>`, and applies `k8s-resources/` with
kustomize. Pull requests run the build and tests only. See
[k8s-resources/README.md](k8s-resources/README.md) for how a module registers a
deployment.
