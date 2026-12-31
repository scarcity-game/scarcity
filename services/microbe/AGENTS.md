# AGENTS.md: services/microbe

Plays the unthinking creatures (mice, oozes, fungi, zombies, insects). It is an
**intelligence service** ([`docs/actions.md`](../../docs/actions.md), "Intelligence
services"): world POSTs it each turn and it answers with an action. What it does, in
what order, is `Microbe.java`; its numbers are in `src/main/resources/application.yml`;
the behaviours are [`libs/behaviour`](../../libs/behaviour/AGENTS.md)'s; the endpoint, token
check and planning are [`libs/service-controller`](../../libs/service-controller/AGENTS.md)'s.

- Each species says who plays it (`Species.intelligence()`, `libs/codex`). Never
  list species here.
- It calls nobody and keeps nothing between turns but since when a creature is awake,
  in the mind it answers with (`docs/actions.md`, "Memory"), so any replica answers any
  turn.
- It is random: with nobody to strike in reach, `controller.weights` say how often it
  moves or waits.
- A species that drifts (`Species.drifts()`) steps roughly toward prey it senses, in
  a straight line that ignores walls. Finding a way round is brawler's and
  predator's; don't give it here.

Build and test, from this directory (no Docker):
`mvn -B -f ../../pom.xml -pl services/microbe -am verify`.
