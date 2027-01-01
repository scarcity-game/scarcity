# clients/web: module agent notes

**Kind:** client · **Stack:** React + TypeScript + Vite, tests with Vitest + Testing
Library · **Served by:** nginx (unprivileged) on port 8080 · **k8s:**
`k8s-resources/client-web/` · **Image:** `ghcr.io/scarcity-game/scarcity-client-web`

## Purpose

The browser client. It renders game state and sends player intents. It never
decides game outcomes; the server does. It is information dense: logs, and the
exact distributions behind random outcomes.

**Desktop only:** a mouse, a keyboard and a window of at least 1280x640. No
layouts for phones or narrow windows, no touch gestures. A mobile client would
be its own module under `clients/`.

## Deployment contract

- Static files served by nginx on 8080 as uid/gid 101, with a **read-only root
  filesystem** and no capabilities. **`/tmp` is the only writable path** and must
  be mounted (an `emptyDir` in k8s), or nginx crash-loops. Anything nginx
  writes, any future `*_cache_path` included, goes under `/tmp`.
- `GET /health` returns `200 ok`. Unknown paths serve `index.html`. `/api` and
  `/otlp` belong to the Gateway; here they are 404.
- nginx does not inherit `add_header` into a location that sets its own: **a
  location that sets a header must include `security-headers.conf` again**.
- An open tab learns of a deploy by reading `/index.html` and comparing the entry
  file it names with its own (`src/build/newBuild.ts`). So that file must name the
  live build and never be cached. The client only says so: **it never reloads by
  itself**, which could interrupt a turn.
- The image builds from the **repo root**, because the bundle includes
  `content/sprites`; `.dockerignore` is the root one. The context has no
  `.git`, so CI passes `GIT_SHA` as a build arg.

## Talking to services

- Same-origin relative URLs only (`/api/auth/...`). Auth API:
  `services/auth/AGENTS.md`.
- The JWT lives in memory, with `sessionStorage` as the fallback that survives a
  reload. Views make authenticated calls with `useAuth().authRequest(...)`: it
  adds the token, and renews the session after a 401.
- World API and socket: "Games and the live area" below.

## Build/test

`npm ci && npm run lint && npm test && npm run build` is what CI runs.
`npm run build` type-checks tests too, so a type error in a test fails CI.
Versions are pinned exactly; jsdom stays on 29.x and TypeScript on 5.x
([`docs/decisions.md`](docs/decisions.md)).

## Lint

`npm run lint` runs ESLint and `prettier --check`. The rules and limits are in
`eslint.config.js` and `.prettierrc.json`.

- **No `eslint-disable`, no suppressions file, no raised limit and no line in
  `.prettierignore` for hand-written code without the human's OK.** Code over a
  limit is split (functions, components, hooks).
- An identical function body is one function. Two that only look alike are
  extracted or renamed.
- Read untyped JSON through a typed reader (`src/resources/fields.ts`), not an
  inline cast to an object type.
- The React Compiler rules of the hooks plugin stay off: the code reads and
  writes refs during render on purpose in a few places.

## Layout of the code

- Game screens go under the `RequireAuth` route in `src/routes.tsx`.
- Each view owns exactly one `<h1>`; the header brand is a link.
- Tests sit next to the code. `src/test/` has the helpers: render at a path,
  stub `fetch` with a route table (`mockApi.ts`).

## Configuration

| env                        | where                  | meaning                                                                                                                                                                       |
| -------------------------- | ---------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `SCARCITY_API_TARGET`      | dev                    | Where Vite proxies `/api`. Default `http://localhost:8080`. An empty value breaks the proxy; unset it instead.                                                                |
| `VITE_WORLD_PROXY`         | dev                    | The same for `/api/world`.                                                                                                                                                    |
| `VITE_SUBSCRIPTIONS_PROXY` | dev                    | The same for `/api/subscriptions` (WebSocket).                                                                                                                                |
| `VITE_CHAT_PROXY`          | dev                    | The same for `/api/chat`.                                                                                                                                                     |
| `SCARCITY_TRACING`         | build, dev, Docker arg | `on`, `off` or `console` (spans to the browser console). Default `on` for a build, `off` for dev and tests. `off` leaves the OTel chunk out. Any other value fails the build. |
| `SCARCITY_OTLP_URL`        | build, dev             | Where spans are POSTed. Default `/otlp/v1/traces`.                                                                                                                            |
| `SCARCITY_OTLP_TARGET`     | dev                    | Proxies `/otlp/x` to `/x` on a local collector. Unset: no proxy.                                                                                                              |
| `GIT_SHA`                  | build, Docker arg      | The version the header shows, `service.version` on spans, and part of every built file's name. Default: the local short sha, else `unknown`.                                  |

