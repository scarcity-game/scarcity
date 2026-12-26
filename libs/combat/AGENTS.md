# AGENTS.md: libs/combat

The fighting rules: everything that decides whether something is hit and how
much it is hurt, thrown items included. Contract: `docs/action-types.md`
("Combat").

**Pure.** At compile and runtime scope it depends on `libs/world-model` only
(enforcer rule `pure-combat`). It can't depend on `libs/world-engine`, even in
tests: the engine test-depends on this module, so that would be a cycle. Tests
that need a whole advance (`StrikeTest`) live in the engine.

- **Only two draws are logged**, with `ctx.draw`: `hit` in `Attack`, which a blow and a
  throw share, and `damage` in `Damage`, whatever dealt it. Any other draw takes
  `ctx.random()` directly and is not logged (root `AGENTS.md`, "Randomness").
- Change a formula in the rule that uses it (`MeleeAttack.Blow`, `Damage`,
  `Strike`, `Missile`), never in `StrikeOdds`, `ThrowOdds` or `CreatureSheet`, which
  only read them. The sheet's breakdowns repeat a formula's steps: change them with it
  (`CreatureSheetTest` compares them).
- A rule that starts to read a stat gets an entry in `StatEffects`, or the
  character sheet doesn't tell of it.
- Diminishing returns go through `Soft`. No caps.
- `Arms` is the one place a blow's weapon is chosen.
- After a change to a rule or a constant, regenerate `libs/combat-sim`'s reports.

## Adding a rule
1. One class per action or effect, wired through constructors in `Combat.withFighting`.
2. A key it reads from an entity must be an `Entity` key in `libs/world-model`,
   since entity JSON rejects unknown keys. Document it in `docs/creatures.md` or
   `docs/items.md`.
3. Its row in the "Combat" tables of `docs/action-types.md` (`CombatTest`
   compares them).
