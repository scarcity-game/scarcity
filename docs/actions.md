# Actions: how game state changes over time

Read this if your module changes game state or shows what resources are doing.
Related contracts: [`action-types.md`](action-types.md) (behaviours, effects
and the catalogue), [`resources.md`](resources.md) (resources, versions, the
read API, notifications), [`log.md`](log.md) (the record of what happened).
Reasons are in [`decisions.md`](decisions.md).

## Game time
- Time is a float in **seconds**. A game has one **game time**, which clients
  show, and each area has its own **area time** (`time` in its state): the
  time of the last event it processed. The two differ only while an area is
  warmed up or caught up ("Crossing areas"). Neither follows the wall clock.
- **An advance** is one transaction, and the only way time passes. It starts
  an intent's action at the area's `time`, then processes due events in order
  until the game needs a decision: a controlled resource is idle. It finishes
  every event at that same time, then sets `time` to it. If no events are left
  first, `time` is that of the last one.
- **Mobs' turns are decided inside the advance.** When the active entity is
  played by an intelligence service, `world` asks the service there and then,
  starts its answer like an intent, and goes on. So an advance runs to the next
  turn of a player, and the player's view updates once, at their turn. It stops
  at a mob's turn when the service can't answer now, when
  the answer breaks the start rules, or when the advance has run for
  `world.intelligence.advance-budget` of wall time. That turn is dispatched
  from the outbox ("Intelligence services").
- **An area runs only while a player or an npc is in it or arriving**, or while
  a mob is after one that just left ("Pursuit"). Otherwise its time stands
  still, it gives no turns, and the actions in progress in it are paused.
- Clients may animate the last advance at any pace. The server's state is the
  truth.

## Crossing areas
Stairs lead to another area. An entity takes them by the `traverse` action.
- The prototypes `stairs-down` and `stairs-up` say which way stairs lead. `to`
  is the paired stairs and `toArea` their area (`areas.md`, "Stairs").
  `traverse` rejects stairs up with a null `to`.
- **Areas are made lazily.** Stairs down with a null `to` lead to an area not
  made yet. The first `traverse` makes it, and links every stairs of the old area
  that leads there. Its log begins with a `snapshot` that says how (`log.md`).
- **One transaction** takes the entity out of the old area, makes the new one
  if needed, and puts a **placeholder** at its stairs. The placeholder holds
  the entity and its items and takes no part in play. The entity is always
  somewhere, so a crash can't lose it. The old area is locked first, so two
  crossings in opposite directions at once could deadlock. One player per game
  rules that out.
- **Warm-up and catch-up.** The new area then runs up to game time in the same
  transaction, its mobs acting without the player. It starts at most
  `Arrive.WARM_UP` (100 s) before game time. An area further behind first skips
  to that point with nothing happening (a `catch-up` log entry). This never adds
  to game time. Actions paused when the area was left end as it runs.
- **Arrival.** At game time the placeholder is replaced by the entity: same id,
  its version continuing from the old area (`resources.md`, "Versions"). If
  somebody stands there, it appears beside them on the first clear spot, or on
  the stairs if there is none.
- **Leaving.** When the last player or npc leaves, the area stops at the
  departure, unless a mob goes after it.
- A warm-up stops at the turn of a mob whose service is down, and the arrival
  waits for it.
- The player sees the old area until the new one has caught up, and the new
  one only from arrival; the web client shows a loading screen meanwhile.
- **One player per game, for now.** Two players in areas on different clocks
  is not settled.

### Pursuit
- A player or npc that leaves is noted on the stairs it took (`taken`:
  `areas.md`, "Stairs"). The area goes on after the departure while a mob is
  left that can `traverse`, is hostile to it (`creatures.md`, "Factions") and
  is within `Pursuit.RANGE` (8 m) of those stairs. It goes on for at most
  `Pursuit.WINDOW` (10 s), or until a crossing in progress then ends.
- Whether to follow is the mob's controller's decision, and it follows by
  `traverse` like anyone. A mob isn't told that its quarry left: it has to see
  the stairs.
- A follower arrives as much later as it left later, so the traveller keeps
  its head start. A mob never starts a warm-up.
- An area that went on is ahead of the game. Someone who comes back before the
  game has caught up arrives at the area's time, and game time jumps.

## Turns
- **The queue.** The controlled resources that are idle, ordered by `since`
  (the game time each became idle), then by id (string order). The first is the
  area's `activeEntity`, the rest are its `pending`:

  ```json
  "activeEntity": {"entity": "entity:…0004", "controller": {"kind": "service", "principal": "brawler"}, "since": 12.0},
  "pending": [{"entity": "entity:…000a", "controller": {"kind": "user", "sub": "<uuid>"}, "since": 12.0}]
  ```

  No `activeEntity` key means nobody is active. Every advance writes both.
