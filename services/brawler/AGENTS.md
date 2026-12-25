# AGENTS.md: services/brawler

Plays the fighters. It is an **intelligence service**
([`docs/actions.md`](../../docs/actions.md), "Intelligence services"): world POSTs it
each turn and it answers with an action. The endpoint, token check and planning are
[`libs/service-controller`](../../libs/service-controller/AGENTS.md)'s; whom it goes
for, the way there, following, searching and roaming are
[`libs/hunting`](../../libs/hunting/AGENTS.md)'s. Settings and their meaning:
`src/main/resources/application.yml`.

- Each species says who plays it (`Species.intelligence()`, `libs/codex`). Until
  grazer has its own service (#1512), world sends its species' turns here too.
- It calls nobody and keeps nothing between turns but the mind it answers with
  (`docs/actions.md`, "Memory"), so any replica answers any turn. The mind has only
  when it last saw a foe (`alarmed`) and since when it is awake (`awake`); its `mode` is always `hunt`.
- **Exactly one choice is feasible each turn.** In order: sleep; yell at a new foe; strike the quarry in reach;
  chase it; with none in sight, follow one that left by stairs; go to where it last
  saw a foe; go toward a noise; roam; else wait. A weight in `controller.weights` only
  switches a choice off (0). A new choice must keep them from overlapping, so it goes
  through `BrawlerConfig.Rest`, which also answers with the mind.
- Every way of stepping is one `StepChoice`, because weights are by action name.
- It waits when there is no way to the quarry: something may be in the way, and
  waiting gives it its turn to move.

Build and test, from this directory (no Docker):
`mvn -B -f ../../pom.xml -pl services/brawler -am verify`.
