# Resources: the game-state contract

Read this if your module reads, writes or subscribes to game state. The rules
bind every module; the reasons are in [`decisions.md`](decisions.md).
[`libs/resource-model`](../libs/resource-model/AGENTS.md) implements the
contract: services use it and never reimplement any of this.

This file is the core. Open one of these only for the resource you work on:

| file | sections |
|---|---|
| [`creatures.md`](creatures.md) | Physical attributes (SI units), Attributes and factions, Max hp, Regeneration, Characters, Factions, Bodies, Corpses, Stains, Skills, Appearance |
| [`areas.md`](areas.md) | Shapes, Stairs, Too big for an area, Walls, Cells, Materials, What lives on a floor |
| [`games.md`](games.md) | Games, Game status, New games |
| [`items.md`](items.md) | Items and stashes, Equipment, Weapons, Armour, Quality |

How state changes is in [`actions.md`](actions.md), the record of what
happened in [`log.md`](log.md).

## Shape
Everything in the game is a **resource**, as **flat JSON**: the envelope keys
and the resource's own keys side by side, with no `state` object.

```json
{
  "resourceKind": "entity",    // game | area | entity | item | cell
  "id": "entity:7f3c…",        // globally unique, kind-prefixed
  "version": 41,               // integer, +1 on every change
  "children": ["item:…"],      // contained resources, by id
  "entityKind": "mob",         // entities only: fixed | mob | npc | player
  "prototype": "mouse",        // entities and items: the template it was made from
  "name": "mouse",             // …and the resource's own keys
  "position": {"x": 3.0, "y": 2.0}
}
```

- The server picks the Java class from `resourceKind`, `entityKind` and
  `prototype`, and rejects what doesn't fit. A client never decides it.
- **Derived keys** (`stepReach`, `slots` on a creature, `appearance`) are
  written for clients and dropped on read, so they are never a source.
- Units are SI: metres, seconds, m/s, but mass is in **grams**.
- In the database `resources.state` holds this JSON without `id`, `version`,
  `children` and `resourceKind`, which have columns.

## Glossary
`game ⊃ area ⊃ entity ⊃ item`, and `area ⊃ cell`.

