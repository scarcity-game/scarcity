# AGENTS.md: libs/world-seed

Makes new games (`DescentGame`) and their areas (`GeneratedAreas`). Contract: `docs/games.md` and
`docs/actions.md` ("Game time", "Controllers"). Depends on `libs/resource-model`,
`libs/world-model`, `libs/world-gen` and `libs/codex`. No Spring beans.

- **An area's species are drawn before its cell side**, so its passages fit the
  biggest of them (`Population`).
- **An area short of its branch's `minFloorArea` is redrawn** from its size on, a
  bounded number of times; then the roomiest is taken. Its strategy and material
  stay, so the mix of strategies does too.
- **The order of draws is what a seed makes.** Adding, reordering or reweighting
  the strategies in `GeneratedAreas` changes the area an existing seed gives. Stored
  areas don't change. The finds are drawn last, so a change to them leaves the rest
  of the area as it was.
