# AGENTS.md: libs/world-engine

The advance, in memory (`Engine`). Contract: `docs/actions.md` ("Game time",
"Actions", "Intents"), `docs/action-types.md` ("Behaviours", "Effects") and
`docs/log.md`.

**Pure.** It depends on `libs/world-model` only (enforcer rule `pure-engine`).
No clock, no database: the caller passes everything in, and all randomness comes
from the caller's generator, created ids included.

- **Rules are objects.** Nothing here compares or switches on the name of an
  action, effect, behaviour or controller.
- **The engine assigns versions.** Log entries and `Write`s carry the version the
  advance writes. The caller holds the area's lock and writes exactly those; a
  store that ends at another version must fail the transaction.
- Every advance writes the area once, and each changed resource once.
- An intent is refused with `IntentRejected`, in the order `Admission` checks,
  and nothing has happened. The caller decides who may control an entity, and
  throws `GAME_CLOSED` itself.
- **A bug in a rule or in the data is an `IllegalStateException`, never
  `InvalidAction`**, which callers map to 422. Examples: an effect starts an
  action on a missing entity or against a start rule, or a stored action no
  longer decodes. The caller rolls back, as for `RunawayAdvance`
  (`Engine.MAX_STEPS`).
- An effect that starts an action on a busy entity interrupts what it was doing.
- An effect must empty a holder of its items before it destroys it.
- A behaviour checks that every option is listed (`Catalogue.listed`) before it
  draws. An entity whose behaviour can't start is in `blocked`, and starts
  nothing for the rest of the advance.
- An area with no player, npc or arrival, and nobody being pursued out of it,
  gives no turns and stops.
- A `Decider` lets the advance go on past the turns it decides. A decision the
  start rules refuse ends the advance, with the reason in `blocked`.

`Fog` works out what a player is shown by replaying an advance's log. The engine
doesn't use it, and it must never draw or change the game.

Tests run advances through `Store`, which commits in memory and checks
`Invariants` after each one. `ScriptedRandom` fails on a draw the test did not
script.
