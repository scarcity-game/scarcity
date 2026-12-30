# AGENTS.md: libs/world-seed

Makes games: the seeded dive (`Seeder`), and new ones from a profile
(`DescentGame`, `DiveGame`). Contract: `docs/games.md` and
`docs/actions.md` ("Game time", "Controllers"). Depends on `libs/resource-model`,
`libs/world-model`, `libs/world-gen` and `libs/codex`. No Spring beans.

- **`WorldIds` are a contract with clients.** Never change one. Their order
  matters too: idle entities tie on time and act by id, so the
  diver sorts before its area's mobs and acts first.
- **Seeding is idempotent**: an existing game is never written. When two instances seed at once, the loser's
  duplicate key is caught.
- **There is no upgrade path.** A changed seed reaches a deployed world only if a
  migration in `libs/world-db` deletes the old game, which is then seeded afresh.
- A seeded area gets no log entry here. The caller begins a generated area's log
  in the same transaction (`Seeder.Generated`).
- **A level's species are drawn before its cell side**, so its passages fit the
  biggest of them (`Population`).
- **A level short of its branch's `minFloorArea` is redrawn** from its size on, a
  bounded number of times; then the roomiest is taken. Its strategy and material
  stay, so the mix of strategies does too.
- **The order of draws is what a seed makes.** Adding, reordering or reweighting
  the strategies in `Levels` changes the level an existing seed gives. Stored
  levels don't change. The finds are drawn last, so a change to them leaves the rest
  of the level as it was.
- Create many children with one `applyChildren`, not one `create` each.

Tests that touch Postgres extend `DbTest`: tests run in parallel, and it holds the
"database" lock. It runs `libs/world-db`'s migrations, so `modules.yaml` lists that
directory in this module's `paths`.
