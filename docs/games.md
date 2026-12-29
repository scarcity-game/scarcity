# Games: status, making one, giving one up

Part of the game-state contract; the core is [`resources.md`](resources.md).

A **user** is a login account (the `auth` service). A **character** is a
`player` entity a user plays. Permadeath kills the character, never the user.

## Games
| key | meaning |
|---|---|
| `name` | text |
| `seed` | `{"value", "build"}`, on every game but the seeded test game. `value` is an integer in [0, 2^53), exact in JavaScript; `build` is the git sha of the server that made it (`unknown` from a local build). It gives the game's `materialPatterns` and nothing else: levels are drawn from world's own random source, so **a seed doesn't remake a game**. Another build may draw other patterns from the same value |
| `materialPatterns` | `areas.md`, "Materials" |
| `factions` | the game's faction relations (`creatures.md`, "Factions"); absent: the standard ones |
| `status` | "Game status"; a new game is `open`, and absent reads as `open` |
| `statusAt` | the wall time (ISO 8601, UTC) the status was set, on an `archived` game when it was closed; absent: since the game was made |
| `closedBecause` | exactly on a `closed` or `archived` game: `abandoned`, `died`, `idle`, or `won` |
| `result` | only with `closedBecause` `died` or `won`: how it went (below). It stays when the game is archived |
| `owner` | `{"sub", "username"}` of the user who made it, from their token then; absent on a seeded game |

`result` is `{"character", "race", "characterClass", "background", "depth",
"level", "kills", "killedBy": {"prototype", "name"}, "time"}`. `depth` is the
deepest area reached (0 the first), `level` a float, `time` the game time of
the win or the death. `killedBy` is absent when nothing did it, the killer was
gone, or it was won.

## Game status
| status | meaning |
|---|---|
| `open` | it can be played and spectated |
| `idle` | nobody has acted in it for `idle-after`. It can still be played |
| `closed` | over, `closedBecause` says why. It can be spectated, not played |
| `archived` | closed for longer than its grace: its areas and their log are deleted, and only the game remains |

The periods are in `services/tasks/src/main/resources/application.yml`
(`tasks.games`, `tasks.archive`), the schedule in
`k8s-resources/tasks/cronjob.yaml`.

- **Acting.** A game's activity is the wall time of the latest intent in any of
  its areas, or when it was made. An intent from an intelligence service
  doesn't count: it plays the game's creatures, not its characters. The time
  isn't in the resource's JSON.
- **The sweep** (`tasks`) makes quiet games `idle`, `idle` ones someone acted
  in `open` again, and either `closed` after `close-after`. A status lags by up
  to one run.
- **The archiver** runs after the sweep. A closed game is archived after
  `grace` if a user controls an entity in it then, else after the shorter
  `unplayed-grace`. It keeps its `statusAt`, so when it ended is still known. Its areas go one at
  a time, each adding one to the game's `version`, over several runs if need
  be, so an `archived` game can still list areas for a while. Reading a
  deleted area is a 404.
- **A closed or archived game takes no intents:** `POST /intents` is a 409 and
  writes nothing. Closing deletes its turns from world's turn outbox, so no
  controller is given one again. An intent that read the game as playable
  commits before the game closes.
- **Its last character dies:** the advance that killed it closes the game in
  the same transaction (`died`, with its `result`). This holds for any game
  with a `player` in it, an arena too. One whose only traveller is an `npc` (a
  dive) isn't closed by a death. Nothing is revived.
