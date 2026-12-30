# AGENTS.md: libs/combat-sim

Seeded fights through the real rules (`Combat.standard()`) and engine, so they
measure the game and not a copy of its math. It is its own module because
`libs/combat` can't depend on the engine.

**`fights.md` and `floors.md` are generated. Read them only when tuning combat**,
and never edit them by hand.

**Pure.** Depends on `libs/codex`, `libs/combat` and `libs/world-engine`
(enforcer rule `pure-combat-sim`).

- Nobody moves in a `Duel`: it measures blows, not reach, speed or pathing. Only against a mob with
  something to throw they start apart and walk up to each other, or its throws would count for nothing.
- **A mob weighs what it carries as the brawler service does**, by the same code (`Tactics`,
  `libs/combat`); the character only strikes. A mob with nothing spare makes no draw to choose.
- Brawler's pauses (`brawler.contemplate`) are left out: they are the service's setting, for looks, and
  cost a brawler a few of each hundred blows.
- Both sides are made as the game makes them: a creature like a den's mob with
  its drawn kit, the character by `Characters` and `Growth`. When spawning or
  levelling changes, change `Foe` and `FighterBuild` with it.
- **A mob's `challenge` is measured here** (`Challenge`) and, when rebalancing, written into its class.
  It is the hp a fight costs the character of the mob's level, for each kill, with
  the loadout `roster.json` judges that level by.
- **A duel must use everything a mob can do that decides a fight.** A mob with an action, its own or
  one its kit offers (`Item.offered`), that `Challenge.KNOWN` doesn't list fails the build: teach
  `Duel` to use the action, then list it. Never list one it doesn't use, unless it
  hurts no one. The same goes for what a blow does besides damage.
- `Threats` (`libs/combat`) tells the player how dangerous a mob is from the levels and `challenge`, by a
  formula fitted to who wins here. After a rebalancing, check that its grades still say who wins.
- The same roster, count and seed give the same report.
- `floors.md` is what to tune `MainDungeon` and the wings (`libs/codex`) against. Its
  tables leave out regained hp, groups and the floor's kit qualities.
- Its second part (`FirstFloor`, `Siege`) follows a new character through floor 0:
  groups, rest between them, and the potions it starts with.

## Tuning
- **`milestones` in `roster.json`** are the gear and points the character has from
  those levels on. They only serve `challenge` and `floors.md`, which need a character
  of every level. Keep the gear what it could have found by then.
- **`targets` in `roster.json` are the design, not the current rates.** Tune the
  rules toward them. A missed target doesn't fail the build.
- Tune a creature or the character in `libs/codex`. The roster only names them.
- The roster's creatures should span damage types, armour kinds and levels.
- A loadout may not spend more skill points than its level has; `Roster` refuses
  it.
- **Only when the human asks to rebalance** (root `AGENTS.md`, "Balance") are the reports
  and challenges regenerated ([README.md](README.md), "Rebalancing"), so between two of
  those they may be out of date. Their diff is the before and after of all that changed
  since. The build only plays a few fights, to show that the simulator still can.
