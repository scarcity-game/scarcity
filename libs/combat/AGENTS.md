# AGENTS.md: libs/combat

The fighting rules (package `com.pessimisticit.scarcity.combat`; #451, epic
#449). Contract: `docs/action-types.md` ("Combat") and
`docs/resources.md` ("Attributes and factions": the keys these rules read).
Why it is a lib of its own: `docs/decisions.md`, 2026-11-26; why every hit's
math lives here, thrown ones too: 2026-12-16.

**Pure.** It depends on `libs/world-model` and nothing else, even in tests
(the enforcer rule `pure-combat` bans Spring, JDBC and `resource-model`).
`libs/world-engine` test-depends on this lib and runs strikes and throws
through the engine, so this lib can't depend on the engine (a cycle). Unit
tests use world-model's test jar (`FakeContext`, `TestArea`,
`ScriptedRandom`). Tests need no Docker. Lint applies with no baseline entries.

## API
| type | what |
|---|---|
| `Combat.addTo(catalogue)` | `catalogue` with `strike`, `bash`, `throw`, `melee-attack`, `line-attack` and `damage` (`Catalogue.with`); a name already there is an error |
| `Combat.standard()` | `Catalogue.standard()` with them: what `services/world` runs |
| `Strike` (`strike`, an `Action`) | params `{target}`. `start` timing; the duration is the blow weapon's `strikeTime`, times `1 + soft(item kg / strength, MASS_K)` (2) for a wielded item, divided by the blow weapon's skill factor. It starts only when the target is in the area, has a radius, isn't the striker, and is within `reach(striker)` (the blow weapon's `reach`), measured by `gap(a, b)`: the centre distance minus both radii, with no wall between them (`RayCast.wallBetween`); `inReach(view, a, b)` is both, for controllers. It triggers `melee-attack`. `specFor(target)` is the `ActionSpec` a controller sends |
| `StrikeOdds` | `of(areaView, striker, target)`: what a strike would draw, for `GET /api/world/odds/strike`: the hit draw and its chance, the hp a hit takes after armour, the duration. It reads `MeleeAttack.Blow`, `Damage.taken` and `Strike.seconds`, which the rules themselves use: change a formula there, never here |
| `Bash` (`bash`, an `Action`) | params `{target}`, offered by every equipped world-model `Shield`. `start` timing; the duration is `BASH_TIME` (1.2 s) divided by the `shields` skill factor. It starts only when the basher holds a shield (`shieldOf`), and the target is in the area, has a radius, isn't the basher, and is within `REACH` (0.2 m) by `Strike.gap` with no wall between them. It triggers `melee-attack` with the shield's id; `blowOf(grams)` is what a blow with a shield of that mass is struck with (`shields` skill, bludgeoning `BASE_DAMAGE × (1 + soft(kg, MASS_K))`, `ACCURACY`). `specFor(target)` is the `ActionSpec` a controller sends |
| `Throw` (`throw`, an `Action`) | params `{at, spread, recovery, projectile}`. `start` timing; the duration is the recovery. `at` must differ from the thrower's position. It triggers `line-attack`. `params.spec()` is the `ActionSpec` a controller sends |
| `LineAttack` (`line-attack`, an `Effect`) | aims from `from` at `at` with a gaussian scatter, casts with world-model's `RayCast` to the first obstacle, `damage`s what it met (mean `THROWN_DAMAGE` (5) × √(item kg) × the thrower's strength factor × its `throwing` skill factor (which also divides the scatter's sd; the `Result` has `scatter` and `throwing`; it triggers `discover-skill` of `throwing` if absent), typed by the item's weapon, else bludgeoning) and lands as the projectile's item or debris (`break`) |
| `Arms` (package-private) | `new Arms(entity).weapon()`: the one place a blow's weapon is chosen: `wielding`, else `naturalWeapon`, else `Arms.FIST` |
| `Soft.of(x, k)` | `ln(1 + x / k)`: the one diminishing-returns curve every combat factor goes through, no caps (#238). It lives in `libs/world-model` (`world.model.Soft`), since toughness, a levelling rule, uses it too |
| `Damage` (`damage`, an `Effect`), `DamageRoll` | lowers `hp` by a truncated gaussian split by the blow's `damageTypes`, each part divided by `1 + soft(armour of that type, ARMOUR_K)` (`ARMOUR_K` 4; the armour is the target's `Creature.protection()`; deterministic, the draw unchanged), not below 0; its result records per type the part, armour, divisor and damage taken, and the total; may `bleed`; `die` at 0. `Projectile` is what a throw throws: no damage of its own |
| `MeleeAttack` (`melee-attack`, an `Effect`) | params `{source, target, shield}` (`shield` optional: a bash's shield id, whose `Bash.blowOf` is the blow weapon; else `Arms`). Adds `source` to the target's `foes` (hit or miss), then draws `hit`, a gaussian with mean `ln(accuracy / evasion)` and sd `HIT_SD` (0.7); above 0 hits (#1483). `Accuracy`: the blow weapon's `accuracy` × dexterity factor. `Evasion`: size (`REFERENCE_RADIUS`, `SIZE_POWER`) × dexterity factor × mobility (`IMMOBILE` with no speed) ÷ encumbrance (worn kg but the main-hand weapon, per strength, `ENCUMBRANCE_K`); each factor through `Soft.of(x, k)` = ln(1 + x/k) (`DEXTERITY_K`). A hit and triggers `damage`, `from` the source's position, with the blow weapon's `damageTypes` and `DamageRoll.around(force.mean)`, `force.mean` = `weapon.damage × strengthFactor(strength) × skillFactor(weapon skill)`; skills (docs/resources.md, "Skills"): `skillFactor(level)` = `1 + soft(level, SKILL_K)` (9) multiplies accuracy and damage by the blow weapon's skill, evasion by `dodging` and by the shield factor `1 + Σ shield.evasion × skillFactor(shields)`, and divides the encumbrance's worn kg by `skillFactor(armour)`; before any damage it triggers `discover-skill` (`DiscoverSkill`) for the source's weapon skill and, for a target with attributes, `dodging`, `armour` (body armour equipped) and `shields` (a shield equipped), each only if not yet discovered. No new draws. Its `Result` logs `accuracy` (with `skill`), `evasion` (with `dodging`, `shield`, `armour`) and `force`. `strengthFactor` = `1 + soft(strength, STRENGTH_K)` (4), sd `DAMAGE_SD` (0.1) × mean, truncated to `[0, Double.MAX_VALUE)`. `result` `{accuracy, evasion, hit}`, or `{skipped}` when the source or target is gone, the target has no hp, or the source has no attributes |

## Adding a rule
One class per action or effect, wired in `Combat.addTo` through
constructors, as world-model's rules are (its AGENTS.md, "Rule classes get
their collaborators through constructors"). Every random outcome is a
`ctx.draw(for, Draws…)`. A key a rule reads from an entity has to be a
world-model `Entity` key, because entity JSON rejects unknown keys. Put the
key there and document it in `docs/resources.md`. Add the rule's row to
`docs/action-types.md`.

## Tests
`CombatTest` (the catalogue against the "Combat" tables, and the throw's
start rules), `DamageTest`, `LineAttackTest`, `StrikeOddsTest` (the odds
against the draws a blow makes): effects run against
world-model's `FakeContext` with a `ScriptedRandom`. `StrikeTest`, in
`libs/world-engine`, runs one strike per test through `Engine.advance`: reach
edge to edge, a hit and a miss with their logged draws, damage never below 0,
a kill (through `damage`'s death rule), and the strike time.
