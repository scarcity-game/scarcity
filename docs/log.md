# The area log: what happened, in order

Read this if your module writes game state or shows history to players. Reasons
are in [`decisions.md`](decisions.md).

The resources ([`resources.md`](resources.md)) say what is true now. The **area
log** says what happened: every change to a resource in an area is an **entry**,
in order, with its game time, its cause, a strike's draws and the resulting
state.

## Rules
- **No write without an entry.** Every write to an area or to anything in it is
  covered by an entry committed in the same transaction. For every resource
  version written, at least one entry lists that resource and version in its
  `changes`. The one exception is the area itself ("An entry").
- **Append-only.** Entries are never updated. Only pruning removes them.
- **`seq`** numbers the entries of one area: integers from 1, no gaps, in the
  order things happened, also at the same game time.
- **`time`** is the game time at which the thing happened. It never decreases as
  `seq` grows.
- **Cause and root.** `cause` is the `seq` of the entry that triggered this one,
  or `null`. `root` is the `seq` at the top of that chain. An entry without a
  cause is its own root. Everything a `throw` sets off, its own end in a later
  advance included, has the throw's `intent` as its root.
- **Playback, not re-simulation.** Each entry carries the resulting state of
  what it changed. A client replays by applying `changes` in `seq` order, and
  needs no game rules.
- **`advance`** is the `seq` of the first entry its advance wrote. All entries of
  one advance share it. Tell where an advance ends by it, never by counting
  intents: an advance has one intent per turn decided in it.
- When several entries change a resource in one advance, they all carry the one
  version that advance wrote, each with the state as it was after that entry.

## An entry

```json
{
  "seq": 5012,
  "area": "area:00000000-0000-4000-8000-000000000002",
  "time": 1043.0,                            // game time
  "wallTime": "2026-11-12T19:25:09.123Z",    // when it was committed
  "kind": "action-end",
  "cause": 5010,
  "root": 5009,
  "resource": "entity:…0004",                // who or what it is about; null for the area as a whole
  "category": "game", "type": "movement", "level": 1,   // "Messages"
  "advance": 5007,                           // the seq of its advance's first entry
  "actionInProgress": { "type": "step", "params": {…}, "start": 1042.0, "end": 1043.0, "timing": "channel", "seq": 5010 },
  "draws": [],                               // a strike's hit, proc and damage draws; empty on every other entry
  "changes": [
    { "id": "entity:…0004", "type": "entity", "op": "changed", "version": 812, "state": { … } }
  ]
}
```

`changes[].type` is `area`, `entity`, `item` or `cell`. `changes[].op` is one of:
- `changed`: `version` and the full resulting `state`;
- `created`: `version`, `state` and `parent` (the resource it was added to);
- `destroyed`: nothing else;
- `snapshot`: `version` and `state`; for an item also `parent`, its holder.

Traps:
- **Child lists and the area's `time` aren't logged.** Replay adds and removes
  children from `created` and `destroyed`. After an advance, the area's `time` is
  that of the advance's last entry. The area's new version is covered by the
  entries of its advance.
- **`version: null`** means that no such version is stored: on the `created` and
  `changed` entries of a resource created and destroyed in one advance, and on
  the `changed` entries of one that the same advance then destroys.
- A holder is written when its items change, so the entry has a `changed` change
  of it too.

### Kinds
| kind | when | cause | carries |
|---|---|---|---|
| `snapshot` | the log begins, or a snapshot is due | `null` | `changes`: the area and every resource in it. No resource is written. The first one of a generated area also has `generation`: how it was made, without its draws. A descent's has `tessellation`, `generator` and `outline`, each `{"type", "params"}`; another game's names its `profile` |
| `intent` | a controller's choice is accepted, posted or decided in the advance | `null` | `resource`; `controller`; `actionSpec`; `reported`, if sent: verbatim, unchecked |
| `action-start` | an action starts | the `intent` or the effect that started it; `null` for a behaviour's pick | `actionInProgress`; `changes`: the resource with it, and its change for a `start` timing |
| `action-progress` | a `channel` action is moved on to the time of another event (`actions.md`, "Actions") | its `action-start` | `actionInProgress`; `result`; `changes`: the resource where it has got to |
| `action-end` | an action ends | its `action-start` | `actionInProgress`; `result`, if any; `changes`: the resource without the action, and its change for an `end` or `channel` timing |
| `action-interrupted` | an action is interrupted (`actions.md`, "Interruption"). Replaces its `action-end` | the `effect` or `contact`; its own `action-start` when a mob in sight ended a `rest`, or a `step` came as near as its `upTo` | `actionInProgress`, its `end` the entry's `time`; `result`, if any: `sees`, that mob's id; `near`, the id of whom the step came near to, beside what a step's always says; `changes`: the resource where it stopped |
| `action-cancelled` | a resource with an action in progress is destroyed | the effect that destroyed it | `actionInProgress` |
| `effect` | an effect happens (`action-types.md`, "Effects") | the action start, action end or effect that triggered it | `loggedEffect`: `{"type", "params"}`; `actedUpon`: the resources it acted upon that had an action in progress, each `{"resource", "interrupted"}` (false for one in recovery); `result`, if any; `draws`; `changes` |
| `contact` | a moving entity's edge meets another entity's shape | `null` | `resource`: the smaller id of the two; `result`: `{"resources": [mover, what it touches], "at": [where each is], "distance"}`. No `changes`: the `action-interrupted` entries carry them |
| `queue` | the turn queue was written without an intent (`actions.md`, "Turns") | `null` | nothing else |
| `catch-up` | an area too far behind skips time before it runs (`actions.md`, "Crossing areas") | `null` | `result`: `{"from", "to"}`, the area's time before and after |

