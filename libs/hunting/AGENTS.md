# AGENTS.md: libs/hunting

What the intelligence services that hunt share. It works from a turn's `Situation`
alone and **keeps nothing between turns**. Plain classes, no Spring beans: each
service makes its own (`BrawlerConfig`). Depends on `libs/service-controller`,
`libs/combat` and `libs/pathfinding`.

Every choice plans before the draw, so `Quarry`, `Roaming` and `Trail` each **work
their answer out once per turn** and give every choice the same one. Share one
instance between a service's choices, or they draw and search again.

| type | what |
|---|---|
| `Quarry` | `target(turn)`: the nearest creature it is told of that it is hostile to (`Hostiles`). `route(turn)`: the way to where it stands to strike it (`Stand`: half its reach away, with no wall between), empty with no way |
| `Roaming` | with nobody in sight: a step toward where it last saw a foe, if that was recent enough, else toward the loudest noise it heard of late, else toward a drawn point, else not feasible |
| `Alarm` | `yells(turn)`: whether it notices a foe after none for a while, and has a voice; that comes before every other choice. `after(turn, mind)`: the mind to answer with |
| `Trail` | with nobody to fight in sight: `traverse` the stairs one it is hostile to left by, or a step toward them (`docs/actions.md`, "Pursuit"), else not feasible |
| `Leg` | the point at most so far along a straight way |
| `Paths` | `Pathfinder.path` in a `<principal>.path` observation tagged with its `purpose`. Search through it, so a trace shows what pathfinding costs a turn |

- **Every answer to a turn with a foe in sight carries `Alarm.after`'s mind**, or the
  hunter yells again.
- **A plan that draws nothing must be one world accepts.** A refused one is asked for
  again and comes out the same, for ever. A path to a point inside a wall ends in the
  wall, so check the step (`ClearStep.clear`).
- **A reason never says what a mob heard:** it goes into the area log.
