# AGENTS.md: libs/codex

The game's content (package `com.pessimisticit.scarcity.codex`), split from the
model in #1522. Depends on `libs/world-model` only; pure like it (no Spring, no
JDBC). Read the root `AGENTS.md` and `libs/world-model/AGENTS.md` first.

- `codex.mob`: category classes (`Humanoid` …), faction interfaces (`Goblinkin` …)
  and mob classes (`Goblin` …), each extending `world.model.mob.Species`.
  A new mob is one class and one line in `SpeciesList`.
- `codex.item`: item classes (`Dagger` …) extending the model's abstract
  categories (`Weapon`, `Armour` …). A new item is one class and one line in `ItemList`.
- `Codex` implements `world.model.Content`, registered in
  `META-INF/services/com.pessimisticit.scarcity.world.model.Content`. Resources: `kits.json`,
  `factions.json`, `appearances.json`.
- Tests: the model's content-dependent tests live here, in the model's own
  packages (`com.pessimisticit.scarcity.world.model…`) so they keep package-private access; the
  rule helpers (`FakeContext`, `TestArea`, `Fixtures`) come from world-model's test-jar.
  `MobsTest` and `ItemPrototypesTest` write the golden dumps `src/test/resources/golden/mobs.jsonl`
  and `items.jsonl` (`-Dgolden.update=true`), which `content/sprites` checks.
- A consumer needs this module on its classpath (runtime for services, test scope for libraries);
  without it `Content.get()` throws.
- A pure move changes no value and no draw order.
