# AGENTS.md: libs/world-model

The typed resources, their one JSON mapping (`WorldJson`), and the rules:
actions, effects and their `Catalogue` (`rules/`). Contracts:
`docs/resources.md` (its index says which file has which resource) and
`docs/action-types.md`.

**Pure.** Java and Jackson only. The enforcer rule `pure-model` fails the build
on Spring, Postgres or `resource-model`.

## JSON
- **An unknown key is an error**, never dropped. Add a key to the model before
  anything writes it. In a rolling deploy the reader ships before the writer.
  Only a mob's memory and the turn request and answer ignore one (`docs/actions.md`,
  "Memory").
- Optional values are absent, never `null`. Numbers are strict: no strings, no
  floats read as ints.
- **Validation lives in the constructors** (`Check`), so no invalid value exists
  however it is built. Messages read `<key>: <what>`. A resource read from JSON
  is checked in `validate()`.
- Records are immutable: copy lists and `params` in and out.
- `kind`, `dist`, `resourceKind`, `entityKind` and `prototype` pick the class on
  read. To act on a behaviour or a controller, call a method of its interface;
  never compare kind strings.
- Derived keys, such as `stepReach`, `slots` and `appearance`, are written and
  dropped on read.

## Content
The model never names a species, an item or a character class. They live in
`libs/codex` and are found through `Content.get()`, which throws without that
module on the classpath. So tests that need content live in `libs/codex`'s test
sources, in this module's packages. The rule test helpers (`FakeContext`,
`TestArea`, `ScriptedRandom`) are shared through this module's test jar.

## Rules
- **`Catalogue.start` is the one home of the start rules.** Each failure is an
  `InvalidAction` that names the key. Whether the entity is idle is the engine's
  check.
- **Rule classes get their collaborators through constructors**, so a test can
  wire a fake. `Catalogue.standard()` is the one place that wires them. The
  catalogue is the only lookup by name; nothing switches on a type's name.
- A new action or effect is one class, its line in `Catalogue.standard()` and
  its row in `docs/action-types.md` (`CatalogueTest` compares the two). Fighting
  rules go in `libs/combat`.
- An action a creature can take implements `describe`, with its numbers from the
  methods the rule calls (`docs/actions.md`, "Sheet"). Its words go in the
  client's `sheetWords.ts` and `actionWords.ts`.
- Params are records with their checks in the constructor.
- A duration can't draw. Draw in an effect and start a second action with the
  result, as `Ageing` does.
- Take randomness from `ctx.random()`. `ctx.draw` logs a draw, and is only for
  the `hit` and `damage` of `libs/combat` (root `AGENTS.md`, "Randomness").
- What the game makes from a prototype is varied with `ctx.draws().vary`,
  unlogged.
- **A number a timed effect may change** (`Capacity`) is read through `Entity.changed`
  at `AreaView.time()`, never straight from its key; attributes through
  `Entity.affected`, once. Its breakdown gets `Breakdown.affected`.
- **An action's `duration` is at the usual pace.** `BoundAction` divides it by how quick
  its entity is.
- **Changing hp:** start from `entity.asOf(ctx.time())`, which adds what it has
  regained. A blow that costs hp ends with `Creature.struck`.
- **Changing max hp:** use `Growth.withMaxHp`, which keeps hp's share of it.
  `Entity.withMaxHp` sets the key alone.
- **Changing cells:** only through `CellMesh`, which keeps the tiling. The effect
  that changes a cell also makes or removes its wall (`CellEdit`).
- An item changes holder by `destroyItem` from the one and creation in the other,
  so it gets a new id.
- The order of `materials.json` and of the lists in `Content` is the order draws
  run over them. Reordering changes what a seed makes.
