# AGENTS.md: services/brawler

Plays the fighters. It is an **intelligence service**
([`docs/actions.md`](../../docs/actions.md), "Intelligence services"): world POSTs it
each turn and it answers with an action. What it does, in what order, is
`Brawler.java`; its numbers are in `src/main/resources/application.yml`; the behaviours
are [`libs/behaviour`](../../libs/behaviour/AGENTS.md)'s; the endpoint, token check and
planning are [`libs/service-controller`](../../libs/service-controller/AGENTS.md)'s.

- Each species says who plays it (`Species.intelligence()`, `libs/codex`). Never list
  species here.
- It calls nobody and keeps nothing between turns but the mind it answers with
  (`docs/actions.md`, "Memory"), so any replica answers any turn.
- **In a fight it weighs what it can do** with `Tactics` (`libs/combat`), which the
  fight simulator shares. A weight in `controller.weights` multiplies what an action is
  worth; 0 switches it off, and then nothing is weighed against it.
- **It throws only with a foe first on the line**, though a throw passes by whoever is in the way.
- An unseen attack (`docs/actions.md`, "Unseen attacks") draws it before any noise, and
  before where it last saw a foe if that is older.
- **Outside a fight it has one option a turn**, but for the pause of `contemplate`.
- It waits when there is no way to its foe and nothing else to do about it: something may be in the way, and
  waiting gives it its turn to move.
- **Hurt while it waits so, it withdraws** out of its foes' sight, and looks again after
  `withdraw.patience`. From there it can't know whether the way is clear, so only looking tells. `Mind.stuck`
  outlasts the look: if the way is still blocked it leaves again without another blow.

Build and test, from this directory (no Docker):
`mvn -B -f ../../pom.xml -pl services/brawler -am verify`.