- `actionInProgress.seq` in a resource's state is the `seq` of its
  `action-start`. That is how the end finds its cause, and how a client finds the
  entry for what it sees.
- **Only a hit's draws are logged:** `"for": "hit"`, and for each proc drawn its name
  (`"for": "crit"`), on `melee-attack`, `cleave` and `line-attack`, and `"for": "damage"` on `damage`, for a strike or a throw (root
  `AGENTS.md`, "Randomness"). Their shape is in `action-types.md`, "Effects". A
  controller reports no draws, only the `choices` it drew from.
- An advance starts with the `snapshot`, if one is due, then its `intent`. A queue
  refresh has one `queue` entry instead. A warm-up starts with neither.
- An action's end and the behaviour's next start at the same time are two
  entries. The state of the first has no `actionInProgress`.
- A throw's tree, when the pebble breaks (`ThrowTreeTest` runs it):

  ```
  intent throw
  └─ action-start throw
     ├─ effect line-attack
     │  ├─ effect discover-skill (a first throw)
     │  ├─ effect damage
     │  ├─ effect break
     │  │  └─ effect settle
     │  │     └─ effect create-item (or stack)
     │  └─ effect noise
     └─ action-end throw (later)
  ```

## Messages: category, type and level
Every entry reads as one of the player's messages:
- `category`: always `"game"` in the area log. The others (`client`, `server`,
  `ooc`) are messages that are not in the log.
- `type`: what it is about. A client colours by it, and shows an unknown type
  like any other.
- `level`: 0 to 11, how much it matters. A client hides those under a level the
  reader chooses.

`MessageType` in `libs/world-model` is the one list of types and levels. Each
action and effect type declares its own in `logTag`, from the area as it is
before the entry. The default is `event`. Rules:
- Some types have a higher level when an entity **played by a user** (its
  `controller` is `{"kind":"user"}`) takes part, such as a blow it strikes or
  takes.
- `hear` has the higher level when the listener doesn't see what made the noise:
  the entry is all it has of it.
- `action-start`, `action-interrupted` and `action-cancelled` carry the action's
  type and level. `action-progress` and `action-end` have its type at level 1.
- An entry without these keys reads as `game`, `event`, 2.

## Snapshots and pruning
- **A log always starts with a `snapshot`.** To rebuild the area at any later
  point, take the latest snapshot at or before it and apply `changes` in order.
- An advance writes a snapshot first when the area has no log yet, or when the
  last one is older than the snapshot interval (wall time). An area that doesn't
  advance writes none.
- **Retention** (wall time): after a snapshot, the entries before the newest
  snapshot that is older than the retention are deleted. `seq` never restarts.
- Both are set in `scarcity.world.log` (`services/world`).

## Reading the log
`GET /api/world/log?area=<area id>&after=<seq>&limit=<n>&kind=<kind>` (JWT
required). `after` is exclusive and defaults to 0. `limit` defaults to 100, and
more than 500 is read as 500. `kind` is optional. Entries come in ascending
`seq`:

```json
{ "entries": [ … ], "first": 4000, "last": 5012 }
```

`first` and `last` are the lowest and highest `seq` the log holds now, both
`null` for an empty one. An unknown area gives an empty log. The log is not a
resource: it has no version and no `ETag`.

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
- Once the character is dead the whole log can be read. An entry it didn't perceive has
  `"perceived": false` then, so that its own story can still be told apart.

The stored entry keeps both (`area_log.body` and `area_log.seen`). A view that begins
in an area with a log turns its newest snapshot into one of the view.

### Following the log live
Entries are pulled, never pushed. What is pushed is how far the log goes.
- `world` sets `logSeq` on every change batch: the `seq` of the last entry the
  advance wrote, with `fromLogSeq`, the one before the advance (`resources.md`,
  "Change notifications over Postgres `LISTEN/NOTIFY`"). `subscriptions` passes
  them on (`websocket.md`).
- When a message carries a higher `logSeq` than the client holds, it reads
  `after=<its last seq>` once. A read already in flight is not doubled: a second
  one follows if `logSeq` moved on meanwhile.
- A client polls on a timer only while it has no live socket (about every 5 s).
- Every advance writes at least the area, so every advance moves `logSeq` on.

Changes to a `game` itself are not logged: it is in no area.