| kind | what it is |
|---|---|
| `game` | one run or world |
| `area` | one connected space, enclosed by its walls, with no size of its own |
| `entity` | something with a position in an area. `entityKind`: `fixed` (doesn't move), `player` (a character a user plays), `npc` (a scripted character a service plays like a player), `mob` (a creature that moves by itself) |
| `item` | a thing that can't act and can be picked up: in a stash, or carried by a creature |
| `cell` | one convex piece of an area's floor plan: `floor`, `wall` or `rock` |

Use these words in code, APIs and docs. Don't say "zone" or "map" for an area.
A **creature** is a `mob`, `npc` or `player`; "mob" means only the
`entityKind`. **Level** is a creature's strength, never a place: an area has a
`depth`, and its **floor** is `depth` + 1.

## What a player sees
An area with a user's living character in it, or on its way there, is served
as that character's **view** of it, to everyone: the player and
spectators alike, whoever's token it is. All reads (the resource API, the log)
and the area's change batches are of the view, so they agree with each other,
and nothing outside it can be read. Every other area is served whole, as are the areas
a user watches services play in. Until areas have several players
there is one character per area, so one view.

- **In sight** is what the character perceives, by the line of sight mobs have
  (`actions.md`, "Line of sight"), as far as its `vision` (10 m without one). It is in the view as it is now. The character itself always is.
- **Remembered** is what it has seen and doesn't see now: cells, walls, creatures, stashes and
  the items they hold, each as it was last seen, whatever has become of it.
  The cell or entity then has `"remembered": true` among its keys (an item has not: its holder does). A client
  draws it dimmed and offers no action on it.
- **A place seen again** shows what is there now: one that was remembered there
  and is gone leaves the view. So a creature seen stepping round a corner is
  not remembered: the place where it was last seen is in sight, and empty.
- **The area itself** is always in its view. Its `children` are those in the view, and
  `activeEntity` and `pending` name only those in sight: while it is the turn
  of one out of sight there is no `activeEntity`.
- **Versions** are the view's own: +1 for each change of what is shown, going out of
  sight and coming back included, so they tell nothing of what goes on unseen. The
  character's are its true ones, as it is always in sight, so they serve as an intent's `ifVersion`.
- **Changes.** Something first seen is `created`, though it may be old;
  something found gone is `deleted`; going out of sight sets `remembered`, coming back unsets it.
- **Death.** When the character dies the game's areas are served whole, and each
  that wasn't is published as a reload. An abandoned game whose character lives stays as it was seen.
- **Levels it left** stay as it last saw them.

The views are kept in `seen_resource`, written in the transaction of the advance
(`libs/world-engine`, `Fog`; `libs/world-db`, `SeenAreas`).

## Versions
- A resource's integer `version` rises by one on every change, in the
  transaction that writes it. It never goes down or repeats.
- It covers the resource's own state **and its list of children**. Adding or
  removing children bumps the parent, once for all of them in an advance. A
  child's own change bumps only the child.
- An entity that crosses to another area keeps its id and its sequence: its
  first version there is the last one plus one, or plus two if it carries
  items (they are added after it). Its items continue theirs the same way.
- **Never hash or canonicalise resource JSON.** The checksum below is
  arithmetic on ids and versions, never on state.
- A client compares a change's version with its cached one:
  - cached + 1: apply the delta;
  - higher: it missed something, so `GET` the resource;
  - equal or lower: ignore it.
- Two checks catch what that rule can't see:
  1. **The logSeq chain.** A batch carries the area's `logSeq` before the
     advance (`fromLogSeq`) and after it (`logSeq`). A client whose last
     `logSeq` isn't the batch's `fromLogSeq` missed a batch, and resyncs.
  2. **The version checksum.** The server sends a `checksum` with the area's
     `logSeq` on subscribe and at intervals. The client computes the same sum
     over what it holds, and resyncs on a mismatch.
- **The checksum** is the sum, modulo 2³², of `low32(id) × version` over the
  area and everything in it: **its cells**, its entities and their items, but
  not the game. `low32(id)` is the id's last 8 hex digits as an unsigned
  number. It is sent as 8 lowercase hex digits, and order doesn't matter. In
  TypeScript use
  `(sum + Math.imul(parseInt(id.slice(-8), 16), version)) >>> 0`; in Java,
  `int` arithmetic, printed unsigned.
- **Resync:** `GET {prefix}/{area}/versions`, then `GET` every resource whose
  version differs or that is missing, and drop those the map doesn't list.
  When many differ, page through the children listing instead.
- `GET` of a resource uses its version as the `ETag` (`"<version>"`);
  `If-None-Match` (also `W/`) gets a 304.

## Generic resource API
Five read-only operations. `world` serves them under `/api/world/resources`; a
JWT is required. Errors are `{"error"}`: 400 for a bad query, 404 for an
unknown id.

1. **List by filter:** `GET {prefix}?type=game&<stateKey>=<value>…`, paged.
   `type` is required. Any other parameter is an equality filter on a
   top-level key of the resource's JSON, except these, which combine with it:
   - `has=<key>` (repeatable): the key is present and not null. An empty key
     is a 400.
   - `game=<game id>`: only the game itself, its areas or their entities.
   - `child=<id>`: only the resource that holds `<id>` among its children. A
     resource's JSON has no parent key, so this is how a client finds the area
     an entity is in.

   At most 16 filters, each `has` counted; more is a 400. A malformed `game`
   or `child` id is a 400, an unknown one an empty page.
2. **List children:** `GET {prefix}/{id}/children?type=entity`, paged; `type`
   is optional. This is how a client loads an area's entities and cells.
3. **Get one:** `GET {prefix}/{id}`.
4. **Versions:** `GET {prefix}/{id}/versions` gives the versions of the
   resource and everything under it, not paged:
   `{"id":"area:…","versions":{"<id>":<version>,…},"checksum":"<8 hex>","logSeq":<seq>}`.
   `logSeq` is read in the same snapshot. It is 0 for an area whose log is
   empty, and absent for a game.
5. **Get several:** `GET {prefix}/by-id?id=<id>&id=<id>…`, 1 to 50 ids (else a
   400): `{"items":[…]}`, each as "Get one" returns it, in no particular order.
   Ids that don't exist are left out. For the resources one batch creates: a
   step can bring dozens of cells into sight.

**Pages:** `page` (default 0) and `size` (default 50; above 200 counts as
200). The body is `{"items":[…],"page":0,"size":50,"total":N}`.

In a page, a **game or an area has `childCounts` in place of `children`**: how
many it has of each `resourceKind`, a kind with none left out, e.g.
`{"cell":1400,"entity":33}`. An area's child ids would be most of the page.
`childCounts` is never part of the state, the version or a change.

## Change notifications over Postgres `LISTEN/NOTIFY`
- Publish in the **same transaction** as the write, and **only through
  `libs/resource-model`**: never call `pg_notify` or `LISTEN` yourself.
- NOTIFY isn't durable, and that's accepted: the logSeq chain and the checksum
  catch a lost one.
- **Channels.** An area's batches go on `area_<32 hex>`, the hex digits of its
  UUID (for any other id, the first 32 of its SHA-256). Turn notices go on
  `resource_turns`.
- **One batch per area per advance:**
  `{"area","changes":[<change>…],"fromLogSeq","logSeq","traceparent"}`.
  `logSeq` is the highest `seq` of the area's log after the advance, always
  above `fromLogSeq`; an area's first batch has `fromLogSeq` 0.
- **Changes are deltas, never a whole resource.** Loading one is always a
  `GET`. Each has `resourceKind` and `id`, and is one of:
  - **Update** of a resource held at `version` − 1:
    `{…,"version","set":{…},"unset":[…],"childrenAdded":[…],"childrenRemoved":[…]}`.
    `set` holds each changed top-level key with its whole new value, never a
    nested patch; `unset` the keys that are gone. A key that becomes null is
    in `unset`. Each of the four is left out when empty, but an update with
    nothing in it carries `"set":{}`, so it never reads as a stub.
  - **Created:** `{…,"version","created":true}`. Whoever wants it `GET`s it.
  - **Deleted:** `{…,"deleted":true}`, with no version.
  - **Stub:** `{…,"version"}`, an update too big for one notification: `GET`
    it.
- The parent's update in the same batch lists a created or deleted child in
  `childrenAdded` or `childrenRemoved`.
- A resource created and destroyed within one advance is never stored or
  notified; only the area log has it.
- An entity that crosses is `deleted` from the old area and shows up in the
  new one, which is published as a reload.
- **Parts.** NOTIFY allows 8 KB. A bigger batch is sent as several, each with
  the batch's `fromLogSeq` and `logSeq` and `"part":<n>,"parts":<total>`
  (1-based, absent when it fits in one). A subscriber moves its `logSeq` on
  after the last part.
- `traceparent` is the writing transaction's W3C trace context (absent if
  none); subscribers continue the trace from it.
