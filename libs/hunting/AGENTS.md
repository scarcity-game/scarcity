# AGENTS.md: libs/hunting

What intelligence services that hunt share (package
`com.pessimisticit.scarcity.hunting`), extracted from `services/brawler`
(#1511). It works from a turn's `Situation` alone and keeps nothing between
turns. Plain classes, no Spring beans: each service makes its own
(`BrawlerConfig`). Depends on `libs/service-controller`, `libs/combat` and
`libs/pathfinding`. No Docker in tests; no lint baseline entries.

| type | what |
|---|---|
| `Quarry(paths)` | `target(turn)`: the nearest creature it is told of that it is hostile to (`Hostiles`). `route(turn)`: the way to where it stands to strike it (`Stand`, half its reach from it, the first of 8 points round it with no wall between), empty with no way. Worked out once per turn |
| `Roaming(maxDistance, maxAge, rng, paths)` | `plan(turn)`, with nobody in sight: a step toward where it last saw a foe (`memory.lastSeen`, at most `maxAge` game seconds ago), else toward a drawn point (up to 5 tries of a uniform heading and half to the whole of the step), else not feasible. Drawn once per turn |
| `Trail(quarry, paths, maxDistance)` | `plan(turn)`, with nobody to fight in sight: `traverse` the stairs one it is hostile to left by (`Pursuit.trail`; docs/actions.md, "Pursuit"), or a step toward them; else not feasible. Worked out once per turn |
| `Leg(from, to)` | `atMost(limit)`: the point at most that far along |
| `Paths(observations, principal)` | `Pathfinder.path` in a `<principal>.path` observation tagged with its `purpose`: `quarry`, `trail`, `search`, `flee`, `roam` (#592) |
