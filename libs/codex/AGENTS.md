# AGENTS.md: libs/codex

The game's content. Depends on `libs/world-model` only, and is pure like it
(enforcer rule `pure-codex`). Read `libs/world-model/AGENTS.md` first.

- **A new mob** is one class in `codex.mob`, extending its category class and naming
  its game values in `profile()` (`SpeciesProfile.builder()`), and one line in
  `SpeciesList`. Put it under its rarity in `MainDungeon` too (`SpawnTableTest`). Give it
  the `challenge` of the mob most like it: the next rebalancing measures its own (root
  `AGENTS.md`, "Balance"). Never change a measured one by hand.
- **A new item** is one class in `codex.item`, extending one of the model's abstract
  categories (`Weapon`, `Armour`, `Potion`, ...), one line in `ItemList`, and one in
  `MainDungeonFinds` unless it is a by-product (`SpawnTableTest`).
- **A new kind of effect** that works for a while is one constant in `codex.effect.Effects`,
  whatever gives it.
- **A new kind of enchantment** is one constant in `codex.effect.Enchantments`. What a
  fight costs a character with one that is full is the measure of it: about 5% less at
  level 1, and no more than 40% less at its highest.
- **A new enchantment for mobs** is one line in `codex.effect.MobEnchantments`, with a
  `worth` like that of the one most like it; a rebalancing brings its row in
  `libs/combat-sim`'s floors.md to about 100%.
- **A new race, class or background** is one class in `codex.character` and one line in
  `Codex`. A race's appearance is its line in `appearances.json`.
- **A new crafted floor** is one class in `codex.wing`, extending `CraftedFloor`: its map
  and what the marks on it are; and one line in `BranchList`. `CraftedFloorsTest`
  (libs/world-seed) checks that everything on it can be reached; its rows in
  `libs/combat-sim`'s floors.md say how hard it is, and what an enchantment only its mobs
  have is worth.
- **A new wing** is one class in `codex.wing`, extending `Wing`, and one line in
  `BranchList`. `DungeonTest` checks its own creatures are of a level for every floor it can
  be entered from; `libs/combat-sim`'s `floors.md` shows how a fighter fares there.
- Kits, factions and appearances are the JSON files in `src/main/resources`.
- `Codex` is found through `META-INF/services`. Anything that builds entities or reads
  stored resources needs this module on its classpath: runtime scope for services, test
  scope for libraries. Without it `Content.get()` throws.
- The model's tests that need content live here, in the model's own packages, so they
  keep package-private access. Their helpers come from world-model's test jar.
- `MobsTest` and `ItemPrototypesTest` check the golden dumps `mobs.jsonl` and
  `items.jsonl` in `src/test/resources/golden`, which `content/sprites` reads. Rewrite
  them with `-Dgolden.update=true` when a mob or an item changes.
- A category class says what its mobs' voices are (`voices`: `howl`), which gives them
  `yell`. A species may override them; with several, each mob keeps one. A voice has to
  read as a verb and, after "a", as a noun: the client writes both.
- A pure move changes no value and no draw order.
