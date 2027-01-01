# Decisions and their reasons

Only reasons that nothing else records: why a rule is as it is, and what was
rejected. The rules themselves are in the other `docs/` files and the
`AGENTS.md` files. Read this before changing one of the things below, not
before every task.

An entry says what holds now; rewrite it in place, and delete it when the
reason is gone. Older entries, and those cited by date in migrations, are in
git: `git log -p -- docs/decisions.md docs/decisions-settled.md`.

## The design stays open for
Several players in one area, Redis Streams for fan-out, area leases across `world` instances, chat over the socket, and
controllers of different intelligence, all through the same intents API.

## Time, turns and interruption
- **No wall clock.** An advance runs only when someone acts, so there is
  nothing to catch up after a restart. The cost: a slow or missing controller
  holds up its area.
- **One decision at a time.** Idle controllers queue, so every outcome in an
  area has one order.
- **An area without a player or npc stands still.** Otherwise mob services
  would play every area nobody is on, forever.
- **The area lock is held while an intelligence service thinks.** The turn is
  part of the advance, so nobody can see or change the area between a mob's
  turn and its action.
- **A mob is told as far as it sees**, not a range set for its service.
  Rejected: such a range, 8 m for all, which left a farther-sighted mob deaf to
  a foe the rules count it as seeing, so an attack from there was free. The turn
  request still says `range`, which a pod of the version before requires.
- **`world` doesn't walk its areas at startup.** The turn outbox is durable.
  A sweep over all areas took minutes per pod and fought live play for locks.
- **An area left by stairs runs on only while a mob is after the traveller.**
  Rejected: running both areas in step, which locks two areas for the whole
  chase.

