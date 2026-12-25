# AGENTS.md: libs/pathfinding

Paths of straight legs round an area's obstacles, for controllers, and for `world`
to tell a player the way (`docs/actions.md`, "The way to a point"). An advance
never plans one: a `step` goes straight. Contract: `docs/areas.md` ("Shapes", "Cells", "Too big for an area")
and `docs/actions.md` ("Interruption"). How it searches is in `Pathfinder`'s
Javadoc.

**Pure and deterministic.** It depends on `libs/world-model` only (enforcer rule
`pure-pathfinding`). No randomness, no clock: the same view gives the same path,
whatever order its entities came in.

- `Pathfinder.path` returns an empty `Optional` when there is no way or the search
  budget ran out, and an empty list when the mover is already there.
- A point somebody picked goes through `Footing` first. To a point nearer a wall than
  the mover's body, `path` returns legs that touch the wall long before the end.
- **Plan again every turn.** Other movers count where they are now, and a leg that
  couldn't be mended is returned anyway: its `step` is cut short.
- **Legs are checked with `Contacts.first`, the check that interrupts a `step`.**
  Never write a second one, or paths and steps disagree.
- **The search and `Erosion` must use the same tolerance** (`Pathfinder.TIGHT`). If
  the search lets a mover through an opening `Erosion` can't cut a stretch from, a
  diver can step back and forth for ever (`StuckDiverTest`).
- The last leg is checked at the mover's own radius, without the margin: stairs may
  lie closer to a wall than that.
- A mover too big for the area is narrowed for walls but not for creatures
  (`Probe.of`), as in `Contacts`.
