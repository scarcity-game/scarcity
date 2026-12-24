# AGENTS.md: services/microbe

Plays the unthinking creatures (mice, oozes, fungi, zombies, insects). It is an
**intelligence service** ([`docs/actions.md`](../../docs/actions.md), "Intelligence
services"): world POSTs it each turn and it answers with an action. The endpoint,
token check and planning are
[`libs/service-controller`](../../libs/service-controller/AGENTS.md)'s. Settings and
their meaning: `src/main/resources/application.yml`.

- Each species says who plays it (`Species.intelligence()`, `libs/codex`). Never
  list species here.
- It keeps no state between turns and calls nobody, so any replica answers any turn.
- Something hostile in reach, with no wall between, is always struck: `step` and
  `wait` are then infeasible.
- A species that drifts (`Species.drifts()`) steps roughly toward prey it senses, in
  a straight line that ignores walls. Finding a way round is brawler's and
  predator's; don't add it here.
- Any other species, and a drifter with no clear step that way, wanders on a random
  heading. With no clear step at all it waits.

Build and test, from this directory (no Docker):
`mvn -B -f ../../pom.xml -pl services/microbe -am verify`.
