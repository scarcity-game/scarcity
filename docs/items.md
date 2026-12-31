# Items: stashes, equipment, weapons and armour

Part of the game-state contract; the core is [`resources.md`](resources.md).

## Items and stashes
An **item** has a `prototype` (an item class of `libs/codex`, a namespace apart
from the entities'), a `name`, and how much of it there is:

```json
{"resourceKind": "item", "id": "item:…", "version": 1, "children": [],
 "prototype": "pebble", "name": "pebble", "measure": "count", "count": 3.0, "mass": 90.0}
{"resourceKind": "item", "id": "item:…", "version": 2, "children": [],
 "prototype": "rubble", "name": "rubble", "measure": "mass", "mass": 60.0}
```

- `mass` is always present: grams, above 0, the total of all of it.
- **`measure`** comes from the class:
  - `mass`: by weight, like rubble or water. No `count`.
  - `count`: by number, like pebbles or arrows. `count` is a whole number of at
    least 1. The pieces differ, so `mass` isn't `count` × one piece.
  - `unique`: one of a kind, like a weapon or armour. No `count`, and it never
    combines.
- **Like items combine:** the same `prototype`, neither `unique`. Combining
  adds `mass` and `count`; the item that was there keeps its id, and the other
  is never made.
- **An item with anything of its own must be `unique`,** or combining would
  lose it. Every equippable item is.
- **Item classes answer questions and never change the wearer:** what actions
  they let it take, what they add to its protection and evasion. So nothing is
  undone when an item comes off.

**On the floor an item is always in a stash**, even alone; no item is a child
of an area. A stash is an entity: `entityKind: "fixed"`, `prototype: "stash"`,
`overlap: true`, not damageable, with its items as `children`.

- It isn't a physical object. Its `mass` is its items' total and its `radius`
  that of a pile of that mass, within limits (`Stash.radiusFor`). The engine
  keeps both current in the advance that changes its items.
- An item that comes to rest within **twice the stash's radius** of its
  position joins it (`action-types.md`, `settle`).
- A generated area is made with stashes on its floor (`areas.md`, "What lies on
  a floor").
- **There is no empty stash:** whatever removes the last item destroys the
  stash in the same advance.
- Stashes don't move and don't merge.
- A stash made in an advance together with its first item is at version 2:
  made, then given the item. Combining onto an item changes only that item.

**A creature carries items as its children too.** Its own `mass` stays its
body's.

- **An item gets a new id when it changes holder** (`take`, `drop`, a death),
  or stacks onto a like item there. Don't track an item by id across holders.
- **`putDown: true`** is on an item that lies where somebody dropped it on purpose, until it is
  taken: a walk doesn't pick it up again (`actions.md`, "Going somewhere"). A pile with such a
  piece in it has it too.
- What a creature carries crosses stairs with it, keeping ids, versions and
  `equipped`.
- A creature that dies drops what it carried, and each item settles where it
  fell.

Items are in their area's batches, log and checksum like entities.

## Equipment
A creature's **`category`** is its body plan, from its prototype. It has the
same name as its sprite category in `content/sprites`, and says which **slots**
the creature can wear items in
(`libs/world-model/src/main/resources/categories.json`).

- A creature's **`slots`** lists them. It is **derived**, and absent when there
  are none. The names and their order are `Slot`'s, and every list of slots is
  in that order.
- An equippable item has **`slots`** too, from its class: those it fills when
  equipped, all at once (a great club fills both hands).
- **`equipped`** is `true` while the creature that carries the item wears or
  wields it, and absent otherwise.
- Carrying and wearing are separate: any creature may carry any item, but it
  equips one only into slots its category has, at most one item per slot.
  Equipping takes off what was there. An item that leaves a creature is no
  longer equipped, except across stairs.
- Carried mass doesn't slow anyone.

What mobs come with is in `action-types.md`, "Kits".

## Weapons
A blow is struck with a **weapon**, a flat object, every number above 0:

| key | meaning |
|---|---|
| `skill` | the skill its blows use (`creatures.md`, "Skills"): `daggers`, `swords`, `clubs`, `maces`, `hammers`, `axes`, `spears`, `polearms`, `staves`, `flails`, `unarmed`, and `shields` for a bash. Item classes and species' `skills` use exactly these |
| `damage` | hp before the wielder's strength |
| `damageTypes` | `{slashing, piercing, bludgeoning}`, each ≥ 0, summing to 1: how the damage splits |
| `accuracy` | a factor of the hit odds, about 1 |
| `reach` | metres, edge to edge |
| `strikeTime` | seconds the blow takes; a wielded item's mass slows it |
| `procs` | the chance of each of its procs on a hit, by name (`action-types.md`, "Procs"): `{"crit": 0.031}`. Absent for none: a natural weapon, or one made before there were any |
| `finesse` | the share, 0 to 1, of what its wielder's attributes add that is dexterity's; the rest is strength's. A dagger's is 0.8, a battle axe's 0.1. Absent for 0: a great axe, a natural weapon |

- A **weapon item** has a `weapon`, from its class; all but its `skill` and
  `damageTypes` are varied when it is made. Its chance to `crit` isn't its class's: it is
  drawn then, last ("Quality").
- **`finesse`** is the design and isn't varied. It splits the attributes for a
  blow's damage, a throw's damage and a throw's range alike, and says how much strength
  shortens the lower tail of the damage and dexterity lengthens the upper one
  (`action-types.md`, `melee-attack`).
- **`throwable`** is `true` on an item made to be thrown, and absent on any
  other, which can't be: knife, dagger, hatchet, spear, javelin, and the dart, rock
  and pebble, which are no weapons in the hand. A thrown one strikes with its weapon's
  `accuracy`, `damageTypes`, `finesse` and `procs`, but its damage is by its mass
  (`action-types.md`, `line-attack`).
- A **creature** has an optional **`naturalWeapon`** (fists, a bite, claws),
  its `skill` `unarmed`.
- A creature's **`wielding`** is `{weapon, mass}` of the weapon equipped in its
  main hand, absent when there is none. The engine keeps it in step with the
  creature's items: never set it yourself.
- **The blow uses `wielding.weapon`, else `naturalWeapon`, else a default
  fist.**

## Armour
Armour is a **protection** per damage type, `{slashing, piercing,
bludgeoning}`, each ≥ 0. A blow's damage of a type is divided by
`1 + ln(1 + protection / 4)`, so 10 removes about 56% and 100 about 77%
(`action-types.md`, `damage`).

- An **armour or shield item** has **`armour`**, `{protection, coverage}`:
  `coverage` (0 to 1) is the share of the body it covers. Only `protection` is
  varied when it is made.
- A **shield** also has **`shield`**, `{evasion}`, not varied. While it is
  equipped it multiplies its holder's evasion by
  `1 + evasion × (1 + ln(1 + shields / 9))`, `shields` being the holder's skill.
- A **creature** has an optional **`naturalProtection`** (hide, scales), a
  protection from its species.
- Its **`wornProtection`** is the sum of `protection × coverage` over its
  equipped items, absent when it wears none. The engine keeps it in step, like
  `wielding`.
- Its armour against a type is `naturalProtection + wornProtection`
  (`Creature.protection()`).

## Potions
A **potion** is a `count` item, so like ones stack, that does something to the
creature that drinks it (the action `drink`). Carrying one lets a creature `drink`,
whatever its own `actions` say.

- **`draught`** says what it does, before it is drunk: `effect`, the effect it
  sets off first (`action-types.md`), with the params of all it sets off but for whom.
  It is **derived** from the item's class, never stored.

  ```json
  "draught": {"effect": "affect", "effectTemplate": {"name": "haste", "changes": {"speed": 2.5}, "span": {"until": 40.0}}}
  "draught": {"effect": "gain-max-hp", "share": 0.15}
  ```
- **"(2)" in its name is the level** of what it does (`creatures.md`, "Timed effects").
- What it does is at once, for good, or lasts (`creatures.md`, "Timed effects").
- Every potion of a class does the same: none varies, or stacking would lose it.

## The prize
What a dungeon is gone down for is a `Prize`: the main dungeon's is the
**quintessence of scarcity**, on floor 16 (`areas.md`, "Stairs").

- **A player that picks it up has won** (`games.md`, "Game status").
- **Any creature that holds it has 4 times its strength, dexterity, intelligence and
  skills.** The engine keeps the factor as its **`might`**, absent without one; its own
  attributes don't change, and neither do its level and hp. Rules read both through
  `Entity.affected`.
- A stash with one in it has its id as **`prize`**, kept by the engine.
- **A mob that sees one goes for it** before anything else and picks it up
  (`Grab`, `libs/behaviour`). An area is made some time before its player arrives, so
  one may have it by then. Nothing says so until the player sees that mob.
- It is dropped when its holder dies, like anything it carried.

## Enchantments
A weapon, a piece of armour, a shield or jewellery may have an **`enchantment`**, which
does something for whoever wears or wields it, for as long as it does:

```json
"name": "fine longsword of cleaving (3)",
"enchantment": {"name": "cleaving", "level": 3, "changes": {},
                "charges": {"use": "cleave", "amount": {"flat": 3.0, "share": 0.0}, "refill": 60.0}}
```

- **It says all it does,** like a timed effect (`creatures.md`), in the same terms:
  `changes`, `mending` (hp each second, an amount) and what uses it up; and `skills`, the
  levels it adds to each skill, `{"axes": 2.0}`, whether its wearer discovered that or not. So a new kind is
  content (`Enchantments` in `libs/codex`), not a rule, and there is nothing to identify:
  the item's name and its numbers tell everyone.
- **`charges`** fill up evenly, in `refill` seconds from nothing. Of what is spent one at
  a time (`dodge`, `cleave`, `land`, `swing-back`, `save-soul`) only whole ones count.
- **The wearer keeps the charge, and it starts empty when the item is put on.** Otherwise
  one could swap a spent item for a full one in the middle of a fight. The item itself
  never changes.
- A creature's **`enchantments`** are those at work on it, in slot order, kept in step by
  the engine like `wielding`: `{"item", "enchantment", "charge": {"share", "at"}}`, the
  charge being `share` full at game time `at`. Absent when there are none.
- **Rules read them together with the timed effects** (`Entity.changed`, `left`, `spent`):
  of what multiplies one number only the strongest counts, hp given back adds up, and
  the uses of a timed effect are spent first, as they would be lost. Levels of a skill add
  up.
- **Toughness changes `maxHp` when the item goes on or off,** and `hp` keeps its share of
  it both ways: otherwise taking the item off and on would heal.
- There is one kind for each attribute and each skill. A weapon's skill gets its kind by
  itself.
- **An amulet's enchantment answers damage, and only an amulet's does** (`action-types.md`,
  "Answers to damage"). Each comes in one level, with one charge: **swing back** (`refill`
  60 s) strikes back at whoever hurts the wearer in melee, **save soul** (600 s, the rarer)
  negates a deadly blow.
- An item has one at most. It costs nothing in weight or slots.
- They are weaker than the potion of the same name, as they never end.

Which kinds an item may have goes by its first slot:

| slot | kinds |
|---|---|
| `hand.main` | cleaving, accuracy |
| `hand.off` | stone shell, evasion, mitigation, shields skill |
| `head` | mitigation, intelligence, keen ears, eagle eyes, armour skill, listening skill |
| `neck` | swing back, save soul |
| `body` | regeneration, stone shell, evasion, mitigation, armour skill, toughness skill |
| `cloak` | dodging, evasion, stealth |
| `bracelet` | stone shell, strength, toughness skill, weapon skills |
| `ring` | regeneration, dodging, accuracy, evasion, mitigation, strength, dexterity, intelligence, dodging skill, weapon skills |
| `hands` | accuracy, mitigation, strength, dexterity, weapon skills |
| `legs` | dodging, stone shell, evasion, mitigation, dodging skill, armour skill |
| `boots` | dexterity, speed, stealth, dodging skill |
| `barding` | stone shell, mitigation |

(Weapon skills: one for each kind of weapon, `unarmed` and `throwing`.)

**Jewellery is never plain,** found or worn by a mob. Which other finds are enchanted is in
`areas.md`, "What lies on a floor"; the other gear of a kit never is.

## Quality
A weapon, armour or shield may have a **`quality`**: `crude`, `fine` or
`masterwork`. The key is absent for the **common** quality.

- The item keeps its plain `prototype`; its `name` has the word in front
  (`fine longsword`).
- Fixed factors (`Quality`) apply to its class's weapon `damage` and
  `accuracy`, shield `evasion`, armour `protection`, and `mass`. They cost no
  draw, and the variation of a made item applies on top.
- A weapon's **chance to `crit`** is drawn when it is made about 2% for `crude`, 3% for
  common, 5% for `fine` and 7% for `masterwork`, with an sd of a quarter of that, and is at
  most 10%. An item that is no weapon has none, though it is thrown.
- Reach, strike time, damage types, coverage and slots are the design and
  don't change.
- Creatures have tiers instead, as prototypes of their own (`goblin`,
  `goblin-warrior`, `goblin-chief`).
