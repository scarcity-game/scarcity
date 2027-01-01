# clients/web: log panel and replay

Read when changing `src/log/` or `src/replay/`. Contract: `docs/log.md` at the
repo root.

## Where the log is

Under the actions, short: the narrative alone. In a window, large: every tab, and the search. In a
browser window of its own: this page draws in it (`usePopup.ts`), so it has no connection of its
own and goes with the page. Or hidden. It is in one place at a time.

## Area log panel

- **The OOC tab is not the log:** it is the chat room (`docs/chat.md`; `AGENTS.md`, "Chat"), live
  in a replay too. With another tab open it is marked when others said something new, and so is the
  title bar of the log under the actions, whose button opens the large log on it.
- `LogStore` keeps only the newest entries (`MAX_ENTRIES`), and its first load
  starts that far from the end. It knows nothing about the view.
- **Following:** with a live socket it reads when a frame's `logSeq` is past what
  it holds, and polls only until the first `logSeq` arrives. Without a live
  socket it polls. One read at a time; a `logSeq` seen during a read causes one
  more read only if it is higher than what was already asked for.
- **Pruned log:** when the server's `first` is past the next entry we need, what
  we hold is no longer contiguous. Drop it and start from `first`.
- **The log is flat:** one row per entry in `seq` order, each one thing at one
  game time. A cause is a link on the row, never a nesting.
- An entry's missing `category`, `type` or `level` reads as the defaults in
  `logIndex.ts`. An entry revealed by a cause link, and the replay's current
  entry, are shown whatever the minimum level.
- **A name in the log is a button only when there is something to show.** A dead creature's shows
  its corpse; an item's, which a take, drop or throw makes anew, shows what it became, told by the
  entry's chain of causes. An item opens its window, as it has no mark on the map.
- **Narrative tab:** the Game entries told in the second person. It tells only
  what the user's entity does, suffers, sees or hears, and of experience and skills
  only its own; a spectator is told of everyone. A noise from out of sight is told
  from its `hear` entry alone, never with a guess at who made it or where.
  It greets a creature the first time it comes into view, and nobody already in
  view when the log starts in the middle.
- **Client messages** live in memory only and have no `seq`: no cause link, not
  selectable, never replayed. A failure is reported once, not on every retry.

## Replay

- The client applies entries to the latest snapshot. **It never computes rules**
  and does not interpolate between entries.
- The range is fixed when loading starts; later entries are ignored.
- **Pruned while loading:** if the snapshot is gone from the log, restart once,
  then fail. No snapshot is a result, not an error.
- A snapshot has no child lists, so every other resource in it is taken as a
  child of the area.
- `seekTime(t)` applies every entry with `time <= t`, so entries at one time
  apply together. Going back rebuilds from the snapshot.
- Live sync and the live log keep running underneath, so "Back to live" is
  instant and refetches nothing.
- `now` and the tick interval are injected, so tests drive playback.

## Windowing

Both modes render only a window of rows between two spacers; an index is built
once per entries array. **Never `scrollIntoView`:** it scrolls the page. Nudge
the panel's own `scrollTop`.

## Not done

`kind` filters, and a "jump to newest" control.
