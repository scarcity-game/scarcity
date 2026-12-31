# clients/web: live area, following and animation

Read when changing `src/resources/`, `src/ws/`, `src/game/` or the area view.
Contracts: `docs/resources.md` ("Change notifications over Postgres
`LISTEN/NOTIFY`") and `docs/websocket.md` at the repo root.

## Sync

The socket carries deltas, never a whole resource. `AreaSync` keeps the store in
step with the server:

- **Deltas:** an update applies only to the cached `version - 1`. Holding less,
  or nothing, GETs the resource; holding as much or more ignores it. A stub and an unknown
  `created` are fetched. `deleted` removes the resource and what is cached under it.
- **One batch, one notification:** a frame is applied inside
  `ResourceStore.batch`, so the view never shows a parent listing a child that is gone.
- **The logSeq chain:** a `fromLogSeq` past the last `logSeq` we followed means a
  missed batch: apply what we can, then resync. Later parts of a split batch
  repeat its `fromLogSeq`; the chain moves on after the last part.
- **Checksum:** compared only once the area is loaded and no GET, reload or resync is
  running, else the next one (about 30 s later) checks. A mismatch, or a
  `logSeq` past ours, resyncs.
- **Resync:** GET the area's `versions`, fetch what differs, drop what isn't listed, take
  its `logSeq` as the chain's head.
- **Many at once** go through the paged `children` listing, not one GET each
  (`BULK_THRESHOLD`): a browser refuses hundreds of pending requests.
- What one frame makes it fetch is read together through `resources/by-id`: a step can
  bring dozens of cells into sight.
- **Reload:** drop the area and all under it and load it again.
- A page of an area lists only its own children, so the load also reads the
  children of each child that holds some (items).

The checksum's test reads the server's vectors in `libs/resource-model`.

## Socket

- One socket per area, at `areaSocketUrl(areaId)`. The area id is the router's
  hash key and is sent unencoded, so every client sends it alike.
- Auth first, subscribe after `ready`. Close 4401 ends the session; any other
  close reconnects with a jittered backoff.
- The store belongs to the area page. Unmount unsubscribes and stops the socket,
  so logout closes it.
- Known limit: a rejected upgrade (HTTP 401) looks like a plain drop and is
  retried forever.

## A stuck turn

While the user waits for others' turns and nothing has changed for 3 s, the client asks
`world` whether a bug holds the turn up (`docs/actions.md`, "A stuck turn"), and again every
5 s. Only that answer shows "You found a bug", never the time that has passed: a slow or
down service looks the same from here. A creature that isn't in sight isn't named.

## Landing and following

- `GameView` goes to the area of the game's player, else its npc, when the game has
  several areas. With one area it shows the list, not a redirect, so "Back to
  game" doesn't bounce.
- **Nothing moves a spectator who follows nobody**, whoever leaves. Following is browser
  state, off by default. The map also follows the user's own entity from when it first
  sees it.
- A pan or Fit stops following; a zoom keeps it. **The user's own entity still takes the
  page along** when it changes area, and the map follows it again there.
- When the followed entity leaves an area it was seen in, the view goes where the server says it
  is (`docs/actions.md`, "Where an entity is"). When it doesn't say, following stops after a while.
- A loading screen covers the map from when the user's own entity is sent to take stairs until it is
  in the next area, after a moment's delay. It can't wait for the departure: the server says so only
  once the next area is made and warmed up, which is most of the wait. Its state lives above the
  area page, which is remounted. It gives way to a refusal, an interruption, a load error, a result,
  a replay, a place the server doesn't know (a death), and, once it has left, after as long as
  following waits.
- Behind its words is a scene of `src/views/stairsArt/`, one per crossing and never the last one
  shown. A scene is a wide SVG sliced to the panel: what matters stays in the middle square, the
  low middle stays dark for the words, it has one light source or none, the candle holder of the
  logo, and no animation.
- A stairs link doesn't touch what is followed, and arriving in an area without
  the followed entity doesn't navigate back.

## Game time readout and animation

- The readout shows `area.time` and jumps with each update. No clock, no timer.
- **An advance** (the entries sharing an `advance`) plays for a fixed wall time,
  the viewer's preference, however much game time it spans. An entry at game time
  `t` shows at `(t - t0) / (t1 - t0)` of it, so motions overlap. At the end the
  picture is exactly the state after the advance.
- A step cut short ends where the server stopped it, never at its target.
- **Hold:** a `changes` frame with a `logSeq` keeps the old state on screen
  _before_ the batch is applied, until the advance's log entries arrive, then
  plays them on it. If they don't come in time, the room shows the truth.
- Fog of war leaves gaps in the log. A page that isn't full means the rest up to
  `last` is hidden: count it as read, and end the hold if it left nothing to play.
- **Backlog:** advances queue and each plays in turn. With "Skip animations when
  behind" on, older ones snap to their end, never sped up. The one playing is
  never cut short.
- Never animated: the history read when the view opens, and anything before the
  first such frame.

## Area screen

A square map between two columns: what the user does on the left, what they look at on
the right. The page never scrolls; each column scrolls inside itself.

- **The map's size follows from the window alone.** Nothing in the columns may resize or
  move it, and only the user, or following, changes its centre and zoom.
- **What opens is a window** (`src/windows/`): docked in the right column until it is dragged off
  by its title, then over the page. The selection has one too, which changes with it until it is
  kept. A window follows the game, and says so when what it shows is gone.
- **Esc ends one thing at a time:** a walk or a rest, the window opened last, the selection.
- An area has no bar of its own: what belongs in one goes in the app's header (`PageBar`).