## Games and the live area

Sync, following and animation rules: [`docs/live-area.md`](docs/live-area.md);
read it before changing `src/resources/`, `src/ws/`, `src/game/` or the area
view. Contracts: `docs/resources.md`, `docs/websocket.md`, `docs/actions.md`.

- **Ids:** URL paths hold bare uuids. Only `src/resources/routeIds.ts` converts
  them to and from prefixed ids (`game:<uuid>`). Everywhere else ids are
  prefixed, and `encodeURIComponent`ed in REST URLs.
- **Draw from data.** Never branch on a kind, prototype or material name to
  decide how something looks: shape comes from the entity or its cell, colours from its
  `appearance`, wall patterns from the material maps. y is flipped on screen.
- A wall is drawn with its own polygon, or that of the cell it names. A wall whose
  cell isn't loaded isn't drawn, never a disc. Cells are never marks.
- **Fog of war:** a cell or entity with `remembered: true` is out of sight, shown as
  last seen (`isRemembered`). Draw it dimmed, never act on it (no target, pick-up,
  move arrow or Follow), and never say what it does now, such as that it sleeps.
- **The server decides.** Controls offer what `/api/world/options` says can be done now
  (`docs/actions.md`, "Options"; `useOptions`, `choices.ts`): no reach, wall check or slot rule
  here. A refusal is always possible and is shown. Strike and throw odds come
  from the server too ("Odds"); never work them out here. The same goes for the way somewhere,
  how near is near enough, when a walk or a rest to full is over ("Going somewhere", "Resting
  until whole"), and where an entity went ("Where an entity is").
  What time does to a number is the one rule kept here (`resources/timedEffects.ts`, by
  `docs/creatures.md`, "Timed effects"): a replay draws moments the server can't be asked about.
- **The user's turn** is `area.activeEntity.entity` being their entity, read
  from the cached area. Post one intent at a time, with `ifVersion`, and only once
  the view holds the version the last answer gave.
- **A left click on the map never acts:** it selects, or clears. **A right click acts**
  (`rightClick.ts`), one order each: what can be done there now, else going there. Pointing at
  something says which.
- **Going somewhere** posts `go` (`docs/actions.md`, "Going somewhere") for as long
  as the answer says `more`; the server walks and says why it is over, in words of
  `src/game/control/whyOver.ts`. Cancelling is not posting the next. The
  next waits until the map has played the last one: otherwise the character
  is far ahead of its picture when the player stops it.
- **Rest to full** posts `rest` the same way, without waiting for the map.
- **The arrow keys** step whenever the user has a character in the area, and pan only
  for a spectator. A widget with arrow keys of its own needs a role in
  `useStepKeys.ts`.
- **Every button of the area page is a `CommandButton`** (`src/keys/`): a command with a key the
  user can change. The key does what the button does, and only when the button would.
- **An action's button never moves or goes.** One that can't be done now is dimmed and says why
  (`deeds.ts`). A new action is one entry there and one in `commands.ts`.
- **There is one target** (`target.ts`) for all that is aimed at a creature: the one selected, else
  the nearest in sight.
- A profile the new-game form doesn't know is left out, and the choices come
  from the server's profiles, never hard-coded.
- The entity panel shows the server's values. A missing value is a dash, never
  estimated. It never shows the prototype, version, controller or an entity id.
- **A creature's number is one line, and what it is made of is a window** (`PartWindow.tsx`), by the
  part's name (`sheetNumbers.ts`). Its sum is the server's `sources`. A graph works out only
  the curves of `docs/actions.md`, with the server's constants.
- A new action type gets its words in `src/format/actionWords.ts` and
  `src/inspector/sheetWords.ts`, and no branch; a new effect
  type gets its line in `src/log/narrativeText.ts`, or tells nothing.

## Numbers and units

**Every number shown goes through `src/format/units.ts`**; no `toFixed`,
`toPrecision` or unit in a template string elsewhere. Shown values are rounded
to 4 significant figures, so each display site puts the exact value
(`exactNumber`, `exactQuantity`, `exactPoint`, `exactJson`) in a `title`.
`formatRoughQuantity` is only for a number that follows the pointer.
A character level is shown with `formatLevel` ("1 (40% to 2)"); a skill's level
is a plain number.

## Sprites

Code: `src/sprites/`. Art and manifest: `content/sprites` and its `AGENTS.md`.

- Sheets and manifest are imported at build time by glob, so a new category or
  pattern needs no client change.
- The client keeps no colours of its own: it draws the `appearance` the game wrote
  on the entity (`docs/creatures.md`, "Appearance"). A gap draws a plain disc
  and is reported once in the console.
- Whatever varies between two corpses or stains (pose, turn, splat, shade) is
  picked from the entity's id, so it stays the same across redraws and ageing.
- Tests take appearances from `appearanceFixture.ts`, which reads `libs/codex`
  at test time. Don't import from `libs/` in `src/`: the Docker build has none.

## Wall patterns

A wall's pattern is looked up by its material: the game's `materialPatterns`,
else the manifest's `materials`, else a flat neutral fill. `bedrock` marks an
area's outline and is never in a game's map. Patterns are sized in metres from
the world's origin, so they line up across walls and scale with zoom.

Walls lean from the middle of the view (`components/lean.ts`,
[`docs/decisions.md`](../../docs/decisions.md)): faces, then what hangs on them (`mounted`),
then tops, so a top hides what is behind it. Faces and tops are one path for each
look and take no pointer. The footprint is the plan, unpainted, and is what selects;
it lies under the hung pieces, which select where they are drawn. A hung piece moves
by `HUNG_HEIGHT` of its top's shift, a stain on a wall with the top; all else is drawn
flat over the walls. A pan, zoom or resize sets DOM nodes (`useLean.ts`) and draws
nothing anew.

## Animation

Presentation only: the server's state is the truth and the animation shows what
already happened. Only the room animates; the readout, windows and hover card
always show the truth. The animator and its helpers never read a clock: `now`
is a parameter, so tests drive time. The model is in
[`docs/live-area.md`](docs/live-area.md), "Game time readout and animation".

## Area log panel and replay

Read [`docs/log-and-replay.md`](docs/log-and-replay.md) before touching
`src/log/` or `src/replay/`. Contract: `docs/log.md`.

- Replay applies log entries to a snapshot. The client never computes rules.
- A live socket makes the log store read the log, so **tests that count requests
  must filter out `/api/world/log`**.
- The log hides low levels by default; a test that reads it uses
  `src/test/showEveryMessage.ts`.
- Client messages never hold a token, header or query string.
- `findBy*` and `waitFor` already wait 10 s (`src/test/setup.ts`), enough for a
  file's slow first render. To reproduce load flakes, run the suite beside a few dozen
  `yes > /dev/null`.

## Chat

The chat (`src/chat/`; contract `docs/chat.md`) is a window of its own, no part of the area's log.
Its store holds the room of the game the page shows: what is in it, unsent text and open edits
included, lasts across that game's areas and replays, and is dropped when another game is shown. The
window closes with the page on an area change, as every window does, so what must outlast that is in
the store, not in a component. A message's text is shown as text and never goes into a client message
or a span. What was said before this browser first loaded a room is not new; after that the last id
seen, kept per user and game for the rooms looked at last (`seen.ts`), says what is, and a line is
seen only while it is in sight. A focused chat field must never hand its keys to the game: only the
user closes one (which blurs it first), and one removed with the focus in it holds the page's keys
(`keyHold.ts`).

## Preferences

Per-browser choices live in `src/prefs/`; a new one is an entry in `PREFS` and an
item in a section (`catalogue.ts`), a new message type an entry in
`messages.ts`. Only values other than the default are stored, so a changed
default reaches everyone who never touched it. **A key whose meaning changes gets
a new version** (`.v2`).

## Screenshots

A PR that changes what the UI shows carries screenshots in its description (root
`AGENTS.md`). How to take, check and publish them, and how to add a scene:
[`screenshots/README.md`](screenshots/README.md).

## Performance

[`perf/README.md`](perf/README.md): the targets, how to measure them, and what makes the map slow. Read it
before changing how the map draws.

## Tracing

Read [`docs/tracing.md`](docs/tracing.md) before changing `src/tracing/` or an
OTel dependency.

- Keep the literal `__SCARCITY_TRACING__ !== 'off'` in `main.tsx`. Through a
  re-exported constant the OTel chunk is still emitted.
- Only same-origin `/api` requests are traced. No username, user id, body or
  header may reach a span.

## Session and forms

Read [`docs/decisions.md`](docs/decisions.md) before changing login, session
restore, `?next=`, logout or form errors.
