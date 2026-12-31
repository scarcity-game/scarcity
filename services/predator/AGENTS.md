# AGENTS.md: services/predator

Plays the hunting beasts. It is an **intelligence service**
([`docs/actions.md`](../../docs/actions.md), "Intelligence services"): world POSTs it
each turn and it answers with an action. What it does, in what order, is
`Predator.java`; its numbers are in `src/main/resources/application.yml`; the behaviours
are [`libs/behaviour`](../../libs/behaviour/AGENTS.md)'s; the endpoint, token check and
planning are [`libs/service-controller`](../../libs/service-controller/AGENTS.md)'s.

- Each species says who plays it (`Species.intelligence()`, `libs/codex`). Never list
  species here.
- It has one option on every turn.
- **The mind is the only state** (docs/actions.md, "Memory"). It goes back to world with the answer and comes with
  the next turn, so any replica answers any turn. Keep nothing in the service.

## Modes
A beast starts in `hunt`. Its `nerve`, the share of its hp below which it flees, is
drawn then, once, around `Species.fleesBelow()`.

- **hunt**: after a foe, or looking for one. An unseen attack (`docs/actions.md`,
  "Unseen attacks") draws it before any noise, and before where it last saw a foe if
  that is older.
- **gather**: a species that hunts in packs, unhurt and near its quarry, waits while
  another of its kind it can see is farther from the quarry, for at most
  `gather.patience`.
- **pounce**: once it is done waiting, hurt or has struck: it doesn't gather
  again until its quarry is out of sight.
- **flee**: from hp below `nerve` until it has healed to `flee.until`. It rests while
  hidden from every place it sees or last saw a foe. Else it goes to a hiding place it
  can reach before them, keeping the one it chose while that still hides it; else
  straight away from them. Cornered, it strikes if it can. Fleeing makes no draws,
  and it neither yells nor sleeps. With no foe in sight it runs from an unseen attack
  before it rests.

Build and test, from this directory (no Docker):
`mvn -B -f ../../pom.xml -pl services/predator -am verify`.