- Clients subscribe to an **area**, never to single entities, through the
  `subscriptions` service ([`websocket.md`](websocket.md)).

### Reload
`{"area","reload":true,"logSeq","traceparent"}`, with no changes, says: load
the area afresh (`GET` it, then page through its children and their items) and
take `logSeq` as the new head of the chain. It is sent for an area someone
arrives in by stairs, whose resources are new or were written outside an
advance, and for the first area of a new descent, dive or orbiter game. A
publisher may send it in place of any batch too big to be worth splitting.

### Turn notices
With a batch that changes who is up, the publisher also sends a notice on
`resource_turns`, so a subscriber learns whose turn it is in an area it
doesn't listen to:

- `{"area","controller":{…},"traceparent"}` when the batch sets an
  `activeEntity`;
- `{"area","read":true,"traceparent"}` when the batch can't tell (a reload, or
  a stub of the area): read the area.

A batch that leaves `activeEntity` alone, or unsets it, sends none.

## Advances and ownership
- An area changes only by **advances** (`actions.md`, "Game time"): one runs
  when a controller's intent arrives, and there is no scheduled loop.
- An advance is one transaction and one batch. Clients never see half of one.
- **Advances of one area run one at a time.** Any `world` replica may run one;
  each first locks the area log's head row `FOR UPDATE` (`AreaLock`). Nothing
  inside an area needs a lock of its own.
- Never write an area's resources without that lock: an advance running at the
  same time finds other versions than it chose, and fails.
