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
- **In a fight it weighs what it can do** (`Fight`): strike, throw, step toward the quarry,
  equip, drink. All are worth the same thing, the share of the foe's hp taken per second, or the
  draw between them means nothing. The numbers come from the odds of `libs/combat`
  (`Bout`), and what is possible from `Catalogue.options`: never copy a formula or a start
  rule here. Making ready counts only when it makes the fight better, the time it takes
  included: that keeps it from swapping two weapons for ever.
- **Outside a fight exactly one choice is feasible.** In order: sleep; yell at a new foe; the
  fight; with none in sight, follow one that left by stairs; go to where it last
  saw a foe; go toward a noise; roam; else wait. A new choice must keep to that, so it goes
  through `BrawlerConfig.Rest`, which also answers with the mind.
- A weight in `controller.weights` multiplies what a choice is worth; 0 switches it off, and
  then nothing is weighed against it.
- **It throws only with a foe first on the line**, though a throw passes by whoever is in the way.
- Every way of stepping is one `StepChoice`, because weights are by action name.
- **Now and then it contemplates** (`WaitChoice`, `contemplate`): a wait among the choices of a fight or of roaming,
  so mobs aren't all business. It is worth a share of what the others are worth, so it needs no draw of its own.
  That is the only exception to one feasible choice outside a fight.
- It waits when there is no way to the quarry and nothing else to do about it: something may be in the way, and
  waiting gives it its turn to move.

Build and test, from this directory (no Docker):
`mvn -B -f ../../pom.xml -pl services/brawler -am verify`.
