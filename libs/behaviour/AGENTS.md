# AGENTS.md: libs/behaviour

What mobs do, as named **behaviours**, and how an intelligence service is made of them.
Depends on `libs/service-controller`, `libs/combat` and `libs/pathfinding`.

- **An `Intelligence` is a list of behaviours, and the first that takes the turn has it.**
  A service declares its one in one file (`Brawler`, `Predator`, `Microbe`, `Grazer`), picking from
  `Behaviours`, which says what each does. Its numbers are in its `application.yml` under
  `behaviours`, each under the behaviour's name. The rest is Spring auto-configuration.
- **Temperament is what the list has, in what order, and how it draws:** what comes first
  wins; `either` draws among several by `controller.weights` (an unthinking creature);
  `fight` weighs all it could do by the odds; `contemplate` pauses now and then;
  `whenConfronted` holds back what a peaceful creature does only when provoked.
- What differs by species is data on the species (`Species.fleesBelow`, `packs`,
  `drifts`, `confrontedWithin`, `timid`), read by a behaviour. Never list species here or in a service.

## A new behaviour
- One class that implements `Behaviour`, and a method of `Behaviours`. It takes the turn
  with one or more plans, or lets it pass. Put it here even if one service has it.
- It works from the turn's `Situation` alone and **keeps nothing between turns** but what
  it leaves in the mob's `Mind`. A behaviour that lets the turn pass may change the mind
  too (`Slumber`, `Alarm`, `Nerve`, `Confrontation`), and those after it see that. So order matters even
  among behaviours that never take the same turn.
- A new action goes in `Intelligence.ACTIONS`.
- **Every turn's behaviours are asked once, in order**, on one thread. One after the first
  that takes the turn isn't asked, so it draws nothing.

## Traps
- **Never plan a step that `world` refuses**, or it comes out the same at every retry and
  the area waits for ever: step through `Paths` or `Quarry.step`.
- **A path to a point inside a wall ends in the wall**, so a step toward a point that
  is only a direction has to be clear (`Situation.clearStep`).
- **A noise or an unseen attack gives only a direction, the same from wherever the mob
  stands**, so a step by it (`Heading`) never leads back to where the last one began
  (`Mind.left`), and never sets out backwards. Otherwise it swings between two points,
  a turn each time, and slows every advance. So what rewrites a mind mid-flight keeps
  `left`.
- `Alarm` and `Slumber` go by `Mode.FLEE`: one that flees neither yells nor sleeps. So
  what sets the mode (`Nerve`, `Confrontation`) comes before them, and they before what
  runs (`Flee`, `Withdrawal`): a mob that flees from a foe has seen it all the same.
- `Flee` and `Withdrawal` both go by `Mode.FLEE`, so one mob never has both: `ifTimid`
  keeps them apart.
- `Paths` tags each search with its `purpose`, so a trace shows what pathfinding costs a
  turn. Search through it.
- **A way that can't get past a creature is returned anyway** and ends in its back, so a mob
  goes to a place round its foe that nobody takes (`Stand`), and goes round creatures only
  locally (`Paths.hop`): told to keep out of others' cells, the floor's cells lead far round,
  one way from here and another from the next step.
