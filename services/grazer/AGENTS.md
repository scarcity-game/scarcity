# AGENTS.md: services/grazer

Plays the creatures that wander until confronted. It is an **intelligence service**
([`docs/actions.md`](../../docs/actions.md), "Intelligence services"): world POSTs it
each turn and it answers with an action. What it does, in what order, is `Grazer.java`;
its numbers are in `src/main/resources/application.yml`; the behaviours are
[`libs/behaviour`](../../libs/behaviour/AGENTS.md)'s; the endpoint, token check and planning
are [`libs/service-controller`](../../libs/service-controller/AGENTS.md)'s.

- Each species says who plays it (`Species.intelligence()`, `libs/codex`), how near is
  too near (`confrontedWithin`) and whether it then flees (`timid`) or fights. Never
  list species here.
- **Left alone it minds nobody:** it neither yells at, goes for nor follows whoever it
  sees, and doesn't look for noises. Nor does it step nearer to them, or it would walk up to
  somebody who stands still and be confronted by that.
- **It is confronted** by one of its `foes` in sight, however far, by anything it is
  hostile to that comes too near, or by an attack from one it doesn't perceive
  (`docs/actions.md`, "Unseen attacks"): then one that fights goes that way and a timid
  one the other. `foes` are for ever, so one it has calmed down from
  provokes it again on sight if they ever attacked it.
- **It calms down** `confront.patience` after it last saw anyone it is hostile to, or
  was attacked unseen.
  `Mind.provoked` has when that was. Until then one that fights goes to where it last
  saw them.
- It calls nobody and keeps nothing between turns but the mind it answers with
  (`docs/actions.md`, "Memory"), so any replica answers any turn.

Build and test, from this directory (no Docker):
`mvn -B -f ../../pom.xml -pl services/grazer -am verify`.