- **Only the active entity may act.** An intent for a pending or busy resource
  is a 409. When the active entity acts, the advance stops at once if anyone is
  pending. So two resources never decide at the same moment.
- **An area that doesn't run has no active entity**, and an intent for anyone
  in it is a 409.
- A player learns of its turn by the `turn` frame (`websocket.md`).
  An intelligence service is POSTed it.
- **Adding a controlled entity outside an advance** needs a queue refresh in
  the same transaction (`AreaAdvance.refreshQueue`). It writes the queue if the
  stored one isn't what the entities give (a `queue` log entry) and offers the
  turn to the outbox. No time passes and nothing starts. `world` doesn't go
  through existing areas at startup.
- One slow controller holds up its area. A turn timeout for players and npc
  services is open work (#151).

### Dormant mobs
A mob whose action in progress is `sleep` is **dormant**: it is not idle, so it is
in no queue, gets no turn, costs no request and doesn't hold up an advance.
- **Its intelligence service decides that it sleeps**, never `world` ("Intelligence
  services"). Players and npcs can't.
- **It has no end of its own.** Its `end` is a number far past any game time (at
  least `ActionInProgress.FOREVER`), and the engine never runs an area on to it.
- **It wakes when it hears a noise** ("Hearing") **or is interrupted**
  ("Interruption"), and is idle from that time, in the middle of an advance too. The
  noise that woke it is in its memory. Sight doesn't wake it.
- **Waking and walking make no noise**, so mobs don't wake each other but by a fight
  or a yell. That keeps clusters able to settle.
- It heals as before, defends itself as if awake, and is after nobody, so it doesn't
  keep an area running ("Pursuit").
- A mob made before `sleep` existed doesn't have it in its `actions`, and never
  sleeps.

## Actions
A resource changes the game state only through **actions**. One with no actions
can still be acted upon.

```json
{
  "actions": ["step", "wait"],                     // what it can do (action types)
  "actionInProgress": {                            // absent when idle
    "type": "step",
    "params": {"to": {"x": 7.6, "y": 5.5}},
    "start": 1042.0,                               // game time
    "end": 1043.0,
    "timing": "channel",                           // when it changes the state
    "seq": 5010                                    // its action-start entry in the log
  },
  "behaviour": {                                   // how it picks its next action by itself
    "kind": "repeat",                              // action-types.md, "Behaviours"
    "actionSpec": {"type": "wait", "params": {"duration": 1.0}}
  }
  // or "controller" instead of "behaviour"
}
```

- **One action at a time** per resource.
- **Duration** is set by the action type from its params and the resource's
  state at the start, and is fixed from then on. Only an interruption ends an
  action early.
- **An instant action** (`train` is the only one) takes no game time. Its
  resource keeps its `since`, so it is active again at once. An instant action
  must use something up, or a controller could take it for ever.
- **`timing`** belongs to the action type:
  - `start`: the state changes at the start. The action is committed, and the
    rest of its duration is recovery.
  - `end`: the state changes at the end. Until then it is a wind-up: if it is
    cancelled or interrupted, the effect never happens.
  - `channel`: the state changes over the whole duration. Before the first
    event at each game time the engine moves every channel on to that time, in
    id order, so whatever happens then sees the resource where it has got to.
    The stored state of a resource mid-channel is where it was at the area's
    `time`.
  - `none`: the action only takes time.
- **The next action comes from one place:** the resource's `controller` or its
  `behaviour`, never both. A resource with neither runs only the actions that
  effects start on it.
- **One write per resource per advance.** However many events it had, a
  resource is written once with its final state: one row update (version +1)
  and one change in the published batch. Intermediate states are only in the
  log.
- **Every change is logged** in the same transaction (`log.md`).

### Start rules
`Catalogue.start` is the only home of these rules, for intents, behaviours and
effects alike. The type is known. It is in the resource's `actions`, or offered
by an item it wears (a shield offers `bash`: `Creature.availableActions`) or
carries (`Item.offered`: a potion offers `drink`, gear `equip`, a throwable item
`throw`). The params decode and pass the type's own checks. The duration is positive and
finite, or 0 for an instant type.

### Events
- An action has two events, its start and its end. When an action ends, the
  behaviour's next one starts at the previous action's `end`, so a chain is
  never stretched. An idle resource with a behaviour starts at the area's
  `time` when the advance begins.
- **Order at the same game time.** Ties are common, because chained actions
  land on the same round values. The order is fixed so that every outcome has
  one order:
  1. Events run by time, then by resource id (string order). A `contact` has
     the smaller id of its two resources. The id order is arbitrary but stable.
     A speed or initiative rule would replace it on purpose, not by accident.
  2. An event runs completely, with everything it triggers depth first, before
     the next one starts.
  3. An action's end and its successor's start are one event.
  4. At the stop point, the remaining events at that same time still run.

  `ThrowTreeTest` (`libs/world-engine`) is a worked example: a throw ends at the
  same time as a rat's wait.

### Interruption
Five things interrupt an action in progress. It ends at the current game time.
A mover whose speed changes on the way (`creatures.md`, "Timed effects") isn't
interrupted: the forecast of contacts holds up to the change, and is made again there.
1. **An effect acts upon the resource**, as a target or by changing it, even if
   it changes nothing. Not interrupted: the resource whose own action set the
   effect off, and a resource the effect creates. An effect that starts an
   action on a busy resource interrupts the current one first.
2. **A contact.** A mover's edge reaches the shape of another entity that
   doesn't `overlap` (`areas.md`, "Shapes"). Walls are such entities, and there
   is no other boundary. The engine works out the first contact of every moving
   channel from the current lines and speeds, again after every event. Both
   movers of a contact are interrupted. An entity that isn't moving is not.
3. **A noise**, but only a dormant mob that hears it ("Dormant mobs").
4. **News**, but only a **watchful** action (`Action.watchful`: `rest`): its entity gets a
   `hear`, or a mob comes into its sight that wasn't at the last look. The engine looks
   after every event, so a mob may come a step into sight first. One in sight when the
   action or the advance begins is no news.
5. **Being near enough**, but only a `step` with `upTo`: it ends the moment its mover has come
   within `gap` of that entity, edge to edge, forecast as a contact is. Not when a wall or other
   fixed obstacle is on the line between their centres then, nor when the mover was nearer
   already. One that is gone stops nobody.

An interrupted `channel` stays where it got to. An interrupted `end` action
never applies its effect. A `start` action is not interrupted in its recovery:
an effect that acts upon it is only logged (`actedUpon`). An interrupted
controlled resource is idle from that time, and queues with that `since`.

### Controllers
A **controller** says who decides what a resource does next:

```json
"controller": {"kind": "service", "principal": "brawler"} // a service plays it
"controller": {"kind": "user", "sub": "<user uuid>"}        // a player plays it
```

- When idle, a controlled resource waits for its controller, and the area
  doesn't advance until it decides.
- **Decisions belong to the controller, outcomes to the game.** The controller
  chooses what to do, where to move and whom to attack with what. The game
  decides what comes of it (hits, damage, breakage), so no params say how good
  an attack is.
- A `service` controller is a JWT with `kind=service` whose `sub` is the
  principal (root `AGENTS.md`, "Auth"). A `user` controller is a user JWT whose
  `sub` matches.
- Mobs are played by the **intelligence service** their species names.
- A service puts the `choices` it drew from, and why others were infeasible
  (`considered`), in the intent's `reported`. It reports no draws.

### Intelligence services
An **intelligence service** plays mobs. It holds no socket, keeps no state and
never calls `world`. `world` POSTs it each turn of an entity it controls, with
the context it needs, and the response carries the chosen action.
- **All are made of the same behaviours** (sleep, yell, flee, fight, search, roam,
  pause, …; [`libs/behaviour`](../libs/behaviour/AGENTS.md)). What tells one from another
  is which it has, in what order, and how it draws among them.
- **The registry** (`world.intelligence.services`) maps each principal to
  `{base-url, overlapping}`. `world` asks a service that isn't in it
  nothing: its turn waits for an intent, as a player's does.
- **The turn request.** `POST <base-url>/turn` with `world`'s service token
  (`sub=world`, `kind=service`) as `Authorization: Bearer`. The service rejects
  any other caller with `403`. The body:

  ```json
  {
    "area": "area:…", "entity": "entity:…", "version": 812, "since": 12.0,
    "range": 12.0,
    "self": { …the entity… },
    "items": [ …what it carries, in the order it holds it… ],
    "entities": [ …the walls of those cells, and the other entities it perceives… ],
    "cells": [ …the cells within `range` that it perceives or has seen… ],
    "factions": { "goblin": {"hostileTo": ["player"]}, "…": "…" },
    "memory": { "lastSeen": [ {"entity": "entity:…", "position": {"x": 3.5, "y": 5.5}, "time": 11.0} ],
                "heard": [ {"kind": "fight", "loudness": 2.4, "direction": "north-east", "time": 11.5} ],
                "unseenAttack": {"direction": "west", "time": 11.5},
                "mind": {"mode": "flee", "since": 9.0, "nerve": 0.31, "goal": {"x": 5.5, "y": 2.5}, "alarmed": 11.0, "awake": 0.0, "stuck": 8.0, "provoked": 11.0} },
    "passage": 0.32
  }
  ```

  - `range` is how far the context reaches: as far as the entity sees then
    ("Line of sight").
  - Resources are in their full JSON, as the resource API returns them. Walls
    name their cell, unresolved. `items` is absent for a mob that carries nothing.
    What others carry isn't sent, only what shows on them (`wearing`, `wielding`).
  - `factions` is the faction relations (`creatures.md`,
    "Factions"). `passage` is the area's (`areas.md`, "Too big for an area"),
    absent when it has none.
  - Entities with `overlap: true` (blood, corpses, stashes) are sent only
    to a service registered with `overlapping: true`, because they pile up.
    Stairs that `self` perceives are sent to every service, for "Pursuit", and so
    is a stash with a `prize` (`items.md`, "The prize").
  - An entity made in the advance isn't stored yet. It is sent with its id and
    `version` 1.
- **The turn response.** `200` with `{"actionSpec": …, "reported": …, "mind": …}`.
  `world` applies it as an intent of the principal, with `ifVersion` the turn's
  `version`. Inside an advance there is no version to check.
- **Falling asleep.** A service answers `sleep` for a mob with nothing to do: awake for
  30 s of game time (each service's `sleep.quiet`) in which it saw no foe, heard
  nothing and wasn't attacked unseen, with nobody to follow, no player's or npc's character in sight, and not
  fleeing (`Slumber`, `libs/behaviour`). `mind.awake` has since when it is
  awake: its first turn since it was made or last slept.
- **The outbox.** If the advance commits with an active entity whose service
  couldn't answer, the same transaction writes a row to `world`'s turn outbox. A
  dispatcher builds the context from the committed area, calls the service
  outside any area transaction, and applies the answer like `POST /intents`. The
  row goes when the intent is applied, when the turn is stale, and when the
  game closes (`games.md`, "Game status").
- **Retries never give up, and there is no default action.** Each call has a
  timeout. A failed call, an answer that isn't an intent, or one refused with
  `422` is retried with backoff and jitter, without a cap
  (`world.intelligence.*`). `world` never skips the turn or picks for the
  service. While a service is down, the areas waiting for it pause. A bug that
  has every answer refused freezes its area too, on purpose: if the game went
  on without the mob, the player would profit from our bug.
- **A stuck turn** is one whose answers were refused `stuck-after` times in a
  row for the same reason, whatever the numbers in it. A service that fails
  doesn't make a turn stuck. `world` reports it once, with the action and the
  reason: an error in the log, the span of that dispatch marked as an error,
  and the counter `world.turns.stuck`.
- **The player is told** that they found a bug. A client that waits for others'
  turns asks `GET /api/world/games/<game id>/stuck-turn`: `{"stuck": true,
  "entity": "entity:…"}` while a stuck turn holds up the area that a user's
  character is in or on its way to, else `{"stuck": false}`. `entity` is absent
  when the character doesn't see it. The answer never says what was refused.

### Line of sight
`self` perceives an entity it sees or feels (`Sight`, `libs/world-model`):
- It **sees** one whose position is within its `vision`, when a straight line from its centre reaches the entity's centre or
  either side of it without meeting a wall. Only walls hide things, and opaque
  scenery ([`areas.md`](areas.md), "Scenery").
- It **feels** one within 0.1 m of it, edge to edge, whatever is between. A
  step into what touches it is refused, so its service has to know.

It sees a cell when such a line reaches the cell's middle, a corner or the
middle of an edge. A wall that stands between it and an entity it perceives is
always sent, so its service knows what it can't strike through.

### Hearing
An action or effect that makes a noise says how loud it is, by triggering the
`noise` effect (`Noise`, `Hearing` in `libs/world-model`).
- **A player's or npc's `step`** makes a quiet one as it starts, along the way it
  sets out on: louder with mass, quieter with dexterity. A mob's makes none, or
  mobs would keep each other awake.
- **A blow** makes a loud one where the striker stands, and a throw where it
  lands: bludgeoning over slashing over piercing, a blow of mixed types as its
  loudest. A miss makes half the noise of a hit, a thrown thing less the lighter
  it is.
- **A `yell`** makes the loudest. A mob yells only when it notices a foe itself,
  once per encounter, never because it heard something, or mobs would keep each
  other awake.
- **Loudness falls with the square of the distance:** a noise reaches a listener
  as `loudness / d²`, with `d` at least 1 m. One made along a leg walked is heard
  from the leg's nearest point. Walls don't muffle it.
- **Hearing is certain, never a draw.** A listener hears what reaches it at 1 or
  more, once multiplied by its skill factor for `listening` (`creatures.md`,
  "Skills") and by `1 + ln(1 + intelligence / 10)`.
- **What it learns** is the kind, a mob's voice (a `howl`), how loud it was there, and the nearest of eight
  directions (`north`, `north-east`, …; north is the way y grows), absent when it
  was right there. **Never where it was or who made it.** So a rule that tells a
  listener anything puts it in `hear`, not in `noise`, which names both.
- **A mob hears by the same rules and learns the same**, but into its memory
  (`heard`): it gets no `hear`. That isn't acting upon it, so it interrupts and
  writes nothing, except that a dormant mob wakes ("Dormant mobs").

### Unseen attacks
A blow or a throw (`libs/combat`, `Attack`) at a creature that doesn't perceive
its attacker at that moment ("Line of sight") tells it **the direction** the
attack came from, one of the eight, absent when right there: hit or miss, once
per attack, with no draw. **Never who, how far away or where.**
- A user's creature gets a `feel` effect, which also says whether it hit.
- A mob learns it into its memory (`unseenAttack`), as it does a noise.
- An npc is told nothing.
- A mob acts on it as its intelligence says ([`libs/behaviour`](../libs/behaviour/AGENTS.md));
  none falls asleep within `sleep.quiet` of it.

### Memory
`world` keeps a mob's memory and sends it as `memory`:
- **`lastSeen`** has the creatures it is hostile to, each where and when it last
  perceived it, latest first, at most 16. `world` updates it on each of the
  mob's turns, so those it perceives now are in it too.
- One out of sight stays where it was last seen, until the mob has come within
  1 m of that place and not found it. Seeing the place empty from afar isn't
  enough. A mob isn't told that one died or left.
- **`heard`** has the noises it heard, latest first, at most 8, each for 60 s of
  game time. It is left out when empty. A noise is in it from the moment it sounds,
  so a later turn in the same advance has it, and it is saved even if the mob has
  no turn.
- **`unseenAttack`** is the latest attack by one it didn't perceive ("Unseen
  attacks"): `direction` (absent when from right there) and `time`. It is kept
  and saved as a noise is, and left out when there is none.
- **Cells** a mob has been sent are sent again whenever they are within `range`. No
  mob knows an area from the start. A new area's warm-up is its time to look
  round. A cell that gets a new id has to be seen again.
- **`mind`** is what the mob is about. Its service decides it and `world` only
  stores it: no rule reads it. In the response it is optional: without it, the
  old one stays. If the action is refused, the new mind is dropped.
- `Mind` is typed. A new intelligence adds the modes and optional fields it
  needs. A stored one must still read, so taking a mode or a field out needs a
  migration of `mob_memory`.
- **A key a pod doesn't know in the memory, the mind, the turn request or the
  response is ignored**, so an older pod reads what a newer one wrote, and drops the
  key if it saves the memory. So a mob has to do without any new key: never keep in
  its memory what must not be lost. The entities, items, cells and actions inside stay
  strict, as do new values of a known key, such as a `mode`.
- Memory is saved in the transaction that commits the action, apart from the
  resources. **No read, subscription or log shows it to a player.** It goes with
  its mob, and a mob that crosses to another area starts afresh.

### Intents
An **intent** is a controller's choice of the next action for a resource it
controls. `POST /api/world/intents` (a user's or a service's JWT):

```json
{
  "entity": "entity:00000000-0000-4000-8000-000000000004",
  "actionSpec": {"type": "step", "params": {"to": {"x": 7.6, "y": 5.5}}},
  "ifVersion": 812,                                   // optional: the entity version the choice was made on
  "reported": {"choices": ["step", "wait", "throw"]}  // optional
}
```

- The intent runs one advance. Its action starts at the area's `time`.
- `reported` is free-form JSON that explains the choice. It is logged verbatim,
  isn't checked and changes nothing.
- Intents on one area run one at a time, so two for one resource can't both
  start. A rejected intent writes nothing.

| status | when |
|---|---|
| 200 | the action started and the area advanced: `{"area", "time", "logSeq", "version"}` (`version`: the entity's after the advance) |
| 400 | malformed body |
| 401 | no valid credentials |
| 403 | the caller doesn't control the entity |
| 404 | unknown entity |
| 409 | the entity is busy or not the active one, `ifVersion` doesn't match, or the game is `closed` or `archived` (`games.md`, "Game status") |
| 422 | a start rule failed |

Errors have the `{"error": "…"}` body of the resource API.

### Odds
`GET /api/world/odds/strike?striker=<entity>&target=<entity>` (a user's or a
service's JWT) says what a `strike` would draw, worked out by the combat rules
themselves (`StrikeOdds`, `libs/combat`). **Clients never copy the formulas**, nor does an
intelligence service: it works the odds out with `libs/combat` from its turn request. It
draws and changes nothing, and answers whether or not the target is in reach.

```json
{
  // the `hit` draw, the probability that it is above 0, and what its mean is the ln(accuracy / evasion) of
  "hit": {"mean": 0.23, "sd": 0.7, "chance": 0.629, "accuracy": 3.58, "evasion": 2.845,
          "crushing": {"above": 1.212, "chance": 0.080}},   // the draws that hit and are crushing (`melee-attack`)
  // the hp a hit takes, after armour: the average of all hits, and the draw of a plain and of a crushing one
  // without procs, split gaussians truncated at 0 (`action-types.md`, "Effects"), each with its own mean
  "damage": {"mean": 4.87, "plain": {"mode": 4.21, "left": 0.3, "right": 0.58, "mean": 4.433},
             "crushing": {"mode": 6.315, "left": 0.45, "right": 0.87, "mean": 6.65},
             // what else a hit can set off (`action-types.md`, "Procs"): each, by itself, multiplies either draw by
             // its `damage`. Empty for a striker or a weapon without any
             "procs": [{"name": "crit", "chance": 0.031, "damage": 2.0}]},
  "duration": 1.08                                    // seconds the strike takes
}
```

400 when a parameter is missing, 401 as above, 404 for an unknown striker, 422
when the striker has no attributes, or the target has no hp or isn't in the
striker's area.

`GET /api/world/odds/throw?thrower=<entity>&target=<entity>&item=<item>` says
the same of a `throw` (`ThrowOdds`), with two keys more:

```json
{
  "hit": …, "damage": …, "duration": 1.84,
  "range": 13.9,    // metres the thrower throws the item, edge to edge
  "distance": 4.2   // metres to the target; beyond `range` the throw is refused
}
```

It is a 422 too when the thrower doesn't carry the item, or it can't be thrown.

Out of the player's sight (`resources.md`, "What a player sees"), a target is a
`422` and a striker a `404`.

`GET /api/world/odds/threats?entity=<entity>` says how dangerous each creature in sight is to a
character of the entity's level (`Threats`):

```json
{"time": 1042.0, "threats": [
  {"entity": "entity:…", "threat": "hard"},
  {"entity": "entity:…", "threat": "easy"}]}
```

- `threat` is how many of 100 fights to the death a character of that level with its usual gear
  should win: `easy` 98 or more, `fair` 80 or more, `hard` about half or more, `deadly` fewer.
  **Clients show it and never work it out.**
- It goes by the two character levels and what the creature was made as: how hard its species is
  (`challenge`, measured by `libs/combat-sim`) and its own enchantment. The hp, timed effects, gear and
  place of either change nothing, so it stays the same until one of the two gains a level.
- Every creature in sight with hp is listed, friend or foe, by id. One that is only remembered isn't.
  One without attributes can't strike and is `easy`.
- It is for one against one.

400 without `entity`, 401 as above, 404 for one that is unknown or out of sight, 422 for one that has no
attributes.

### Options
`GET /api/world/options?entity=<entity>` (a user's or a service's JWT) says what the entity
could do now from where it stands, were it its turn. It tries every choice with the rules an
intent is started by, over what the player sees. **Clients never copy a reach, a wall
check or what fits a slot.** It draws and changes nothing.

```json
{"time": 1042.0, "options": [
  {"type": "strike", "params": {"target": "entity:…"}, "distance": 0.41, "reach": 0.9},
  {"type": "strike", "params": {"target": "entity:…"}, "distance": 5.1, "reach": 0.9, "refusal": "too-far"},
  {"type": "equip", "params": {"item": "item:…"}}]}
```

- `type` and `params` are what to send as `actionSpec`.
- `distance` and `reach`, in metres, are measured as that action measures them. Only an action
  aimed at something has them.
- `refusal` is absent for what can start. `too-far` and `in-the-way` (a wall between) are the
  only two there are: what can't start wherever the entity stands isn't listed.
- **An action lists its own choices** (`Action.choices`, `Action.range`). One that isn't a choice
  among things (`step`, `rest`, `yell`) has none.

400 when the parameter is missing, 401 as above, 404 for an entity that is unknown or
out of sight.

### Sheet
`GET /api/world/sheet?entity=<entity>` says what a creature's numbers are and do
now: its health, level, defence, what each stat affects and what it can do
(`CreatureSheet`, `libs/combat`). Like the odds, it is worked out by the rules
themselves, draws and changes nothing, and is as of the area's `time`.

- `&equip=<item>` or `&unequip=<item>`, at most one, previews: the sheet of the creature as
  it would be right after that at `time`, by the `equip` or `unequip` effect and the refresh
  the engine does, on a copy. It has `unequipped` too, the ids of the items that would come
  off. Nothing is written, drawn or logged. `400` for both, for an item the entity doesn't
  carry (the same whether or not there is one), and for one whose action couldn't start.

- **Nothing in it is rounded.** The client rounds what it shows.
- **A derived number is a breakdown:** `{"value", "steps", "sources"}`. The steps go on from
  each other's `result`, starting from a `base`, and end at the value:

```json
{"value": 1.705, "steps": [
  {"label": "one", "operation": "base", "value": 1.0, "result": 1.0},
  {"label": "strength", "operation": "add", "value": 0.705, "result": 1.705, "steps": [
    {"label": "strength", "operation": "base", "value": 4.1, "result": 4.1},
    {"label": "diminishing", "operation": "soft", "value": 4.0, "result": 0.705}]}]}
```

- A step's own `steps` say what its `value` is made of. `operation` is `base`,
  `add`, `subtract`, `multiply`, `divide`, `power` (to the value) or `soft`:
  `ln(1 + result so far / value)`.
- `sources` is the same number as a sum, for a client to show as a table: what each
  thing `adds`, in the number's own unit, below 0 when it lessens it. One that multiplies
  or divides also has its `share` of what it works on (0.42 for "+42%"), and its `steps`
  say where that comes from.
- `label`, `effect` and `stat` are stable keys; the client has the words. `name`
  is the skill or the item, for a label that stands for many.
- A rule that starts to read a stat adds its effect to `StatEffects`.
- `skills` has each discovered skill's `level` and the `factor` it comes to, `now` and
  `trained` by one more point, whether or not there is one to spend; without what works
  on it, which `stats` counts.
- A skill that isn't discovered is never mentioned.
- Seconds are game time, as if nothing strikes it meanwhile. `secondsUntilWhole`
  is null when it is whole.
- **An action describes itself** (`Action.describe`), and `actions` lists what
  each says: `facts` (numbers with a `unit`), `needs` and `effects` (keys), and
  the `blow` it strikes: its `damageDraw` is a plain hit's, whose
  `mean` is the breakdown, and its `crushing` the chance of a crushing
  one against an evasion of 1. Its `procs` are as in the odds. A new action implements it and
  nothing else changes on the server; the client only gets its words.
- `throw` is described for the first throwable item the creature carries, by its
  name; without one it has no blow and no reach.
- Every breakdown that timed effects change has a `timed-effect` step for each, by its
  `name` (`creatures.md`, "Timed effects"), and an `enchantment` step for one of what it
  wears (`items.md`). How long each lasts is on the entity.
- **It tells of what the creature is, never of what it means to do:** nothing of
  its `mind`, its memory or what it heard.
- `defence.mitigation` works a blow of a stated size (`blow`) through the armour,
  for each damage type.

Whoever is served the entity may read its sheet. One out of the player's sight
(`resources.md`, "What a player sees") has none, even when it is remembered: a
sheet is of now.

400 when the parameter is missing, 401 as above, 404 for an entity that is
unknown or out of sight, with the same body, so that it tells nothing.

### Going somewhere
`POST /api/world/go` (a user's or a service's JWT) walks a creature toward a point, or up to
another creature, for at most ten seconds of game time. **The caller sends it again while the
answer says `more`**, and stops a walk by not doing so: `world` keeps nothing between two.

```json
{"entity": "entity:…", "ifVersion": 812, "to": {"x": 7.6, "y": 5.5}}
{"entity": "entity:…", "ifVersion": 812, "to": "entity:…", "distance": "strike"}
```

- `distance`, with a creature only, is in metres, edge to edge, or `"strike"` or `"throw"`:
  nine tenths of the reach of what it strikes with, or of the range of `item`, which it
  carries. Anywhere within the whole reach is near enough.
- **Near enough counts only with no wall between.** Else it walks on round the wall.
- It is ordinary `step`s of a second at most, along the way as planned now ("The way there"), **all in one
  advance** (`March`). The first is an intent like any other. Another follows only while no mob is in
  sight, the last one went as far as it was to, no hp was lost and nothing of `pickUp` is in reach.
  Toward a creature in sight the step ends the moment it is near enough
  (`upTo`), however the two move.
- **A creature that is only remembered** is walked to where it was last seen, never to where it is.
- **To a point with a mob in sight** a walk is one step.

**What lies on the way is picked up in passing** when the walk says so: `pickUp` lists the kinds
the player wants (`throwable`, `potion`, `jewellery`, `weapon`, `armour`, `other`; an item is of the
first that fits). With any of them in reach and no mob in sight, a request is an ordinary `pick-up`
of its usual time instead of a step, and the walk goes on. An item somebody dropped has
`putDown: true` until it is taken: a walk leaves it. `"to": "loot"` walks to whatever of `pickUp` the
player knows of, the shortest way first, until there is none left:

```json
{"entity": "entity:…", "ifVersion": 812, "to": {"x": 7.6, "y": 5.5}, "pickUp": ["throwable", "potion"]}
{"entity": "entity:…", "ifVersion": 812, "to": "loot", "pickUp": ["throwable", "potion"]}
```

The answer is an intent's, with `more`, and once that is false why in `ended`:

```json
{"area": "area:…", "time": 1043.0, "logSeq": 5021, "version": 813, "more": false,
 "ended": "mob-in-sight", "mob": "entity:…"}
```

| `ended` | when |
|---|---|
| `arrived` | it is at the point, or near enough |
| `no-way` | no way is known ("The way there") |
| `blocked` | something it touches keeps it from a step, or it can get no nearer |
| `gone` | the creature isn't in the player's view, or isn't where it was last seen |
| `out-of-sight` | it is near enough to where the creature was last seen, and doesn't see it |
| `hurt` | the walk cost it hp, whatever it regained meanwhile |
| `mob-in-sight` | a mob is in sight that wasn't before: `mob`, the nearest. Never the one gone up to |
| `cut-short` | its last step was interrupted |
| `one-step` | to a point or to loot, with a mob in sight when it set out |
| `nothing-left` | there is no more of `pickUp` that the player knows of |

When it is over before a step, no game time passes and nothing is written. The statuses are
an intent's, then too. 422 also when the entity has no `speed`, the creature has no `radius`
or is itself, or `item` isn't one it can throw. An entity that isn't in the view is a 404.

A mob that comes into sight doesn't end the step under way, so it may be in sight for up to a
second of the walk.

### Resting until whole
`POST /api/world/rest` (a user's or a service's JWT) rests a creature until it has all its hp back,
for at most a minute of game time. **The caller sends it again while the answer says `more`**,
as for `go`.

```json
{"entity": "entity:…", "ifVersion": 812}
```

It is one ordinary `rest` with `untilWhole`, an intent like any other. The answer is that of `go`,
with these in `ended`:

| `ended` | when |
|---|---|
| `whole` | it has all its hp, or has none to get back |
| `hurt` | it lost hp, whatever it regained meanwhile |
| `mob-in-sight` | a mob is in sight that wasn't before the rest: `mob`, the nearest |
| `cut-short` | anything else ended the rest early: a noise |

One that is whole already is over at once: no game time passes and nothing is written. The
statuses are an intent's, then too.

### The way there
`GET /api/world/way?entity=<entity>&x=<m>&y=<m>`, or `…&to=<entity>&distance=<distance>&item=<item>`
as in `go`, or `…&to=loot&pickUp=<kind>,<kind>` (a user's or a service's JWT), says how the entity would get there by `go`, round walls and
whoever stands in the way now (`libs/pathfinding`). It draws and changes nothing. **Clients never
plan a way themselves**, and ask again after each answer.

```json
{"way": {"legs": [{"x": 4.1, "y": 2.35}, {"x": 7.6, "y": 5.5}],  // the end of each straight leg
         "length": 6.81,                                         // metres, all legs together
         "oneStep": false}}                                      // it is only the step a walk takes now
```

- `{"way": null}` when no way is known: there is none, the creature isn't in the view, or the point is in rock,
  outside the area or on floor the player hasn't seen. Nothing says which. No legs
  when the entity is there.
- A leg may be longer than one `step` reaches.
- **A point too near a wall** for the entity's body is moved off it, so the last
  leg may end up to about its radius from the point asked for.
- **Up to a creature** it ends where the entity first is near enough with no wall between, as the
  creature stands now.
- **It is planned over the player's view** (`resources.md`, "What a player sees"),
  what is remembered included, so it tells of nothing unseen. A way may turn out
  blocked: the `step` is cut short.

400 when a parameter is missing, `x` or `y` isn't a finite number or `distance` isn't one, 401 as
above, 404 for an entity that doesn't exist or isn't in the
view, 422 as for `go`.

### Where an entity is
`GET /api/world/where?entity=<entity>&from=<area>` (a user's or a service's JWT) says which area an entity
is in now, for a client that follows it from area to area:

```json
{"game": "game:…", "area": "area:…"}
```

It tells nothing that the resource API and the log don't (`resources.md`, "What a player sees"):
- The area that shows the entity, not as `remembered`.
- Else, with `from`, the area it left that one for: the `toArea` of its `depart`, if that is
  the last the log of `from` tells of it. So an entity still on its way is known, and so is where a mob
  went that the character saw taking the stairs.

400 without `entity`, 401 as above, 404 when neither says: it is unknown, dead or out of sight, and
nothing says which.
