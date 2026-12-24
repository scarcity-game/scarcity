# The area log: what happened, in order

Owned by the root agent. Read this if your module writes game state
(`services/world`) or shows history to players (the clients). Reasons are in
[`decisions.md`](decisions.md).

The resources ([`resources.md`](resources.md)) say what is true now. The **area
log** says what happened: every change to a resource in an area is recorded as
a log **entry**, in order, with the exact game time, what caused it, the random
draws behind it and the resulting state. A player can read it, and a client
can replay an area from it without knowing any game rules.

## Rules
- **No write without an entry.** Every write to an area or to anything in it is
  covered by a log entry committed in the same transaction. For every resource
  version written, at least one entry lists that resource and version in its
  `changes`.
- **Append-only.** Entries are never updated. They are only removed by pruning
  (below).
- **`seq`** numbers the entries of one area: integers from 1, +1 per entry, no
  gaps. `seq` is the order in which things happened, including entries at the
  same game time.
- **`time`** is the game time at which the thing happened (an action's `start`
  or `end`). It never decreases as `seq` grows.
- **Cause and root.** `cause` is the `seq` of the entry that triggered this
  one, or `null` when nothing in the log did (an `intent`, a behaviour's
  start, a snapshot). `root` is the `seq` at the top of that chain; an entry without a
  cause is its own root. One action and everything it sets off is one tree.
- **Playback, not re-simulation.** Each entry carries the resulting state of
  what it changed. A client replays by applying `changes` in `seq` order.
- **`advance`** is the `seq` of the first entry its advance wrote (the
  `snapshot`, when one was due, else the first thing it logged: its
  `intent` or `queue`, or a warm-up's first entry; a new log's first
  snapshot is its own). All the entries one advance wrote
  share it, so a client tells where one advance ends by it, never by
  counting intents: an advance holds one intent per turn decided in it
  (`actions.md`, "Game time"). Older entries, stored before it was added, have none.
- One write per resource per advance still holds (`actions.md`). When several
  entries change a resource in one advance they all carry the one version
  that advance wrote, each with the state as it was after that entry.

## An entry

```json
{
  "seq": 5012,
  "area": "area:00000000-0000-4000-8000-000000000002",
  "time": 1043.0,                            // game time
  "wallTime": "2026-11-12T19:25:09.123Z",    // when it was committed
  "kind": "action-end",
  "cause": 5010,
  "root": 5010,
  "resource": "entity:…0004",                // who or what it is about; null for the area as a whole
  "category": "game", "type": "movement", "level": 1,   // how it reads among the messages (below)
  "advance": 5007,                           // the seq of its advance's first entry
  "actionInProgress": { "type": "step", "params": {…}, "start": 1042.0, "end": 1043.0, "timing": "end", "seq": 5010 },
  "draws": [],                               // a strike's hit and damage draws; empty on every other entry
  "changes": [
    { "id": "entity:…0004", "type": "entity", "op": "changed", "version": 812, "state": { … } }
  ]
}
```

`changes[].op` is one of:
- `changed`: `version` and the full resulting `state`;
- `created`: `version`, `state` and `parent` (the resource it was added to);
- `destroyed`: nothing else;
- `snapshot` (below). An item's snapshot also has `parent`, the entity that
  holds it.

`type` is `area`, `entity`, `item` or `cell` (a cell is only ever `changed` by `fill` and `dig`, or in a `snapshot`). A parent's child list is not logged separately: replay adds and removes
children from `created` and `destroyed`. Nor is the area's `time`: after an
advance it is the `time` of the advance's last entry. So the rule "an entry
for every version written" has one exception: the area's version, which
changes only its child list and `time`, is covered by the entries of its
advance (the `intent` at least). A resource
created and destroyed within one advance is never stored; its `created` and
`changed` entries carry `version: null`. The same goes for an existing
resource that is changed and then destroyed in one advance: no version of it
is written, so its `changed` entries from that advance carry `version: null`.

