# AGENTS.md: services/predator

Plays the hunting beasts. It is an **intelligence service**
([`docs/actions.md`](../../docs/actions.md), "Intelligence services"): world POSTs it
each turn and it answers with an action. The endpoint, token check and planning are
[`libs/service-controller`](../../libs/service-controller/AGENTS.md)'s; whom it goes
for, the way there, following, searching and roaming are
[`libs/hunting`](../../libs/hunting/AGENTS.md)'s. Settings and their meaning:
`src/main/resources/application.yml`.

- Each species says who plays it (`Species.intelligence()`, `libs/codex`). Never list
  species here.
- `Hunter` plans one action a turn, and `HuntChoice` offers it under its name, so
  exactly one choice is feasible.
- **The mind is the only state** (`Mind`: `mode`, `since`, `nerve`, `goal`,
  `alarmed`, `awake`; docs/actions.md, "Memory"). It goes back to world with the answer and comes with the
  next turn, so any replica answers any turn. Keep nothing in the service.

## Modes
A beast starts in `hunt`. Its `nerve`, the share of its hp below which it flees, is
drawn then, once, around `Species.fleesBelow()`.

- **hunt**: yell at a new foe, else strike the nearest in reach, else go to it. With
  none in sight: follow one that left by stairs, else look where it last saw one, else
  go toward a noise, else roam. After long enough with nothing to do, sleep.
- **gather**: a species that hunts in packs, unhurt and near its quarry, waits while
  another of its kind it can see is farther from the quarry, for at most
  `pack.patience`.
- **pounce**: once it is done waiting, hurt or has struck: as hunt, without gathering
  again until its quarry is out of sight.
- **flee**: from hp below `nerve` until it has healed to `flee.until`. It rests while
  hidden from every place it sees or last saw a foe. Else it goes to a hiding place it
  can reach before them, keeping the one it chose while that still hides it; else
  straight away from them. Cornered, it strikes if it can. Fleeing makes no draws,
  and it neither yells nor sleeps.

Build and test, from this directory (no Docker):
`mvn -B -f ../../pom.xml -pl services/predator -am verify`.
