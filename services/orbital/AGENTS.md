# AGENTS.md: services/orbital

Plays the orbiters: every entity whose `controller` is
`{"kind":"service","principal":"orbital"}`, in the test area and in every orbiter
game. It is a socket-mode controller: turns, token, socket and outcomes are
[`libs/service-controller`](../../libs/service-controller/AGENTS.md)'s. Settings and
their meaning: `src/main/resources/application.yml`.

- Its choices, drawn by weight: `step` round the orbit, `wait`, and `throw` what
  the orbiter carries, a stack of pebbles, at the nearest entity of the target
  prototype. With none left it only steps and waits. The orbit and target are
  orbital's configuration, not game state.
- A step starts from the entity's **actual** angle round the centre, so a step cut
  short doesn't make the radius drift.
- `controller.area` is blank: it takes the turn feed, so it hears of games made
  after it started.
- It stops at `orbital.max-time` (8 game hours): `PlayTime`, a `TurnGate`, rests
  every later turn. The orbiter stays up and its area stands still until the owner
  abandons the game or the sweep closes it ([`docs/games.md`](../../docs/games.md),
  "Game status").
- **One replica**, strategy `Recreate`: two would both play every turn.

Build and test, from this directory:
`mvn -B -f ../../pom.xml -pl services/orbital -am verify`.