- **A player picks up the prize** at the bottom of the dungeon (`items.md`, "The
  prize"): the game closes in the same transaction (`won`, with its `result`).
- **Its owner abandons it:** `POST /api/world/games/<game id>/abandon`, no
  body, closes an `open` or `idle` game (`abandoned`) and answers **200** with
  the game as it now is. Otherwise nothing is written and the answer is
  `{"error"}`: **403** for anyone but the `owner.sub` (a service, or anyone on
  a game with no owner), **409** for a game already over, **404** for an
  unknown one.
- Status changes are not published over `LISTEN/NOTIFY`, since a game is in no
  area. A client reads the game again.

## Totals and notable events
What is left of a game once its areas and their log are deleted. `GET
/api/world/games/<game id>/aggregates` (JWT required, **404** for an unknown game):

```json
{"game": "game:…", "totals": {"damageDealt": 41.7, "mobsKilled": 5, "metresTravelled": 312.4},
 "events": [{"kind": "depth", "body": {"depth": 1, "area": "Dungeon 2"}, "time": 812.5, "wallTime": "2026-12-30T…"}]}
```

- **A game's own** are the players and npcs in it: a character, a dive's diver, an
  orbiter. The totals are of them together.

| total | what it sums |
|---|---|
| `mobsKilled` | the creatures that an action of one killed. One mob killing another counts nowhere |
| `damageDealt`, `damageTaken` | the hp that creatures lost to its actions, and that it lost to anything. What a blow does beyond the hp left isn't counted |
| `metresTravelled` | the way it went, areas together |
| `areasGenerated` | the areas made, the first included |

| event | when | `body` |
|---|---|---|
| `depth` | the first area at a new greatest depth is reached | `depth`, `area` (its name) |
| `bottom` | an area at the bottom of its branch is reached | the same |
| `status` | the game's status changed | `status`, `closedBecause` if it has one |

- **A total absent is 0,** or from before this was counted: nothing is filled in for what
  happened before.
- They are written in the transaction of what they count, from the log entries an
  advance writes. A new total or event kind is only counted from then on.
- An event's `time` is the game time, `wallTime` the wall time. Events come in the order
  they happened. A client shows a kind it doesn't know as its name.
- `GET /api/world/games/totals?game=<id>&game=<id>…` gives the totals of up to 200 games,
  `{"items": [{"game", "totals"}]}`, without those that have none.

## High scores
`GET /api/world/scores` lists how every user's descents went, the best first.
Any token will do. Only a descent that was won, or that its character's death
ended, counts, also once archived.

- **Order:** a win before any death, then the deepest `depth`, then the higher `level`, the more `kills`, the
  shorter `time`, then the game made first. Values are compared exactly.
- **Paged** as `resources.md`, "Pages". An item is `{"game", "owner", "result",
  "won", "endedAt"}`: the game's id, `owner` and `result` (above), whether it was
  won, and the wall time it ended.
- A descent is known by its game's `name`, which the server gives and nobody can
  change: `Descent`.

## New games
`POST /api/world/games` makes a game from a **profile**, with new ids
throughout. The caller becomes its `owner`.

```json
{"profile": "arena", "options": {"dens": [{"prototype": "goblin", "count": 2}, {"prototype": "wild-dog", "count": 1}]}}
```

- **201** with `Location: /api/world/resources/<game id>` and
  `{"game": "game:…", "area": "area:…", "entity": "entity:…"}`. `entity` is the
  caller's own character, or in a dive or orbiter game the one it is about.
- **400** `{"error"}`, with nothing written: an unknown profile, options that
  don't fit it, an unknown key, or a body that isn't JSON.
- **401** with no token, **403** for a service principal: only users make
  games.

`GET /api/world/games/profiles` lists the profiles and what their options may
be. Clients build their form from it and don't hard-code them:

```json
{"profiles": [{"name": "arena", "options": {
  "mobs": [{"prototype": "goblin", "name": "goblin", "faction": "goblin"}, "…"],
  "maxDensPerMob": 4,
  "character": {"races": ["human"], "characterClasses": ["fighter"], "backgrounds": ["adventurer"],
                "defaultChoice": {"race": "human", "characterClass": "fighter", "background": "adventurer"},
                "maxNameLength": 32}}},
  {"name": "descent", "options": {"character": {"…": "as the arena's"}}},
  {"name": "dive", "options": {}},
  {"name": "orbiter", "options": {}}]}
```

**`options.character`** (descent and arena) is `{"race", "characterClass",
"background", "name"}`. Absent, it is the `defaultChoice`; one that names
something there isn't is a 400. `name` is optional, and absent means the
caller's username. It has at most `maxNameLength` characters: letters of any
script, digits, `'`, `’`, `.`, `_`, `-` and single spaces between words, with
at least one letter or digit. Names aren't unique.

The profiles (`libs/world-seed`):

- **`descent`** is the default game: one character, permadeath. It starts on
  the stairs up of a generated depth 0, wearing its kit, and goes down to areas
  made as it reaches them until it dies.
- **`dive`** is the same with the diver, played by the `diver` service. The
  owner plays nothing. `options` must be `{}`. At `diver.max-depth` the diver
  posts nothing more, and the level stands still until the owner abandons the
  game or the sweep closes it.
- **`orbiter`** is a copy of the test room: a pillar, three mice, and an
  orbiter played by `orbital`, which stops at `orbital.max-time` in the same
  way. `options` must be `{}`.
- **`arena`** is one open room with the caller's character in the middle, a
  stash of sample gear beside it, and dens. `options.dens` lists at least one
  of the `mobs`, each once, with a `count` of 1 to `maxDensPerMob`. The game's
  `factions` make each chosen faction hostile to the others and none to
  `player`, so the mobs leave the player alone until it strikes one. The cells
  are sized for the biggest creature of the chosen dens.

Production seeds no games (`WORLD_SEED_ENABLED` in
`k8s-resources/world/deployment.yaml`): users make them all.
