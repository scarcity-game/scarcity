# AGENTS.md: working in the Scarcity monorepo

The rules for every agent (and human) in this repo. Read this file and the
`AGENTS.md` of the module you work in. Then read **only the sections your task
needs** of the contracts:

|if the task touches|read|
|---|---|
|the shape, versions or change notifications of any resource|[`docs/resources.md`](docs/resources.md)|
|creatures: attributes, hp, skills, factions, corpses, appearance|[`docs/creatures.md`](docs/creatures.md)|
|areas: walls, cells, stairs, materials, what lives and lies on a floor|[`docs/areas.md`](docs/areas.md)|
|games: status, making new ones|[`docs/games.md`](docs/games.md)|
|items, equipment, weapons, armour|[`docs/items.md`](docs/items.md)|
|game time, turns, intents, intelligence services|[`docs/actions.md`](docs/actions.md)|
|an action's or effect's rules|[`docs/action-types.md`](docs/action-types.md)|
|the area log, or writing game state|[`docs/log.md`](docs/log.md)|
|the subscription WebSocket|[`docs/websocket.md`](docs/websocket.md)|
|player chat (OOC)|[`docs/chat.md`](docs/chat.md)|
|names, tone or art|[`docs/setting.md`](docs/setting.md)|
|deployment|[`k8s-resources/README.md`](k8s-resources/README.md)|
|changing a rule whose reason isn't clear|[`docs/decisions.md`](docs/decisions.md)|

## The game, in brief
Scarcity is an online-only, turn-based, permadeath roguelike in the tradition
of DCSS: procedurally generated areas and items, and actions that take game
time.
- **Floats, not integers.** Positions, distances, stats, HP and probabilities
  are floating point. Don't quantise to a grid unless a module says so. The
  back end never rounds a value: only the client does, for display, and it
  shows the exact value on hover.
- **Online only.** All game state lives on the server. Clients render and send
  intents; they never decide outcomes.
- **Information dense.** A strike's hit and damage draws are logged with their
  exact distribution, parameters and result, and shown to players. Never
  summarise a distribution as "1-5".
- **Game time passes only when someone acts.** Keep the design open for
  several players in a shared world.

## How work is done
- **The human** selects the work, answers questions, and approves or rejects
  PRs. **Agents** do the rest: change and push, open the PR, ask what the human
  has to decide, and keep the PR's state (below) true.
- **Complicated work** (design decisions, several modules, contracts, auth or
  secrets) is done by the **root agent** that talks to the human, in the main
  checkout, on one branch per ticket, so the human can review in their IDE.
- **Smaller work** goes to one **developer** subagent
  (`.claude/agents/developer.md`) in its own worktree
  (`isolation: "worktree"`), from code to auto-merge.
  The root agent doesn't rerun its tests or review its diff.
- Every agent role pins `model: sonnet`; don't pass another model unless the
  human asks.
- **Every change is a PR**, and a merge to `main` deploys it. Its state tells
  the human what it needs from them:
  - **Draft:** work in progress; nothing.
  - **Ready, auto-merge off:** answers. The agent can't finish without them;
    ask them directly too, not only in the description.
  - **Ready, auto-merge on** (squash): a review. It is finished: no open
    question, no unanswered comment, tests run, CI green (the job `ci`), base
    `main`. The human's approval merges it.
  - **Marking a PR ready includes assigning it to the human**, whichever of the
    two it is: `gh pr edit <n> --add-assignee AndreasChristianson`.
- Keep the state true: turn auto-merge off while you work on a review comment
  or have a new question, and back to draft if much is left to do.
  - GitHub keeps an approval when new commits are pushed. Before pushing a
    change to an approved PR, beyond resolving conflicts, turn auto-merge off,
    and leave it off until the human has reviewed the change.
  - Never approve a PR, bypass a review or merge on a red CI. A rejected PR is
    fixed or closed.
  - A PR stacked on another waits until that one is merged and its own base is
    `main`; otherwise it merges into the other's branch.
- **A PR that changes what the UI shows has screenshots** in its description:
  each view or state it changes, at a normal and the smallest supported window
  size, with a "before" when it changes something that exists. How:
  `clients/web/AGENTS.md`, "Screenshots". Push the images to the `pr-assets`
  branch under `<pr number>/`, never to the PR's branch, and link them by their
  `raw` URL. Without them, auto-merge stays off.
- Never commit with `git commit -a` or `git add -A`; name the paths. Never
  push to `main`. Never commit secrets: the repo is **public**.
- **Agents act on GitHub as `scarcity-agent[bot]`**, never as the human: PRs,
  issues, comments, labels, reads, pushes and commit authorship.
  - Run `gh` as `~/.local/bin/scarcity-gh`, from the agent's shell tool, and
    `git push` from there too. A subprocess started another way (a Python
    cell, say) may fall back to the human's login, as may an agent's built-in
    GitHub reader.
  - Commit as `scarcity-agent[bot]
    <365447450+scarcity-agent[bot]@users.noreply.github.com>`.
  - A PR's author can't be changed later, and a human can't approve a PR
    opened under their own login.
  - Pass this rule on to every subagent you start. If the bot can't be used,
    say so instead of using the human's login.
- **Follow-ups go in GitHub issues** in scarcity-game/scarcity, with
  `area: <module>` and `priority: low|normal` labels, mentioned in the PR.
  Check the open issues for your module before starting.