## Mobs and what they know
- **Intelligence services keep no state;** `world` stores what a mob remembers
  and sends it with each turn, so any replica can answer. The mind is typed
  (the human's choice over an opaque object) and never goes through the
  intents API or into resources: a player must not see what a mob intends.
- **A searched place is forgotten,** not one seen empty from afar: that lost a
  quarry the moment it stepped round a corner.
- **No home area.** Every mob knows only the cells it has seen. One rule for
  all is simpler than one for mobs away from home.
- **Faction relations guide controllers; the rules don't enforce them.** A
  player may hit anyone.
- **A mob too big for a passage goes through it anyway.** Nothing gets stuck
  and there is no squeezing state; the wall check on blows makes the overlap
  harmless.

## What a player sees
- **One stored view per area, whoever asks.** Reads, batches, checksums and the
  log then agree with no rule per caller. Spectators see what the player sees
  (the human's choice). Several players will need a view each, and a socket
  that says whose it wants.
- **The view has versions of its own.** Going out of sight changes what is
  shown and not the thing, and true versions would tell that something unseen
  is acting.
- **It follows the log entry by entry,** not the end of an advance: what
  crosses the character's sight within one is shown where it was seen.
- **A place seen empty is forgotten at once,** unlike a mob's memory: a mob must
  go on looking for its quarry, a player is shown the place as it is.
- **Floors have a texture, none of them grey:** otherwise unseen, remembered and
  seen floor look alike.
- **Walls lean from the middle of the view** (one-point perspective from above,
  in the web client only). It gives them depth without hiding anything on the
  ground: only walls rise, and what hangs on one is half way up its face, behind
  its top where the face is turned away; all else is drawn flat. It costs no clicks either: the
  ground stays a true plan, the tops take no pointer and the footprint is what
  is clicked, so reach and distances read as before. A projection with things
  standing upright would hide what is behind a wall and move where a click lands.

## Combat and characters
- **Diminishing returns, no hard caps.** Every stat, skill and item value
  enters through one log curve (`Soft`), so nothing reaches 0% or 100%.
- **Avoiding and absorbing are separate:** evasion makes a blow miss, armour
  shrinks one that lands. Armour adds no draw.
- **No "in combat" state.** It needs an edge (who counts, how far, how long)
  that players play around. So a blow doesn't slow regeneration either: that
  confused players, for about 18 s of hp a blow.
- **Raising max hp raises hp in proportion;** otherwise levelling or a kept
  skill point is an emergency heal. Open: an effect that lowers max hp for a
  time must decide what its end does to `hp`, as the two halves aren't
  inverses.
- **Classes bias, never lock.** A class acts through aptitudes, so found gear
  outside the role is still usable. Aptitude 1.0 is the simulator's tuned
  fighter; a class shows in where it is above or below that.
- **Permadeath is a rule of the game,** not a profile's option. Kills are
  counted on the killer, because the area logs are pruned.
- **Spawning is rarity times level.** Rarity is theme, written by hand; a floor says
  the level it is meant for, and suits the species near it. Rejected: minimum and
  maximum floors per species (many hand-set ranges, hard edges).
- **A kill's experience is measured, not chosen.** The simulator says how hard a
  species is, so a change to its hp or bite changes its worth. The score is the hp it
  costs, not a win rate: most equal fights are nearly always won or always lost.
- **A creature's threat goes by levels, not by how a fight stands** (the human's
  choice). A grade that moved with every wound, potion and change of weapon was
  confusing: a mob should be as dangerous as it looks until one gains a level.
- **A throw has a target and a hit roll, like a strike** (the human's choice).
  Rejected: a scatter in radians that followed the line to whatever it met. Its
  odds depended on every body near the line, and naming those would tell a
  player of what they can't see.
- **Only an item made for it can be thrown,** so a pack of spare armour isn't
  ammunition.
- **A crushing blow is measured against the evasion,** not the 0 the hit draw is compared
  with: that is a logarithm, so twice it is still 0 and every hit would crush. Its luck
  counts for less than a hit's, as equals are to crush under 2% of the time and twice the
  accuracy half the time: with one fixed threshold on the hit draw, whose sd is 0.7, the
  half at twice the accuracy makes it 16% for equals.
- **The damage draw is a split gaussian about the mode it always had.** Strength and
  dexterity raise that mode, once; the tails are fractions of it, so what they add to the
  average (4% to 18%, from an attribute of 4 to 25) comes on top and has its own cause.
  Rejected: a side chosen by the sign of one gaussian, as its density jumps at the mode;
  moving the mode to keep the average, as a short lower tail would then make a strong
  one's usual blow weaker.
- **Only a player's character crits.** A mob's damage stays predictable, so that no single
  stroke of luck kills a player.
- **Procs are looked up in `libs/combat`,** not in the catalogue of actions and effects:
  effects never see that catalogue, and the odds are worked out without one.
- **Strength and dexterity are split per weapon** (`finesse`), so a deft
  character has weapons of its own.
- **Combat rules are their own library,** wired in one explicit call
  (`Combat.standard()`), not found by `ServiceLoader`.

- **An amulet's bonuses answer damage and nothing else does** (#1762), so that each slot
  has a role of its own and an amulet is not one more ring.

## Areas, walls and paths
- **Only walls block.** An area is open floor enclosed by walls, and no rule
  tests whether a mover is inside the floor. Rejected: solid by default with
  carved floor, which adds that test to every movement.
- **One wall per cell, never merged.** A long wall tells the player how far
  the rock goes, and so where the area doesn't. The cost is several times the
  walls.
- **Cells are stored,** so digging, doors and collapses are changes to a few
  cells that paths, clients and the log already follow. A wall that names its
  cell takes its shape from it, so the planner and the rules can't disagree;
  the areas made today still store each wall's own polygon.
- **Paths are searched over cells.** Rejected: a visibility graph over wall
  corners (ran out of memory on a 205-wall area, stale on every change) and
  a grid laid over the area (loses narrow passages).
- **`overlap` blocks both movement and lines.** A grate or smoke will need
  them apart; add the second flag with the first such thing.
- **A timed effect is looked up by the time, not undone when it ends.** An event
  that took it away could be missed: areas stand still, catch up and hand creatures
  on. The numbers it changes stay as they are on the entity, so nothing has to be
  restored. `stepReach` is one of them, which is why haste makes no step longer.
- **An effect is stored with all it does, not as the name of a kind.** An unknown key or
  kind fails to read, and pods roll one by one: this way a new kind is content alone, and
  what works on a creature stays what it was when the content changes.
- **Berserk rage goes by blows, not by enemies in sight.** Sight would have to be asked
  at every move of anyone, and an enemy that steps round a corner would end it.

## Resources, versions and the socket
- **Postgres `LISTEN/NOTIFY`,** published in the writing transaction, so a
  rolled-back change is never seen. RabbitMQ and NATS were rejected as
  stateful infrastructure we don't need: version checks catch what is lost.
- **Never hash JSON.** Clients would have to canonicalise floats. The checksum
  is arithmetic on ids and versions. A plain sum of versions was rejected:
  it misses offsetting errors.
- **Home-made deltas, not RFC 6902.** Resources are flat, so changed top-level
  keys are enough.
- **One area per socket, hashed on `?area=`,** so an area has one version map.
  Rejected: a lookup endpoint returning a pod's URL and a redirect frame from
  pod to pod, which both need pods addressable one by one.
- **The log carries resulting state,** so a client replays without game rules
  and old logs survive rule changes.
- **Taking stairs is one transaction,** with a placeholder in the new area, so
  the entity is always somewhere.

## Games and the database
- **A game's activity is kept on its areas' log heads.** On the game row, every
  advance of a game would wait for the others.
- **The game row is the lock between playing and closing:** an advance takes
  `FOR KEY SHARE`, a status change `FOR UPDATE`, so the sweep never closes a
  game someone just acted in.
- **Intelligence services don't count as acting;** an area with only mice in it
  would keep its game open forever.
- **The archiver archives first, then deletes one area per transaction,** so a
  crash loses nothing and the next run carries on.
- **`tasks` shares the world schema** through `libs/world-db`, the one
  exception to "a service never reads another service's tables". SQL of its
  own would copy the rules and drift.
- **No `CREATE INDEX CONCURRENTLY` in a Flyway migration.** Flyway holds its
  lock in an open transaction, which a concurrent build waits on forever.
  Build a big index by hand first; the migration says `IF NOT EXISTS`.

## Builds, lint and libraries
- **A golden changed by an upgrade is adapted to, not configured back.** The
  strict reading rules of `WorldJson` are ours and stay.
- **No copy-paste detection (CPD).** Every new `Effect` matched another on its
  boilerplate. Pasted logic is left to review.
- **One shared Maven stage for all images.** Separate ones made every image
  job download everything at once, and Maven Central answered 429.
- **The web client is for desktop only.** A mobile client would be its own
  module under `clients/`; the server's contracts assume nothing about the
  client.
- **One worktree per subagent.** A shared checkout once swept another agent's
  files into a commit that deployed.
