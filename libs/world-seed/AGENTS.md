# AGENTS.md: libs/world-seed

Makes new games (`DescentGame`) and their levels (`Levels`). Contract: `docs/games.md` and
`docs/actions.md` ("Game time", "Controllers"). Depends on `libs/resource-model`,
`libs/world-model`, `libs/world-gen` and `libs/codex`. No Spring beans.

- **A level's species are drawn before its cell side**, so its passages fit the
  biggest of them (`Population`).
- **A level short of its branch's `minFloorArea` is redrawn** from its size on, a
  bounded number of times; then the roomiest is taken. Its strategy and material
  stay, so the mix of strategies does too.
- **The order of draws is what a seed makes.** Adding, reordering or reweighting
  the strategies in `Levels` changes the level an existing seed gives. Stored
  levels don't change. The finds are drawn last, so a change to them leaves the rest
  of the level as it was.