- **Keep tool output small**; it is most of an agent's cost. Maven with
  `-B -ntp -q` piped through `grep -E 'Tests run:|FAIL|ERROR|BUILD' | tail -30`,
  npm through `tail -30`, logs with `--tail`, `grep -n` then read a range
  instead of `cat`ing a big file.
- The **k8s agent** (separate session, `k8s-resources` repo) owns everything
  on the cluster outside this namespace: domains, Gateway listeners, certs,
  secrets, storage classes, backups. Ask it; never hand-edit cluster config.

## Balance
**Rebalancing is a task of its own, done when the human asks for it.** A change to a
rule, a constant, a creature or an item doesn't rerun the fight simulator, remeasure
challenges or tune anything else to make up for it: make the change, and say in the PR
what it should make easier or harder. The simulator's reports and the `challenge` values
stay as the last rebalancing left them (`libs/combat-sim`).

## Docs
Agents load these files on every change, so each line has to earn its place.
- **Write only what the code can't show:** rules, invariants, contracts, traps,
  and reasons someone would otherwise undo. No class inventories, test lists,
  measurements, history, or copies of config and data files.
- **Say it once.** A rule used by several modules goes in `docs/`; one
  module's rule in its `AGENTS.md`; how to build and run in its `README.md`.
- **State what holds now**, and fix or delete a line in the PR that makes it
  wrong. Git keeps the history.
- A decision whose reason isn't obvious gets a short entry in
  `docs/decisions.md`; the rule itself goes in the contract.

## Modules
A module is one directory with its own `AGENTS.md` and `README.md`, listed with
its purpose in [`modules.yaml`](modules.yaml) (CI builds only what is listed
there): `services/<name>`, `libs/<name>`, `content/<name>`, `clients/<name>`.

The game rules are split one way, and the build enforces it:
- `libs/world-model`: typed resources, the rule interfaces and the catalogue.
  Pure Java and Jackson; depends on no other module.
- `libs/codex`: the content (species, items, kits, factions). world-model finds
  it at run time by `ServiceLoader`.
- `libs/combat`: every rule that decides what is hit and how much it is hurt.
- `libs/world-engine`: the advance, in memory. **It never touches the
  database.**
- `libs/world-db`: loads and commits an area; owns the world schema's
  migrations.
- `services/world`: HTTP, security and wiring.

**Rules are objects, not branches:** every action, effect, behaviour kind and
controller kind is one implementation of an interface in `libs/world-model`,
found by name in the catalogue. A new action is one new class and no `if`
anywhere else.

## Defaults
- **Java 25 + Spring Boot 4 + Maven**, children of the root `pom.xml`. Maven
  must run on JDK 25 (`mvn -v`; if not, set `JAVA_HOME` as in `README.md`).
  A new Java module adds its `COPY` line to
  `config/docker/maven-deps.Dockerfile` and runs
  `config/docker/maven-deps.py --write` (`config/docker/README.md`).
- **Java lint is part of `verify`** (`config/lint/README.md`). A method over a
  limit gets split, not suppressed. There is no baseline; a suppression needs
  the human's OK.
- **Configuration is checked with Bean Validation**: `@Validated`
  `@ConfigurationProperties` records, not hand-written checks.
- **Web client:** React + TypeScript + Vite, desktop browsers only.
- **Persistence:** one Postgres (`postgres-service:5432`). Each service owns a
  schema named after it, managed with Flyway, and never reads another
  service's tables (`tasks` shares the world schema through `libs/world-db`).
  Never edit an applied migration. Tests use Testcontainers, never H2.
- **Names:** a non-static field, or a constructor parameter (a record component
  is one), whose type is defined in this project is named for the class
  (`AreaState areaState`), unless a class has two of one type. Locals are free.
  Record components are JSON keys, so this is also the wire format.
- Tests sit next to code. Commit messages are imperative with the module
  scope: `auth: add users table`.

## Services
- Deployed independently into k8s namespace `scarcity`; they call each other
  over HTTP via Service DNS (`http://auth:8080`).
- Every HTTP service listens on **8080**. Spring services serve actuator on
  management port **8081** (named `metrics`, never in a Service or route);
  others serve `/health` on 8080.
- Public paths are `/api/<service>/…`; the Gateway routes by longest prefix
  and `/` goes to the web client.
- A call made because a user did something passes the user's JWT on.
- **Auth:** `auth` mints RS256 JWTs and services verify them locally against its
  JWKS. A user's lasts an hour and is renewed by a refresh token in a cookie.
  Service principals exchange an API key for a 15-minute JWT
  (`kind=service`); only `auth` holds the keys, and a principal posts intents
  only for entities whose `controller` names it. Keys are never logged, not
  even hashed. Details: `services/auth/AGENTS.md`.
- **Observability** comes from `libs/observability` (OpenTelemetry, with W3C
  `traceparent` on every hop); never copy it into a service.

## Resources
Everything in the game is a **resource**: `game ⊃ area ⊃ entity ⊃ item`, and an
area's `cell`s, each flat JSON with a kind-prefixed id (`area:7f3c…`) and an
integer `version`, +1 per change in the writing transaction. Never "zone",
"map" or "level".
- Changes are published **only through `libs/resource-model`**, one batch per
  area per advance.
- An advance is one transaction; the area is the unit of ownership.

## Randomness
All randomness goes through one seeded source: never change the order or number
of draws without saying so in the PR. Only a strike's or throw's `hit`, `damage` and
proc (`crit`) draws are logged; generation, spawn and choice
draws are not. When the game makes an entity or item from a prototype, its
physical values are drawn around the prototype's (`vary` of a `Draws` over the
source), not copied.