### Kinds
| kind | when | cause | carries |
|---|---|---|---|
| `snapshot` | the log of an area begins; then once per snapshot interval | `null` | `changes`: the area and every resource in it, `op: "snapshot"`, with current version and full state. No resource is written. The first snapshot of an area that generation made also has `generation`: `{"tessellation": {"type", "params"}, "generator": {"type", "params"}, "outline": {"type", "params"}}` (the outline is `box` or `star`, #387). An arena's (`resources.md`, "New games") has `generation` `{"profile", "options", "room": {"shape": "regular", "sides", "radius", "middle"}}`. The draws that made either are not logged (`decisions.md`, 2026-12-06): the seed replays them |
| `intent` | a controller's intent is accepted (`actions.md`, "Intents") | `null` | `resource`: the entity; `controller`: `{"kind":"service","principal"}` or `{"kind":"user","sub"}`; `actionSpec`: `{"type","params"}`; `reported` (if sent): verbatim, not checked by the server; `changes`: none |
| `effect` | an effect happens (`action-types.md`, "Effects") | the entry of the action start, action end or effect that triggered it | `loggedEffect`: `{"type","params"}`; `actedUpon`: the resources it acted upon that had an action in progress, each `{"resource","interrupted"}` (false for one in recovery); `result` (if the type has one); `draws`; `changes` |
| `action-cancelled` | a resource with an action in progress is destroyed | the `destroy` effect's entry | `actionInProgress` |
| `contact` | the forecast first contact of a moving entity's edge with another entity's edge, whatever its shape (`actions.md`, "Interruption") | `null` | `resource`: the smaller id of the pair; `result`: `{"resources": [the mover, what it touches], "at": [where each is; a polygon's `position` is its centroid], "distance": the sum of the radii, or the mover's radius for a polygon}`. No `changes`: the `action-interrupted` entries it causes carry them |
| `action-interrupted` | an action in progress is interrupted (`actions.md`, "Interruption"): by an effect that acts upon the resource, or by a `contact` | the `effect` entry, or the `contact` entry | `actionInProgress` (its `end` is the entry's `time`); `result` (the action type's, e.g. `step`'s `{"to","reached","stoppedAt"}`); `changes`: the resource where it stopped, without the `actionInProgress`. It replaces the `action-end` the action would have had |
| `action-start` | an action starts | `null` (a behaviour's pick), the `intent` entry, or the entry of the effect that started it | `actionInProgress`; `changes`: the resource, with the new `action` in its state and, for a `start` effect, the effect. A behaviour's random pick is not logged |
| `action-progress` | a `channel` action is moved on to the time of an event while it runs (`actions.md`, "Actions"): one entry per channel per game time at which something else happens | the `seq` of its `action-start` | `actionInProgress`; `result` (the action type's, e.g. `step`'s `{"from","at","distance"}`); `changes`: the resource where it has got to |
| `action-end` | an action ends | the `seq` of its `action-start` | `actionInProgress`; `changes`: the resource, without the `actionInProgress` and, for an `end` effect, with the effect |
| `queue` | the queue was written without an intent (`actions.md`, "Turns"): at startup, for an area whose stored `activeEntity`/`pending` lacked a controlled idle entity | `null` | nothing: no `resource`, no `changes`; the area's new version is covered by this entry like an `intent`'s |
| `catch-up` | an area is more than 100 behind the game when it is warmed up or caught up (`actions.md`, "Crossing areas") | `{"from", "to"}`: the area's time before and after, with nothing happening in between | nothing: no `resource`, no `changes` |

- The `actionInProgress` in a resource's state gets a `seq` key: the `seq` of its
  `action-start` entry. That is how the end finds its cause, and how a client
  finds the log entry for what it sees. An action that started before the log
  existed has none; its `action-end` has `cause: null`.
- A draw in `draws` is the same record as in `action-types.md`, plus `"for"`
  saying what was drawn. Only a hit's draws are logged: `"hit"` on the
  `melee-attack` entry and `"damage"` on the `damage` entry, for a strike or a
  thrown projectile (root `AGENTS.md`, "Randomness"). Every other draw
  (generation, spawning, scatter, breakage,
  blood, ageing, a behaviour's pick) is taken from the seeded source unlogged.
  A controller reports no draws: its `reported` names the `choices` it drew
  from and why others were infeasible.
- Every advance starts with an `intent` entry (a queue refresh has one `queue` entry instead, and no game time passes; a warm-up or catch-up starts with none) (after the `snapshot`, if
  one is due), and has one more for each mob's turn decided inside it
  (`actions.md`, "Game time"), so the log of a controlled area reads as a
  list of decisions, each followed by everything it led to. Where an
  advance ends is in `advance`, above.
- `root` is inherited down the chain: everything a `throw` sets off, down to
  the rubble settling in a stash and the throw's own end, has the throw's
  `intent` as its root (later advances included: an action's end inherits
  the root of its start).

  ```
  intent throw (orbiter, by orbital)
  └─ action-start throw (orbiter)
     └─ effect line-attack
        ├─ effect damage (pillar)  (the source is the orbiter)
        └─ effect break (where the line stopped)
           └─ effect settle (rubble, 30 g)  (makes a stash when none is within 0.5 m)
              └─ effect create-item (rubble)  (or stack, onto rubble already there)
  ```
- When an action ends and the behaviour starts the next one at the same game
  time, that is two entries: the `action-end`, then the `action-start`. Both
  list the resource; the end's state has no `actionInProgress`. For a controlled
  resource the advance stops after the `action-end`; the next `intent` and
  its `action-start` come with the next advance.

## Messages: category, type and level
Every entry reads as one of the player's messages (`decisions.md`,
2026-11-28). It carries:
- `category`: always `"game"` for an area log entry. The other categories
  (`client`, `server`, `ooc`) are messages that are not in the log.
- `type`: what it is about. A client colours by it; an unknown type is
  shown like any other.
- `level`: an integer from 0 to 11, how much it matters. A client hides the
  messages under a minimum level of the reader's choosing.

The types and their levels are one enum, `MessageType` in `libs/world-model`
(its category, its level, and its level when a user's entity takes part);
each action and effect type declares its own tag (`logTag`), which may look at
the area as it is before the entry:
whether an entity is **played by a user** (its `controller` is
`{"kind":"user"}`). An action's `action-start`, `action-interrupted` and
`action-cancelled` carry the action's tag; its `action-progress` and
`action-end` have the action's type at level 1.

| entry | type | level |
|---|---|---|
| `intent` | `intent` | 4 |
| `step`, `traverse`, `arrive`, `depart`, `appear`, and `contact` | `movement` | 3 |
| `strike`, `melee-attack`, `throw`, `line-attack` | `attack` | 5, or 7 when an entity a user plays is the attacker or the target |
| `damage` | `damage` | 5, or 7 when an entity a user plays is the target or the source (the entity whose own action set the chain off) |
| `die`, and `destroy` of something with hp | `death` | 6, or 9 when a user plays it |
| `experience` | `experience` | 3, or 6 when an entity a user plays gains from it |
| `level-up` | `level_up` | 5, or 9 when a user plays the entity |
| `train` (action), `discover-skill`, `raise-skill` (effects) | `skill` | 4, or 8 when a user plays the entity |
| `pick-up`, `drop`, `equip`, `unequip` (actions), `take`, `drop`, `equip`, `unequip` (effects) | `item` | 2, or 5 when a user plays the entity that acts or carries the item |
| `wait`, `spawn-wait` | `wait` | 1 |
| `age`, `next-stage` (a corpse or a stain changing) | `event` | 1 |
| `queue`, `catch-up` | `turn` | 0 |
| `snapshot` | `snapshot` | 0 |
| anything else (`create`, `destroy` without hp, `break`, `decay`, `settle`, …) | `event` | 2 |

An entry written before entries had a tag reads as `game`/`event`/2.

## Snapshots and pruning
- A log always starts with a `snapshot`, so the log alone is enough to
  rebuild the area at any later point: take the latest snapshot at or before
  the point, then apply `changes` in order.
- An advance writes a snapshot first when the area has no log yet, and when
  the last snapshot is older than the snapshot interval (default 60 minutes
  of wall time). An area that doesn't advance writes no snapshots; its log
  simply stays as it is.
- **Retention** (default 24 hours of wall time): entries before the newest
  snapshot that is older than the retention are deleted. `seq` keeps counting;
  it never restarts.

## Reading the log
`GET /api/world/log?area=<area id>&after=<seq>&limit=<n>&kind=<kind>` (JWT
required). `after` is exclusive and defaults to 0; `limit` defaults to 100,
maximum 500; `kind` is optional. Entries come in ascending `seq`:

```json
{ "entries": [ … ], "first": 4000, "last": 5012 }
```

`first` and `last` are the lowest and highest `seq` the area's log holds now
(both `null` for an empty log). An unknown area gives an empty log.

The log is not a resource: it has no version and no `ETag`, and its entries
are not published over `LISTEN/NOTIFY`.

### What a player reads
The log of an area shown as its character's view (`resources.md`, "What a
player sees") is what the character perceived; what happened out of its sight
isn't in it.
- **Which entries.** One is there when what it is about, or whom its effect
  names or acts upon, was in sight before or after it, or when it changed the view. A `contact` needs both in sight.
- **`changes`** are the view's, at the view's versions: something that comes into sight is `created`, with its
  `parent`; something that goes out of sight is `changed`, with
  `remembered: true` in its state; something found gone is `destroyed`. A
  `snapshot` holds the view. So it replays as any log does.
- **What it leaves out.** `actedUpon` names only those in sight, and an action of
  one that went out of sight has no `result`. An effect's `params` are as
  they were, so a blow from the dark names its striker's id, which can't be read.
- **Gaps.** `seq`s have gaps, `cause` and `root` may name an entry that isn't there,
  and `first` and `last` are the whole log's bounds. `limit` counts the entries
  returned, so a page with fewer than `limit` has read everything up to `last`.
- Once the character is dead the whole log can be read.

The stored entry keeps both (`area_log.body` and `area_log.seen`). A view that begins
in an area with a log turns its newest snapshot into one of the view.

### Following the log live
Entries are pulled, never pushed; what is pushed is how far the log goes.
- `world` sets `logSeq` on every change batch it publishes (`resources.md`):
  the `seq` of the last entry the advance wrote, with `fromLogSeq`, the one
  before the advance.
- `subscriptions` passes both on in the `changes` message and puts the
  highest `logSeq` it knows for the area in every `checksum` and `reload`
  (`websocket.md`).
- A client that shows the log remembers the last `seq` it holds. When a
  message carries a higher `logSeq` it reads `after=<its last seq>` once; a
  read already in flight is not doubled, a second one follows if `logSeq`
  moved on meanwhile. It does not poll on a timer while the socket is live;
  without a live socket it falls back to polling (about every 5 s).
- Every advance writes at least the area (its `time`), so every advance
  publishes a batch with `logSeq`.

## Not yet
- A log for changes to a `game` itself, which is in no area.
- Pushing the entries themselves to clients.
