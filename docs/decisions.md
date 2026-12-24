# Decisions and their reasons

Why things are the way they are. The rules themselves live in
[`AGENTS.md`](../AGENTS.md) and the other `docs/` files; read this when you
want to change one. Entries say what holds now: a revised decision is
rewritten in place with the date of the revision, not appended. Superseded
history is in git.

This file holds the **recent and in-progress** decisions: those of the last
few days, and older ones whose work is still open. The rest are in
[`decisions-settled.md`](decisions-settled.md). An entry moves there once
it has stood for a while and its issues are closed; one that is revised
again moves back here with the date of the revision.

## Future ideas the design stays open for
Several players in one area (an advance stops when any controlled resource is
idle), interest management, deltas in patches, Redis Streams
for fan-out, area leases across `world` instances, and services that control NPCs at different levels of intelligence through
the same intents API.

## 2026-12-24: fog of war for players (#1554)
- **What.** An area with a user's living character in it is served as that character's view: what it perceives, by the
  mobs' line of sight, and what it remembers. docs/resources.md, "What a player sees".
- **The human's choices.** Remembered cells show creatures as well as items, dimmed. Spectators see exactly what the
  player sees, until areas have several players. A dead character's player sees the whole level. Noise is separate work.
- **One stored view per area, whoever asks.** Reads, batches and checksums then agree with no rule per caller, and
  `subscriptions`, whose version map is shared by an area's sockets, didn't change. Several players need a view each,
  and a socket that says whose it wants.
- **Versions of its own.** Going out of sight changes what is shown and not the thing, and a client ignores a change with
  no new version. True versions would also tell that something unseen is acting.
- **Followed through the log,** not compared at the end of an advance: what crosses the character's sight within one is
  shown and logged where it was seen.
- **The log is filtered with it,** or it would tell all that the fog hides. A blow from the dark still names its
  striker's id: the player knows they were hit.
- **Seen empty is forgotten,** unlike a mob's memory (below): a mob must go on looking for its quarry, a player
  is shown the place as it is.
- **Cost.** 1 to 5 ms an advance on descent levels of 900 to 1,300 cells, whose load takes 60 to 105 ms.
- **Floors have a colour,** the human's choice: unseen, remembered and seen floor could not be told apart. It is drawn
  last in a level's making, so a seed's layout, walls and mobs are as before; what is drawn after the level (ids, the
  character) shifts.
- **Games already running** begin their view at the next advance; levels left before that are shown whole.

## 2026-12-24: the web client is for desktop only
- **What.** `clients/web` is made for desktop browsers: a mouse, a keyboard and a window of at least 960x720. It has no
  layout for phones or narrow windows (the stacked one under 720 px is gone) and no touch gestures. A narrower window
  scrolls sideways.
- **Why.** The human's choice. The web client began as one of several interchangeable front ends (native, Electron), the
  place to start. A map, an inspector and a log side by side is a desktop design, and fitting it to a phone too cost
  each new panel a second layout and its screenshots.
- **Mobile, when the need arises,** is a separate module under `clients/`, with its own design. Nothing is prepared for
  it now. The server's contracts (REST, the WebSocket, intents) still assume nothing about the client, so it can use them.
- **Why 960 px.** Half of a 1920 px screen, so the game fits beside another window.

## 2026-12-23: mobs follow by the stairs, and a giant fits where it follows (#1505)
- **What.** Mobs that think can `traverse`, and go after a player or npc they are hostile to that left by stairs near
  them (`actions.md`, "Pursuit"). One too big for the area it gets to goes past walls as wide as that area's `passage`
  (`resources.md`, "Too big for an area").
- **Why the clamp** (the human's idea and choice): nothing gets stuck, and there is no state to interrupt. Squeezing
  slower would put a body inside walls just the same, so it bought nothing against that; the wall check on blows (below)
  is what makes the overlap harmless. Given up: a giant can't be escaped through a gap it doesn't fit.
- **Why the area runs on.** It used to stop at the departure, so no mob ever had a turn in which to follow. It runs on
  only while somebody is after the traveller, so an ordinary departure costs nothing.
- **Why a trail on the stairs.** Intelligence services keep no state, and a mob isn't told that its quarry left
  (#1551): it has to see it on something. It is sent stairs only in sight, as anything else.
- **Walls only.** Against creatures the whole body counts, so a giant still fills a corridor.
- **Cost.** The area left can be up to 10 s ahead of the game, and returning at once jumps to its time. Rejected:
  running both areas in step, which needs two areas locked for as long as the chase lasts.

## 2026-12-23: a wall between two creatures stops a blow (#1505)
- **What.** `strike` and `bash` need the line between the two centres clear of walls and other fixed obstacles
  (`RayCast.wallBetween`), besides the reach edge to edge. Creatures on the line don't count, so a long weapon still
  strikes past a friend.
- **Why.** Reach is measured from the body's edge and took no notice of walls, so a creature could be struck through a
  thin one. It matters more once a big creature may stand in a passage narrower than itself (#1505, next).
- **The centres,** as a thrown item's line starts at the thrower's centre. So two creatures whose edges are in reach
  round a corner, but whose centres have the corner between them, can't strike each other.

## 2026-12-23: hp keeps its share of a raised max hp
- **What.** Raising `maxHp` (a level, toughness) raises `hp` in proportion; lowering it only caps `hp`. One rule for
  every cause, those to come (potions, damage to max hp) included: `Growth.withMaxHp`.
- **Why.** `hp` used to rise by as much as `maxHp`, so a nearly dead creature healed the whole gain, and a skill point
  kept for `toughness` was an emergency heal. In proportion, it gains least when it is hurt most.
- **Open.** The two halves aren't inverses: at 6 of 10, a max lowered to 5 and restored leaves 10 of 10. Nothing
  lowers a max yet; an effect that does so for a time has to settle what its end does to `hp`.

## 2026-12-23: what intelligences perceive and remember (#1551, #1552, #1553, #1554)
- **What.** Intelligence services stay stateless. world tells a mob's service only what the mob perceives, stores its
  memory, sends it with each turn, and saves the new one in the transaction that applies the action. In order: line
  of sight (#1551), last-seen memory (#1552), the mind field with predator as its first user (#1553, #1511), fog of
  war for players (#1554).
- **Two parts.** Perception is typed and written by world: whom it last saw, where and when, and the cells it has seen.
  The mind is written by the intelligence, and world keeps it without reading it: its mode, since when, its goal. It
  is typed: the human chose that over the opaque, size-capped object first planned, and fields are added as
  intelligences need them.
  It comes only with a turn's answer, never through the intents API: a player's client has no mind to keep.
- **A searched place is forgotten (#1552).** A stateless service would otherwise go back for ever to where it last saw its
  quarry. Searched, not seen empty from afar: that forgot a quarry the moment it stepped round a corner. A mob remembers only those it is hostile to; one that has to remember others changes that.
- **Hidden.** Both are kept apart from the resources clients read, so a player can't see what a mob intends.
- **No home level (#1558).** Every mob knows only the cells it has seen, wherever it was made. For a few hours a mob
  knew the level it was made in; the human dropped that: a new level already runs ahead for its mobs to explore, and
  one rule for all is simpler.

## 2026-12-23: the descent, and a death that ends the game (#1508)
- **What.** The `descent` profile: the user's character goes down generated levels, with its gear (#709), until it
  dies. The advance that kills a game's last character closes the game (`died`) with a `result`: how deep, how long,
  what level, how many kills, killed by what.
- **Any game with a character in it**, not a flag on the profile: permadeath is a rule of the game, so an arena's
  character ends its arena too.
- **The kills are counted, not read from the log.** The area logs are pruned after some hours and a descent may take
  days, so `die` counts them on the killer, a mob's as a player's. Whose kill it is is whose action set it off.
- **The engine reports deaths** as it reports departures; world decides what one means for the game.

## 2026-12-23: creatures regain hp all the time, and a blow holds it back (#1503)
- **What.** Every creature regains a share of its max hp each game second, from its race or species, raised by its
  strength and dexterity on the `Soft` curve; level counts through max hp. A blow holds it back, fading with e^(−t / 20 s),
  down to a minimum share the species keeps; damage that lasts (poison, later) doesn't. No lasting wounds. docs/resources.md, "Regeneration".
- **Why no combat state** (the human's choice). "In combat" needs an edge (who counts, how far, for how long) that
  players then play around. The fade does what a quiet period would with no edge. #1503 had proposed the period.
- **The minimum** (asked for in review: a troll's fivefold healing must tell in a fight) is a species value, a tenth
  for most and half for the troll, so that a skill can raise it later.
- **Worked out, not ticked.** `healing` keeps the time the hp is as of; the closed form is exact however it is split.
  The hp rides on entries that write the creature anyway, so there is no `regenerate` entry, as #1503 had proposed: it
  would have been one per hurt creature per turn.
- **Later.** A regeneration skill and gear that adds to the rate; a `rest` action; wandering monsters (#1539), the
  cost of waiting. Until then waiting is free.

## 2026-12-22: what lives on a floor is rarity times depth (#1507)
- **What.** A generated area is made with mobs from its branch's spawn table (docs/resources.md, "What lives on a
  floor"). A branch is a class (`DungeonBranch`; `MainDungeon` in `libs/codex`), not a data file, as the human asked in
  review: mobs are named by their classes. A species' weight is its rarity in the branch times a log-normal
  curve about its home floor, which follows from its level. The dive's one mouse is gone.
- **Why two factors.** Rarity is a matter of theme and is written by hand; depth is a matter of danger and follows
  from the level the species has already. A themed branch is then a new list, and a retuned species moves by itself.
  A curve in the ratio of floors has no cutoff, so a floor has its regulars and, rarely, something from further down.
- **Rejected.** Minimum and maximum floors per species, as DCSS lists them (73 hand-set ranges per branch, and hard
  edges); rarity from the level alone (a troll would be as common in a crypt as a wight).
- **Tuned** in `libs/combat-sim` (`floors.md`): a fighter that cleared every floor above wins 70 to 96% of single fights
  at full hp on floors 1 to 12 and 55 to 67% from 16 down. Homes 1.8 floors apart per mob level, for 3, gave 37 to 55% by floor 11. It says
  nothing of a whole floor: hp doesn't come back yet (#1503), so 12 mobs a floor is to be judged again with it.
- **Draws.** The mobs' species are drawn before the level's cell side, which is sized for them (#1519), and the mobs made
  after the stairs, so a seed makes another level than before. Stored levels are untouched.

## 2026-12-22: each species names its intelligence (#1514)
A mob class names the intelligence service that plays it (`Species.intelligence()`), which becomes its
prototype's `controller`; `spawn-make` keeps it, and a den's `spawn` params lose `controller` (stored dens are
migrated, V25). Hunting beasts name `predator`, passive ones `grazer`, the mouse `microbe`, and the rest
`brawler`, including the unthinking ones (slimes, oozes, insects, fungi, zombies) that will move to `microbe`
in #1510 once it can fight: moving them now would leave them only wandering. Until `predator` (#1511) and
`grazer` (#1512) exist, world's registry maps both to brawler's URL, so nothing plays differently yet.
Chosen with the human over naming only the existing services (each later issue would reassign its species)
and over moving the unthinking ones to microbe at once.

## 2026-12-21: the simulator fights the game's character; toughness raises max hp (#1518)
- **What.** `libs/combat-sim` no longer fights its own fighter build: it makes the game's character
  (`Characters.make`, human fighter adventurer) and grows it with the game's own rules (`Growth`: `levelledUp`,
  `raised`), so the sim and the game can't drift. The human, fighter and adventurer are tuned there until
  `fights.md` is back near its targets: human hp 10.5, `hpPerLevel` 2.5, strength 3, dexterity 5, intelligence 3,
  +0.15 of each a level, the rules' fist; fighter aptitudes `toughness` 1.2, `armour` and `shields` 1.1, `throwing`
  and `unarmed` 0.9, the rest 1.0; adventurer as before (`swords` 1.0). Of the 48 judged cells, 9 sit just off target,
  all in the tails (1.0% for 0.5%, 96.2% for 98%), where the old build sat on target only through a quirk: it varied
  its level and took the floor, so a level 3 fighter had level 2's hp half the time.
- **Toughness.** A skill like the rest (discovered by losing hp and living, trained with points, a mob can have it
  from its species) whose factor `1 + ln(1 + toughness / 9)` multiplies max hp, retroactively: max hp is always the
  untoughened hp (race's or species', plus each level's `hpPerLevel`) times the factor (hp keeps its share of it since
  2026-12-23). The human chose this over scaling only later levels' hp. `Soft` moved
  from `libs/combat` into world-model, the levelling rules being there.
- **`hpPerLevel` is the race's.** The human chose race over class: hp growth is the body's, and the class's say over
  hp is its `toughness` aptitude (the fighter's 1.2), so the class sets aptitudes and nothing else.
- **Aptitude 1.0 is the sim's tuned fighter.** The human chose this over keeping the fighter at 1.3 to 1.4 and
  weakening the human: aptitudes read as "how much faster than the tuned baseline", and a class's role shows in where
  it is above or below 1.0.

## 2026-12-19: characters are made from a race, a class and a background (#1487)
- **What.** A user's character is a `player` made from three choices, each shaping it over a different span. The
  **race** is its body for life: size, mass, speed, hp, attributes and what each level adds to them
  (`attributeGains`), its unarmed weapon, and modifiers on its class's aptitudes; its name is the `prototype`. The
  **class** is how it grows: `aptitudes`, the levels one skill point buys in each skill (`hpPerLevel` moved to the race
  in #1518). The
  **background** is only how it starts: its skills and its kit. Every character has the same actions. One of each so
  far: human, fighter, adventurer. `Characters` (world-model) is the catalogue, an injected
  instance built from `Content`, and makes a character as a den makes a mob: unlogged `Draws.vary`, level set to 1.0,
  the kit drawn and equipped with `Equipment` (moved from world-engine into world-model, so the making can dress the
  character the way the engine does). The player stores `characterClass` and `background` for the character sheet
  (#1488). The arena puts the user's character in the middle instead of the attribute-less spectator, which is gone.
- **Why aptitudes, and why from the class.** The human chose class-driven roles. WoW's class gates abilities, so found
  gear outside the role is wasted, which hurts in a roguelike whose loot is random; DCSS's background touches only the
  start, so it stops mattering after a few floors, and its species' aptitudes carry the run. Here the class carries the
  run through aptitudes, which bias without locking (a fighter can still become a caster, at about twice the points),
  and stay soft under the skills' log factor: 20 points at 1.5 reach factor 2.47, at 0.5 1.75. A character's aptitude
  is its class's times its race's modifier, so a race can lean too (a clawed race at `unarmed`) without a second
  system. `raise-skill` reads the entity's `aptitudes` (1.0 when absent), and `level-up` its `attributeGains`, so the
  rules stay the same for mobs and characters; a mob simply has none yet. Abilities unlocked at skill thresholds
  (any class can reach them, an apt one sooner) are a later idea, not decided.
- **Why classes, not JSON.** #1487 asked for JSON content, written before content moved into `libs/codex` as classes
  (#1522). Races, classes and backgrounds follow species and items there, found through `Content`, so all content is
  found one way; a class can also say things JSON can't, when a class or background gains rules.
- **Why the arena keeps its relations.** The arena's factions stay hostile to each other and not to `player`, so mobs
  leave the user's fighter alone; a mob it strikes may strike back. The user chose this over making the arena a fight
  to the death, which the descent game (#1508) will be.

## 2026-12-18: gear for hands, legs and feet, and a mark for item quality (#1506)
- **What.** Gloves, gauntlets, leggings, chausses, greaves and boots are drawn: new overlays that hang on new anchors
  (`leg.*` turned along the shin, `foot.*` upright) of the four categories that wear them (humanoid, smallfolk, giant,
  skeleton). An overlay's `anchor` may name several, and is drawn at each (gloves on `hand.main` and `hand.off`). A worn
  item that isn't of the common quality carries its `quality` in the appearance's `equipment`, and the client draws that
  quality's mark (`qualities` in `sprites.json`: a rusty blot, a silver stud, a golden one) at the overlay's `mark` point.
- **Why the wire changed a little.** The item keeps its plain `prototype` and a separate `quality` (#1500), but a creature
  stores only what it `wearing`, so the appearance couldn't know it. `wearing` entries now carry the quality's word in front
  (`fine-longsword`, the form the docs already used for it): one key stays one list, the engine writes it where it already
  wrote the prototype, and `Quality.ofWorn`/`prototypeOfWorn` split it. A mark, not a recolour: most gear paints one or two
  slots, a paint shift would be unreadable at 32 px, and a mark reads the same on every item and wearer.
- **Large creatures** need no art change: the client already scales each sprite by its entity's `radius`
  (`spriteScale`), so the lifted radii (#1517) are drawn at their real size.

## 2026-12-18: content moves out of world-model into libs/codex (#1522)
- **What.** `libs/codex` (package `com.pessimisticit.scarcity.codex`) holds the content: every mob class with its
  category classes and faction interfaces, every item class, and `kits.json`, `factions.json`, `appearances.json`.
  `libs/world-model` keeps the resource types, `Species`, `FactionMember`, the abstract item categories, the rules and
  the lookups. It finds content through `Content`, a `ServiceLoader` interface (`species()`, `items()`, data files)
  that codex implements (`Codex`); no content, or two, on the classpath fails loudly on first use.
- **Why.** Content grows (53 species, 60 item classes) and the model was cluttered; the model should read as the
  rules' vocabulary. A `ServiceLoader` lets the model stay free of a dependency on codex, as the catalogue finds rules by name.
- **Consequences.** Whoever builds entities or reads stored resources needs codex on the classpath (runtime for
  services, test scope for libraries). Most model tests use content, so they moved to codex's tests, in the
  model's own packages (to keep package-private access); the golden dumps went with them. A pure move: no value or draw changed.

## 2026-12-17: combat constants tuned against the simulator (#238)
- **What.** `SKILL_K` 5 → 9, `ARMOUR_K` 5.82 → 4, `SIZE_POWER` 0.5 → 0.3; the great club's damage 4.0 → 5.5
  (it was worse than the longsword and a shield at every level, and ogres and trolls carry it too); the sim's human
  fighter has 14 hp at level 1 and gains 4.5 a level (was 12 and 1.2), near a species' 3 to 4.5 hp per level.
  `HIT_SD` and `STRENGTH_K` are left (the sim showed them to be no lever).
- **Why.** The fighter was too weak everywhere (9 of 48 cells on target); its hp, not a combat constant, was the
  biggest gap. A fresh fighter has no skills where a tier 1 creature has 2 to 3, so a gentler `SKILL_K` closes that
  gap, rather than a starting skill spend (which needs a new rule and would favour no one at higher levels).
- **Levelling is not made easier.** The experience curve is unchanged: the sim fights are duels with full hp, no
  items, terrain, kiting or range, which a real game has, so levelling stays hard from the sim's view.
- **Targets re-based.** Against the old targets the new constants still get 9 of 48: they asked a level 3 fighter to
  beat the level 5 ogre 45% of the time, though creatures two levels apart are 85 to 90% against each other, and a
  level 5 fighter to beat the level 7.5 captain half the time. `roster.json` now has tier 3 near 0 until level 5 and
  at 60 to 75% at level 10 (the drake and troll hardest), tier 2 lower at levels 1 and 3, tier 1 matching the sim.
  All 48 cells are on target (500 fights; the edges are noisy, `libs/combat-sim/README.md`).
- Item and creature fights draw nothing new, but outcomes of every game with a fight change (replays diverge).

## 2026-12-16: a wide selection of combat content (#238)
- **Quality is a word before an item prototype, derived, not a key or a file.** `fine-longsword` is `longsword` with the
  fine factors (`resources.md`, "Quality"). A `quality` key on the item would be a resource contract change and a
  draw to order; a file per variant would triple 40 files. A kit names the quality it gives, so no draw changes, and a
  tougher tier of a creature family carries better gear. Creature tiers are prototypes of their own.
- **Two slots, `hands` and `legs`,** for gauntlets and greaves, on the four body categories that wear armour.
- **Every new mob is an arena mob** (`ArenaGame.MOBS`); the dive game has no dens yet, so none is wired by depth.
  Radius is the collision circle, not the body size, and the big creatures have believable ones (2026-12-17):
  hill giant 0.85 m, frost giant 1.0, ancient dragon 1.2, fire drake 0.8, cave drake 0.6, cave bear 0.65, troll 0.5,
  ogre 0.55 (the young ogre stays 0.45). The arena's cells are as wide as its biggest mob needs, so its cell side
  is 3.2 m (was 1.2) and every arena game's layout and draws differ from before. Without a grid a big creature
  can't use the openings a player slips through; that is tracked separately, not solved here.
- The `outlaw` faction (bandits) is hostile to the player only, like `goblin`.

## 2026-12-16: combat model v2; the combat math lives in libs/combat (#238, #1478)
Decided with the human after a survey of MMOs, tabletop games and roguelikes (#238, "Combat model v2"):
- **Avoid and absorb are separate.** Evasion makes a strike miss (accuracy against evasion, #1483);
  mitigation shrinks a hit that lands (armour per damage type, #1482).
- **Diminishing returns everywhere, no hard caps.** Every stat, skill and item value enters through one log
  curve, `soft(x, k) = ln(1 + x/k)`, so each point is worth less than the last and nothing reaches 0% or 100%.
  Damage and hp are floats, so armour can bring a hit near zero without reaching it.
- **Three physical damage types**: slashing, piercing, bludgeoning; magic types come later in the same maps.
- **Armour applies to every hit**, thrown ones too.
- **Levels and skills.** `level` is a float: the character level is its floor, the fraction progress to the
  next (#1485). Experience from a kill is split among the living entities in the area hostile to the dead one,
  weighted by level so the highest take the lion's share (escorting a low-level ally doesn't pay). Levels give
  skill points for skills discovered by doing; weapon skills are by weapon type (#1486): a skill is
  discovered by doing and then only rises by spending skill points (`train`, instant since 2026-12-23: a second a
  point was neither real practice, which takes hours, nor free); each acts through one factor
  `1 + ln(1 + level / 9)`, with no new draws in combat.
- **Combat math lives in `libs/combat`**, not `libs/world-model`: the world model holds resources and their
  state, not how they change (#1479 takes the rest of the rules out). `damage`, `throw` and `line-attack`
  moved there with `strike`, so armour can reach thrown hits without a second `damage`. `world-engine`'s and
  `world-db`'s tests run the combat catalogue (a test-scope dependency); combat's own tests no longer depend on
  the engine, which would be a cycle.
- **Weapons (#1481).** A blow is struck with a `Weapon` (`skill`, `damage`, `damageTypes`, `accuracy`,
  `reach`, `strikeTime`): the main-hand item's (`wielding`, derived like `wearing`), else the creature's
  `naturalWeapon` (every species has one), else a default fist. Strength multiplies its damage through `soft`
  (`STRENGTH_K` 4), a held weapon's mass slows the blow through `soft` (`MASS_K` 2); the creature's own `reach` and
  `strikeTime` keys are gone. `wielding` also carries the item's mass, which `strike`'s duration needs and the action
  has no way to look up. Weapon values are drawn around the prototype's when an item or a mob is made (unlogged: replays
  diverge from before). A thrown item's damage is the server's (`THROWN_DAMAGE` × √kg × the strength factor), not a
  param of the intent; `damage` carries the hit's types, which armour reads (#1482).
- **Armour is derived, mitigation deterministic (#1482).** A creature's armour of a type is `naturalProtection` plus
  `wornProtection`, the engine-derived sum of its equipped items' `protection × coverage` (kept in step like `wielding`,
  so `damage` reads the one creature, not its items). Each typed part of a hit is divided by `1 + soft(armour,
  5.82)`; no draw is added, but item and mob generation draw more (a piece's protection, a species' natural armour,
  unlogged), so replays diverge from before.

## 2026-12-09: equipment is drawn from what a creature wears (#512)
A creature stores `wearing`, the prototypes of its equipped items, which the engine keeps in step with its
items, and its derived `appearance` is dressed in them (`docs/resources.md`, "Appearance"). Each item's look
(`appearances.json` `equipment`) is an overlay on an anchor, in the item's own `body`/`accent`/`detail` and
the wearer's `outline` (a dagger is steel on any wearer), plus an optional `recolour` of the wearer's slots:
body armour recolours a humanoid's `primary`/`secondary` and adds a shoulder overlay, as #466 settled. Drawn
now: weapons and buckler in the hands, cap, body armour, cloak. Not drawn: neck, bracelet, ring, boots,
barding (no anchors, or a pixel at tile size). The spectre gained hand anchors, since it can wield.

## 2026-12-08: mobs are classes; the server writes each entity's appearance (#510)
The creatures of the game are Java classes, `Mob` → category → faction → mob (`Goblin extends Humanoid
implements Goblinkin`), not JSON prototypes, so the category (how it is drawn, what it wears) and the faction
are types, not strings to keep in step. The faction level is an interface because a faction spans categories
(goblin and kobold). Every entity is written with a derived `appearance` (`docs/resources.md`, "Appearance"):
a mob class's from the class, every other prototype's from `appearances.json`, so the client can stop owning
colours (#511). #510 proposed that the faction set `primary` and the mob `secondary`; most categories have no
such slots (#508), and each category has one mob so far, so the mob class holds all its colours until a
category has two.

## 2026-12-07: no copy-paste detection in the Java lint
CPD (`pmd:cpd-check`, #545) is off, and its baseline is gone. With identifiers and literals ignored, every
new `Effect` matched another on its boilerplate (records, `name`, `params`, `logTag`, `run`), so a hit asked
for either a baseline entry or a contortion of the class to dodge the token match, neither of which improves
the code. Pasted logic is left to review; the other lint rules stay (`config/lint/README.md`).

## 2026-12-06: creatures carry items as children; slots come from the body category (#520, #512)
A creature carries items the way a stash holds them, as its item children (#512's open question, settled for
items), and wears one by marking it `equipped`; slots belong to its category (`docs/resources.md`,
"Equipment"; the table follows the proposal on #520 as revised there).
- **Category, not prototype.** One table to read, and it is the sprite category, so the sprites check
  compares each prototype's `category` with its appearance's. Slots are added to a category, never to a
  prototype; a prototype may override them if one ever needs to.
- **`equipped` lives on the item**, not a slot map on the entity: an item that leaves its holder can't leave a
  dangling reference, and equipping writes only items. The entity's `slots` is derived, like `stepReach`.
- **Moving an item makes it anew.** Pick-up and drop destroy the item in its old holder and create (or stack)
  it in the new one, through the `create-item`, `stack` and `settle` that stashes already use, so the store,
  the batches and the log needed nothing new. An item's id isn't kept across holders; no rule needs it to be
  yet. Keeping ids would need a reparenting write in `libs/resource-model` and a `moved` log change.
- **Fixed durations, no draws.** Picking up and equipping take a set time and nothing is left to chance, so
  nothing is logged as a draw. Mobs' kits draw a bernoulli and a mass per piece in `spawn-make` (unlogged), after
  the attributes: **a den's draws change order and number** from this change on, so a game made before it
  doesn't replay the same. The arena's rack draws its masses and ids after everything else it draws.
- **Deferred:** crossing areas with items (done in #709: they keep their ids, as the traveller does), encumbrance (#710),
  weapons and armour in combat (#711), and drawing gear on sprites (#512).

## 2026-12-06: only a strike's hit and damage draws are logged (#515)
Players don't need the draws behind level building, spawning or choosing an action, and the log was mostly
them. Only the combat draws stay: `melee-attack`'s `hit` and `damage`'s `damage`, each with its distribution
(root `AGENTS.md`, "Randomness").
- **Dropped:** a generated area's and an arena's first-snapshot `draws` (always `[]` now; `generation` stays);
  `spawn-make`'s pick, the made mob's varied values and its spot; `spawn-wait`'s interval; a behaviour's pick
  (no longer on `action-start` nor on the state's `actionInProgress.draw`, which is gone); a controller's
  reported pick and its plan draws (`reported` keeps `choices` and the infeasible ones' reasons);
  `line-attack`'s scatter and projectile mass; `break`; `bleed`'s threshold, direction, distance and radius;
  `die`'s and `next-stage`'s ageing wait. None of these feeds a damage value.
- **Still true:** every draw comes from the one seeded source in the same order and number, so a game
  replays from its seed; stat variation (`Draws.vary`) still happens, unlogged.
- **Kept the key.** Every entry still has `draws` (empty but on an `effect` of a strike), so the log's shape
  and old rows are unchanged; stored `actionInProgress.draw` is stripped by migration V23.

## 2026-12-02: intelligence services aren't sent overlapping entities unless they ask (#592)
Traces of a 1–3 s advance showed a brawler turn request at ~200 KB median with ~400 entities, nearly all blood,
dried blood, stains and corpses: an area fought in for a while holds hundreds of them within 8 m. Parsing that was
~11 ms of a ~26 ms turn, and an advance decides 30–55 turns one after another. Neither brawler nor microbe reads
an `overlap` entity (pathfinding and contacts skip them), so world leaves them out of the turn request unless the
service's registry entry sets `overlapping: true` (`actions.md`, "Intelligence services").
- **Opt in, not opt out.** A service that wants marks (a scavenger, a tracker) says so; the default is the cheap one.
- **Per service, not per prototype.** A filter by prototype list was simpler to get wrong as prototypes are added;
  `overlap` is the property that already says "takes no room".
- Marks piling up is still a cost to area loads, commits and clients; making them fade or merge is a design
  question for the combat-marks follow-ups.

## 2026-11-29: users make orbiter games; the orbiter stops after 8 game hours (#500, #576)
Direction from the human: the same as dives (#504) for the orbiter. A signed-in user makes an orbiter game
(`POST /games`, profile `orbiter`, a copy of the test area with new ids) and owns it; `orbital` plays every orbiter
and stops at game time 8 hours (a `TurnGate`, `orbital.max-time`); the owner abandons the game.
- **orbital takes the turn feed**, not the test area alone, and throws at the nearest `pillar` in the orbiter's
  area rather than a fixed entity id, so one orbital plays every orbiter game.
- **The seeded test area stops too**, once its game time is past 8 hours; it is then idle and closed like any
  game nobody plays.
- **Profiles with no options share `NoOptionsProfile`** (dive, orbiter).

## 2026-11-30: closed games are archived and their areas deleted (#500, #505)
- **The archiver is a `tasks` step**, after the sweep: each closed game past its grace is archived under its
  row's lock, then its areas are deleted. The game row stays as a tombstone (links and later aggregates still
  resolve), with no children.
- **Archive first, then delete**, so the game says what is happening to it while its areas go, and an archived
  game that still has areas is the work left: a run stopped by its budget (4 minutes, under the CronJob's
  10-minute deadline) or a crash loses nothing, the next run carries on.
- **One area per transaction**: a level's rows (about 4 MB) commit in a moment, and nothing waits on a game's
  hundred levels at once. Each delete adds one to the game's version, as the store does when a child goes, so a
  cached game is read again.
- **The grace depends on who played**: 7 days when a user controls an entity in the game, 1 day when only
  services did (a dive, an orbiter). A game records no kind, and who played is what decides whether anyone
  wants to look back at it. At one closed dive every 2.4 hours the backlog is then about 10 dives, not 70.
- **Deleting is SQL in `libs/world-db` (`GameArchive`)**, not the store's per-resource delete: an area is
  thousands of rows, and every row with its `area_id` goes in one statement. The store's rule that a resource's
  children go with it holds: no row's parent is in another area (the stairs delete an entity and create it
  again).

## 2026-11-29: scheduled jobs run in `tasks`, a k8s CronJob (#500, #578)
Direction from the human: take the scheduled work out of `world`, which is getting big, and run it on a cron
spec instead of a `SmartLifecycle` with a fixed delay in every world pod.
- **`services/tasks` runs each task once and exits** (0, or 1 if any failed). The CronJob (`*/5`,
  `concurrencyPolicy: Forbid`, no retry: the next run is minutes away) is the schedule. The game sweep is its
  first task; the archiver (#505) is its second.
- **It writes the world schema through the same libraries, not hand-written SQL.** The sweep's rules are
  `Game.swept`, its locking is `GameActivity`'s, and its write goes through `ResourceStore` (the version bump);
  SQL would copy all three and drift.
- **The world schema belongs to `libs/world-db`**, which now holds its migrations (`db/world`). `world` runs
  them at startup; `tasks` never migrates, it only reads and writes. This is the one exception to "a service
  never reads another service's tables": both services are users of world-db's schema, not owners of it.
- **Its metrics are log lines.** A run lasts seconds, too short for a Prometheus scrape, so each task logs what
  it changed and failed on; the CronJob's failed runs show in its history. `world.games.swept` is gone.
- **CI deploys a CronJob like a Deployment** (`workload: cronjob` in modules.yaml): its image is pinned the
  same way, and there is no rollout to wait for.
- **`TurnDispatcher` stays in world**: it is woken by every advance that writes a turn and needs seconds, not
  minutes.

## 2026-11-29: users start dive games; the diver stops at its last depth (#500, #504)
Direction from the human: rather than the diver closing its game through an intent (and a "won" status), and
something starting the next dive, a signed-in user starts a dive (`POST /games`, profile `dive`) and owns it,
`diver` plays it as before, and at depth 100 the diver simply stops posting intents. The owner abandons the game
(#572); one nobody abandons idles and is closed by the sweep (#503), then archived (#505).
- **Stopping is the controller's choice, not a rule.** A `TurnGate` in libs/service-controller rests a turn:
  nothing is posted and the entity stays up, so the level stands still (game time passes only when someone
  acts). No new action, no new status, no new automation.
- **A profile is one class** (`GameProfile`: `ArenaProfile`, `DiveProfile`), found by name, so a new kind of
  game adds a class, not a branch.
- **A made game is announced with a reload**, as a crossing announces a level, so the turn feed joins the diver
  to its first turn without a reconnect.

## 2026-11-29: a game has a status, and activity is kept per area (#500, #503)
Direction from the human (#500): games are `open`, `idle` (7 days with nobody acting), `closed` (on purpose,
won, everyone died, or 30 days idle) and `archived` (closed past a grace period, its state deleted), so finished
games stop growing the database.
- **Activity lives on the area's log head, not the game.** `area_log_head.last_intent_at` is written by the
  advance that already holds that row; a game's activity is the latest of its areas'. Writing it to the game
  row would make every advance of a game wait for the others, and the dive game's areas advance at once
  (microbe's mice).
- **Intelligence services don't count as acting.** microbe and brawler play creatures. If their intents counted,
  a level left with only mice in it would keep its game open forever.
- **The game row is the lock between playing and closing.** An advance takes `FOR KEY SHARE` on its game row
  (advances don't wait for each other); a status change takes `FOR UPDATE` and reads the activity again. So an
  intent that saw the game playable commits before it closes, and the sweep never closes a game someone just
  acted in. The lock also makes two sweeps agree.
- **The sweep moves both ways** (`idle` back to `open` too), so the advance never writes the game row. A status
  lags by up to one sweep (5 minutes; the sweep runs in `tasks`, #578).
- **The turn feed lists playable games, then their areas with someone up**, instead of every area. Closed games
  give no turns, and the listing no longer grows with every level made.
- Every game says its `status` (a migration wrote `open` on the old ones), so the feed can filter by equality.

## 2026-11-29: blood is a few splats, varied by id and drawn translucent (#541, #544)
Direction from the human: 3-5 splat sprites, some transparency, small colour shifts between splats, so many
splats in one spot look messy without unique shapes, and those under the top one still show.
- **Few shapes, many looks.** One decal sheet (`splatter`) of 4 splats. A stain's id picks the splat, its size,
  stretch, mirror and a small colour shift; its **`direction`** (now kept on `Stain`, the way `bleed` drew the
  blood flying) turns it, so the splats of a fight fan away from the blows.
- **Overlap shows through an edge and opacity.** Each splat has a darker edge and middle (`outline`), and is
  drawn at its stage's opacity as a whole. Splats over each other build up, and the edges of those under show
  through. Plain alpha, not `multiply`: on the dark floor multiply makes blood black.
- **The stage is data** (`sprites.json` `stains`): a colour per `bloodColor`, and per stage a tint, an edge
  and an opacity. Fresh blood is bright, dried blood darker and browner, a bloodstain faded.
- **Fresh blood lies on old**: stains go under everything, the oldest stage lowest. Blood on a wall lies along
  the wall's face, flattened.

## 2026-11-29: a corpse is drawn from the dead creature's category, in poses of its own (#541, #544)
Direction from the human: 2-3 dead poses per body category, turned by the client, tinted green-grey as they rot,
and 2-3 skeleton poses for creatures with internal skeletons.
- **Remains are states of the creature's category**, `dead` and `bones` (2-3 poses each, `frameMs` 0), drawn
  by the category's own draw script, so a goblin corpse is a goblin lying down in the goblin's colours. Not new
  categories: a new appearance of a category gets its corpse for free. Spectre has none (no body).
- **The stage is data** (`sprites.json` `remains`): which state, a tint every colour is mixed toward, and
  colours over it. A fresh corpse is greyed, a rotten one green-grey; no new art per stage.
- **One bone colour.** A bones frame paints only `bone` and `outline`, and `remains.bones` sets `bone`, so every
  skeleton is bone-coloured whatever the creature's colours. The bones poses come from five body plans
  (`scripts/draw/bones.mjs`), so skeletons share a look.
- **Pose and turn come from the id**, so a corpse keeps them through its stages and on every client. Remains
  are seen from above and turned freely; the poses differ in shape, not angle.
- **Remains are drawn under the living**: the room draws `overlap: true` entities first.

## 2026-11-28: a death leaves a corpse, and corpses and stains age a stage at a time (#541, #542)
Direction from the human: combat leaves marks. Blood dries (about 5 min of game time) and stains
(about 6 h); corpses rot, then end as bones if the creature had any.
- **A stage is a prototype.** `corpse`, `rotten-corpse`, `bones` (class `Corpse`) and `blood`,
  `dried-blood`, `bloodstain` (class `Stain`) are prototypes of two classes, as stairs are, so a
  client draws a stage by its prototype and nothing reads a `stage` key.
- **Ageing is an action and a table.** `age` (an `end` action) triggers `next-stage`, which turns
  the entity into the next prototype and starts the next `age`. The stages and their gaussian
  waits are one data file, `ageing.json`, not keys on every entity. A duration can't draw, so
  the effect that makes a stage draws its wait (as `spawn-wait` does).
- **Dying is its own effect.** `damage` to 0 hp triggers `die`, which leaves the corpse and
  destroys the creature; `destroy` stays the plain removal.
- **A body is a creature's.** `body` (`bones`, `blood`) is on a new `Creature` class (mob, npc,
  player), not on every entity. Mobs made before this have none and leave no corpse; no reseed.
- **The times are for now, scaled to play (the human, on #554):** an action takes about a second,
  so blood dries (100 s) and a corpse rots (200 s) in about the time it takes to clear a level, and
  blood stains (350 s) and a corpse turns to bones (600 s) over a few levels. Each has a 10% sd,
  truncated to half to one and a half times its mean. Revisit once the length of a game is known.

## 2026-11-28: a projectile lands at once, and its damage is the thrower's (#533)
A `throw` created a pebble entity that `fly`s for distance / speed of game time, then hit and broke.
The damage was set off by the pebble's own action, so its source was the pebble: a hit by a user's
entity didn't count as theirs (the levels of #261), and a pebble mid-flight was an entity every
client, controller and advance had to account for.
- **Instant.** `line-attack` casts the line, then at once triggers `damage` on what it met and
  `break` where it stopped. There is no projectile entity and no `fly` action (gone from the
  catalogue and the `pebble` prototype). A flight of a few tenths of a second was never a game
  decision: nothing could act in it.
- **The thrower's damage.** The chain runs inside the throw's start, so the source of `damage` is
  the thrower.
- **The projectile still lands and may break.** `break` takes the landing point and the drawn
  `mass` (no `radius` draw any more: nothing has the projectile's shape) and settles `item` or
  `debris` there. A throw from against what it aims into lands at the thrower.
- **The wire format of `throw` is kept.** `projectile.speed` is now for a client to animate the
  flight from the `line-attack` entry (`from` → `result.point`).
- **Reseed the test game** (V21, as V20): only orbital throws, so a pebble left mid-`fly` can only
  be there.

## 2026-11-28: every message has a category, a type and a level 0–11; game entries are tagged by their rule (#261, #262)
- **What.** A message shown to a player has a `category` (`game`, `client`,
  `server`, `ooc`), a `type` (what it is about: `damage`, `intent`,
  `rest-error`…) and a `level`, an integer 0–11. Every area log entry is
  `game`, with the type and level its rule declares (`Action.logTag`,
  `Effect.logTag`, `docs/log.md`, "Messages"). The web client shows a tab
  per category, hides what is under a per-category minimum level (default
  5), and colours rows by type. Client messages are the client's; server
  system messages and chat come later.
- **Why.** The human's design (2026-11-28), replacing the epic's dotted
  categories and four urgencies: twelve levels leave room to order
  messages finely without new names, and a type separate from the level
  lets a player colour "damage" one way whatever its level. A rule tags its
  own entries, so a new action is still one class.
- **The level can depend on the area.** Damage is 5 between creatures no
  user plays and 7 when a user's entity is the target or the source (the
  entity whose action set the chain off). That is decided from the area
  when the entry is written, not from who reads it, so the log stays the
  same for every reader. A thrown pebble's damage counts the pebble as the
  source, not the thrower: a known gap until effects carry their origin.
- **Stored in the body, not as columns.** Filtering happens in the client
  for now. A server-side `minLevel` filter would add columns.
- **Old entries** read as `game`/`event`/2.

## 2026-11-27: a sprite is painted from an appearance, by the category's named slots (#507)
- **What.** Each category in `sprites.json` names its paint slots (`slots`:
  what each paints, and whether it fills a large area). A prototype's
  default look is an `appearance`, `{category, colours, overlays}` with a
  colour for every slot, in `appearances` (was `variants`, whose `palette`
  had the fixed `body`, `accent`, `detail`, `outline`). The client sets one
  `--sprite-<slot>` variable per colour. `humanoid` has its own slots
  (`skin`, `hair`, `eyes`, `primary`, `secondary`, `limbs`, `outline`); the
  other categories keep the generic four.
- **Why.** Phase 2 of making sprites parameterised. Four slots can't hold
  skin and clothes apart (a humanoid's arms and legs were its tunic), so
  armour as recoloured `primary`/`secondary` and per-entity colours have
  nowhere to go. The appearance is the shape the game will give each entity
  (phase 3), varied from its prototype's by recorded draws.
- **How.** `npm test` checks that a frame paints only with its category's
  slots, an overlay only with those of the categories it is hung on, and
  that every appearance and sample colours every slot. `large` replaces the
  check on the sample `body` alone: wings in `detail` (bat, dragon, demon)
  are checked too. A category renames its generic slots when it needs to.

## 2026-11-27: listings count a game's or an area's children; `child=` finds a holder (#499)
- **What.** In a paged listing (`?type=` and `/{id}/children`), a game or an
  area has `childCounts` (per `resourceKind`) in place of `children`; a `GET`
  by id still lists them. `?child=<id>` lists the resource holding `<id>`.
  `resources` gets a `(parent_id, type, created_at, id)` index (replacing
  `(parent_id, type)`), `fillfactor = 85` and a 2% autovacuum threshold.
- **Why.** With 1,894 areas of about 1,430 children each, a page of 50 areas
  was 1.6 MB of cell ids, and the game page, the area list and the turn feed
  each took seconds: the ids were sorted from scattered heap pages, and a
  vacuum every ~540k dead rows left the visibility map stale. The web client
  used an area's `children` only for a count (which said "entities" but
  counted cells too) and to find the area holding an entity.
- **How.** Entities, cells and items keep `children` in listings: the area
  view loads an entity's items through them. The index was built by hand in
  production (`CONCURRENTLY`, 28 s) before the migration, which is
  `IF NOT EXISTS`, so a world pod's startup doesn't build it. The
  migration can't use `CONCURRENTLY`: Flyway holds its lock in an open
  transaction, which a concurrent build waits on forever.
- **Postgres.** `shared_buffers` 768MB (was the default 128MB) under a 3Gi
  limit (was 1Gi, which the pod sat at), `effective_cache_size` 2GB, and a
  memory `/dev/shm` for parallel queries (`k8s-resources/platform/postgres.yaml`).

## 2026-11-27: a client draws its entity's reach and vision from the entity (#517, #521)
- **What.** Every entity with a `speed` is written with `stepReach` (metres:
  `speed` × `Entity.MAX_STEP_DURATION`, the longest `step`), and creatures
  have a `vision` (metres, 10 for now) from their prototype. The arena's
  spectator can `step`.
- **Why.** The web client is getting controls for the entity a player
  controls (#521): a reach circle to click a step inside, and a camera framed
  to what the entity sees. The human chose keys on the entity over constants
  in the client, so the client never copies a rule.
- **How.** `stepReach` is derived: a getter written with the entity, and a
  `@JsonSetter` that drops it on read (as an area's old `width`), so the
  stored copy is never a source. `vision` is a stored key, copied from the
  prototype; read since by the turn request's line of sight (#1551), and it isn't
  varied yet because nothing depends on it.

## 2026-11-27: an arena is watched by its maker, a spectating player (#455, #449, #517)
- **What.** `POST /api/world/games` makes a game from a profile; the first,
  `arena`, is a walled room with dens that spawn mobs for `brawler`. The user
  who makes it joins as a `spectator`, a `player` with `step` and `wait` (only
  `wait` until #517) who doesn't fight, and the
  game's faction map makes the chosen factions hostile to each other and not
  to `player`.
- **Why.** An area with no player, npc or arrival in it doesn't advance
  (`actions.md`, "Turns"), so an arena of only mobs would stand still. The
  human chose a spectating player over an idle npc or a change to the
  occupancy rule: time in the arena moves when its watcher waits, as it will
  when they play.
- **How.** The profile's options are checked by `ArenaGame.Options`, and
  `GET /api/world/games/profiles` gives a client the mobs and limits. A scripted
  room, not a generated level (the human: a big regular polygon), so dens
  are placed on open floor without a search.

## 2026-11-27: whom a creature attacks is a faction map per game, plus its foes (#454, #449)
- **What.** A game's `factions` maps each faction to the sides it attacks on
  sight (`hostileTo`, factions or `player`); a faction not listed is
  neutral. A game with none plays by `factions.json`. Every creature also
  attacks its `foes`, the entities that attacked it, which `melee-attack`
  records on the target. world sends the game's relations in each
  intelligence turn.
- **Why.** The human: "any other faction" is too blunt. Most factions
  attack only players (goblins), some others too (demons attack angels),
  and the neutral ones attack only after being attacked. An arena needs
  other relations than a dive (its factions fight each other and leave the
  spectator alone), so the map is per game.
- **How.** The relations guide controllers; the rules don't refuse a strike
  at a creature one isn't hostile to, as a player may hit anyone. `foes` is
  on the entity because intelligence services keep no state. It isn't
  pruned yet: a foe that died stays listed and is simply not in range.

## 2026-11-27: sprites carry anchors; effect icons are the client's, by effect kind (#466)
- **What.** Each frame of a category may name points (`anchors` in
  `sprites.json`: `impact`, `head`, `hand.main`, ...). An overlay may hang on
  an anchor and follows the pose. Category frames draw no effect art: the
  client draws the icon of the effect's kind (`effects.svg`: `physical`,
  `magic`; `effects.types` maps a `loggedEffect.type` to a kind, default
  `physical`) at the `impact` anchor of whatever the effect acts upon, in
  the kind's colours. The client's acted-upon set became a map of id to
  effect type.
- **Why.** Phase 1 of making sprites parameterised: weapons, headgear and
  armour will hang on anchors (an overlay drawn at one fixed place forced
  every category to keep its head and hips still), and hit stars drawn in
  the creature's own accent vanished on some palettes (the insect's) and
  could not say magic or physical. Effects get a kind of their own in the
  rules later; until then the sprite manifest maps types to kinds.

## 2026-11-27: sprite size is capped per frame, not per sheet (#465)
- **What.** `content/sprites`' check caps each sprite frame and overlay
  symbol at 2 KB and each pattern tile at 12 KB. It no longer caps a category
  sheet at 12 KB.
- **Why.** The sheet cap had no stated reason and measured the wrong thing:
  repeated slot strings (`var(--sprite-outline, #231d17)`) that gzip removes
  (an 11.5 KB sheet ships as about 1.4 KB). The animated sheets all sat
  within 1 KB of it, so a creature with more limbs or wings went over it by
  its body plan, not by fussy detail. Drawing for the cap
  (`arachnid`) cost more effort than drawing the creature. Readability at
  16 px is checked by eye on the sheet view's silhouette line-up; the byte
  cap only stops pasted-in, tool-exported art. 2 KB is about twice a frame
  today.

## 2026-11-26: the fighting rules are a lib of their own, `libs/combat`, added to the catalogue (#451, #449)
- **What.** `strike` and its `melee-attack` effect live in `libs/combat`,
  pure Java on `libs/world-model`. `Combat.standard()` is `Catalogue.standard()`
  plus them, through `Catalogue.with`, which adds types and refuses a name
  already there. `services/world` runs `Combat.standard()`. world-model
  doesn't depend on combat. It holds only the keys the rules read (the
  attributes, `reach`, `strikeTime`), because an entity's JSON is read
  strictly.
- **Why.** Combat will grow: armour, evasion, weapons, and uses for dexterity
  and intelligence (#449, "Later"). Kept apart, it has its own tests and its
  own reviewers, and world-model stays the shapes and the core rules. The
  catalogue already finds rules by name, so a lib can add some without an
  `if` anywhere (root `AGENTS.md`, "Rules are objects").
- **The first rules.** Reach is measured edge to edge and defaults to the
  striker's radius. The hit is a gaussian around the striker's level, sd 1.0,
  against the target's level. Damage is a gaussian around strength, sd 10%,
  at least 0, through `damage`, so a kill is #450's death rule. The human set
  these. The strike takes a fixed time (`strikeTime`, 1 s) until dexterity
  means something.
- **Rejected.** Putting the rules in world-model: it grows with every combat
  feature. A plug-in found by `ServiceLoader`: the wiring stays explicit in
  one call, as `Catalogue.standard()` is.

## 2026-11-26: stairs name the area they lead to; `depart` always logs it (#235)
- **What.** Stairs carry `toArea`, the area holding their pair, beside `to`;
  both are set when the level beyond is made, or neither (`resources.md`,
  "Stairs"). `depart`'s result always names `toStairs` and `toArea`, with
  `made` for a first visit. Stored linked stairs got `toArea` from their pair's
  area (world `V17`).
- **Why.** A resource has no parent key, so finding the level beyond meant
  listing every area of the game: the web client did it for the stairs panel
  and, up to 15 times, to follow an entity down the stairs, slower with every
  level. Now the panel reads one area by id, a follower reads the `depart`
  entry of the area's log, and `Crossing` no longer looks up the pair's area.

## 2026-11-26: one area per subscriptions socket, hashed on `?area=`; drain with 1012 (#379, #380, #342)
- **What.** A subscriptions socket names its area in the connect URL
  (`?area=area:…`, unencoded) and may subscribe only to that area. Envoy hashes
  on it (`BackendTrafficPolicy`, `ConsistentHash` on `QueryParams`, on its own
  HTTPRoute `scarcity-subscriptions`), so all the sockets of an area land on one
  pod. The turn feed (npc services such as `diver`) uses a socket with no area,
  which goes to a random pod. On shutdown a pod fails readiness, waits 5 s, then
  closes its sockets with `1012` spread over 15 s. Clients reconnect with a
  jittered back-off and resume by comparing the checksum; there is no replay.
- **Why.** Since #378 any number of pods is correct. Routing an area to one
  pod means one version map, one `LISTEN` and one world read per area instead
  of one per pod. The k8s agent checked the cluster: Envoy Gateway 1.9.3 hashes
  on query params with Maglev (about 1/N of keys move per pod change). It never
  moves or closes an upgraded stream when an endpoint leaves, so the pod must
  close its own sockets.
- **Rejected.** A lookup endpoint returning a pod-addressed URL, which needs a
  StatefulSet with per-pod routes; more moving parts for a problem the design
  already tolerates. A redirect frame from any pod to the owner, which needs
  per-pod addressing too. Hashing the turn feed on its principal: one socket
  per npc service gains nothing from routing.
- **Not now.** Hashing world's intents on the area (#445): world keeps no area
  in memory, most callers reach it in-cluster past the Gateway, and the area is
  in the body.

## 2026-11-26: no startup queue sweep (#342, discussion #429)
`world` no longer walks every area at startup (`QueueSweep`, #158, #373). It was a backfill for
areas stored without a queue or whose turn was never dispatched; the turn outbox is now a durable
table written in every advance's commit and the old areas were repaired. With 853 areas it took
~3 minutes per pod, close to the startup probe, made the two-replica rollout exceed the deploy
job's timeout and contended for area locks with live play. The seed already writes its areas'
queues (`TestArea.area`, `DiveGame.area`); the startup runner calls `Seeder.seedAreas()` and
refreshes the queue of only the areas it created, which offers their first turn. Level
generation on a crossing commits through `warmUp`, which writes the queue and offers the turn, so
nothing else relied on the sweep.

## 2026-11-20: an action is interrupted when it is acted upon or its mover touches something (#133, #57, #237)
Three stories: two movers whose paths cross are both stopped when their edges
touch; an entity that is acted upon while moving is stopped where the action
happens; an entity that appears in a mover's way stops the mover when it
reaches the edge. Before this, `step` was checked against obstacles only at
event times (#188): a mover stopped at the right place but at the time of the
next event, and two movers crossing between events never met.
- **One primitive: interrupt.** The engine ends an action in progress at the
  current game time, with a cause. A channel ends where it has got to (it is
  moved on to that time first, as before). An `end` action never applies its
  effect (as `actions.md` already says of a cancelled one). A `start` action
  is committed and its recovery is not interrupted: being acted upon during
  recovery is logged on the effect's entry (`actedUpon`, with `interrupted:
  false`) and changes nothing else. The same goes for any other action once
  it has applied its effect and only has recovery left. Destroying a resource keeps its own
  `action-cancelled` entry, since the resource is gone.
- **Every effect interrupts.** An effect that acts upon a resource, naming it
  as a target or changing it, interrupts that resource's action in progress (unless it is in recovery,
  above), whatever the effect does and even when it changes nothing (a `damage` that
  rolls 0.0). Not interrupted: the resource whose own action set the effect
  off (a thrower isn't stopped by its own `line-attack`), and a resource the
  effect creates. An effect that starts an action on a busy resource
  interrupts the current one first, then starts the new one. That settles
  #133's two cases, and with it #57. Notifications to the player ("you hear a
  distant trumpet") and choosing to ignore an interruption are not part of
  this; they come later and will need their own rule.
- **Contacts are events.** Movers go in straight lines at constant speed, and
  that only changes at an event, so the time at which a moving circle first
  touches another circle (moving or not) or the area's boundary is computed
  exactly: a quadratic in the relative position and velocity, with the sum of
  the radii as the distance. After every event the engine recomputes the
  earliest contact of each channel that is moving, and the earliest one
  before the channel's own end becomes a `contact` event at that time. It
  stops the movers involved, each with an `action-interrupted` entry caused by
  the `contact` entry. So nothing is cast "part by part" at other events any
  more; the cast is for the first contact only.
- **Who blocks.** Every entity with a `radius` that doesn't `overlap` blocks;
  `overlap` entities (stairs, rubble, a pebble) never do. **Both movers stop**,
  each at its own position at the time of contact, edges touching.
- **A step into contact doesn't start.** A `step` whose first instant is
  already touching an obstacle it moves toward is invalid, so a controller
  can't loop on zero-length steps. A step already running when an obstacle
  arrives at its edge is stopped there.
- **Order.** A `contact` event is ordered by its time, then by the smaller id
  of the pair, like the other events. Several contacts at one time run one
  after another, and each recomputes the forecast, so an entity stopped by
  the first is a stationary obstacle for the next. An interrupted controlled
  entity is idle from the interruption (`since`), so it takes its place in the
  turn queue by that time.
- **Cost and exactness.** Contact times are floats. Entities touching are
  separated by at most a small tolerance (`Contacts.TOUCH`, 1e-9 of distance),
  so rounding never lets a stopped mover count as overlapping. Edges within
  it, or overlapping, are touching: a mover closing on them has its contact
  at once, one moving apart has none. A contact within it of the channel's end
  is not early: the channel reaches its end. A mover that `overlap`s touches
  only the boundary. The forecast is
  pairwise; an index of the area's moving entities is needed once an area has
  many (#59).
- Not decided: pushing and knockback (a push is an effect, so it interrupts;
  what it does to the position is for #238), a mover that can ignore
  interruptions, and `fly` as a channel.

## 2026-11-23: an entity's shape is a circle or a convex polygon, walls are fixed entities, and areas have no size (#234)
- **Walls only.** An area is open floor, enclosed by walls. Space is open
  unless a wall covers it; there are no floor entities. Collision is a
  circle against the shapes of the obstacles, and nothing tests "inside".
  - **Alternative considered:** solid by default, with floor polygons
    generation carves out. It makes digging safe without care (a sliver
    between misaligned old and new cells is rock), and the floor cells are a
    ready navigation mesh. But it doubles the entities, and every movement
    must also test that the mover stays inside the union of the floor. Walls
    only keeps one rule (don't touch an obstacle), and digging seals itself
    because walls may overlap (below).
- **Every physical entity has a shape**: a `radius` (a circle) or a
  `polygon` (convex), exactly one. In Java it is `Entity.shape()`, a sealed
  `Shape` (`Circle`, `Polygon`), and each shape answers the geometry the
  rules ask: when a moving circle first touches it, whether a circle
  overlaps it, and its bounding box. `Contacts` and `RayCast` ask every
  obstacle's shape and never test what kind of thing or shape it is, so a
  door or a boulder with a polygon needs no new rule.
  - **A wall is a `fixed` entity** from a prototype (`stone-wall`) with a
    `polygon`. What makes it an obstacle is `overlap: false`, the same as a
    pillar; there is nothing about walls in the rules.
  - **The JSON stays flat**: `radius` or `polygon` is a key of its own, and
    `shape()` is derived from them, so no existing entity changes on the
    wire.
  - **Only circles move**, for now: a `step` by an entity with a polygon is
    invalid. A moving polygon can be decided when the first door needs one.
  - **Alternative considered:** a new `entityKind` `wall` with a class of
    its own and no `mass` (this entry's first version, 2026-11-21), so code
    that reads `radius` never meets a polygon by accident. Asking the shape
    removes that risk, and a kind of its own put walls in every rule that
    finds obstacles.
  - **Not yet: a flag for what blocks lines.** `overlap: false` blocks both
    steps and lines. A grate (stops movers, not arrows) or smoke (stops
    sight, not movers) will need them apart; the flag comes with the first
    one.
- **Vertices are absolute** area coordinates, so neighbouring walls made from
  one tessellation share vertices exactly in floats. `position` is the
  polygon's centroid, written by the server, for selection and the inspector
  only.
- **Walls may overlap one another; they must leave no gap.** An area is
  enclosed: generation and seeds guarantee it, the engine doesn't check. A
  dig's new walls keep their overlap with old walls rather than being
  clipped, which is what seals them.
- **No `width` or `height`.** The walls bound the area. A client fits and
  limits panning to the bounding box of what it has loaded. The area's
  rectangle leaves `Contacts`, `RayCast`, `LineAttack` and `step`'s checks:
  every contact is with an entity now, and every line ends at one.
  Existing areas are migrated to four walls along their old edges, outside
  the old rectangle, so the open space stays the same.
- **The tessellation isn't stored** (#234, 2026-11-20). Its name,
  parameters and draws are in the log of the area it made.
- **Resource generation is random when possible** (2026-11-24). A resource
  made from a prototype (a thrown pebble, a level's mouse) gets its physical
  values (size, mass, speed) drawn around the prototype's, not copied, for
  variety, and every value is a logged draw like any other. The default is
  `Draws.vary`: a normal with sd 5% of the value, truncated to stay positive
  (and below twice the value, so the logged record is finite JSON). The
  hand-made test room's mice stay at the prototype's values so seeds and
  goldens are stable.


## 2026-11-24: a generated wall is one cell, never more (#234)
A tessellation's walls are one `stone-wall` per solid cell that touches an
open cell, each the cell's own polygon. Rock that touches no open cell has
no wall.
- **Why:** a wall the player sees gives away its shape. A long merged wall
  says the rock goes on that far, and so where the area doesn't; cell-sized
  walls say nothing beyond the cell. This matters more with fog of war.
- **Cost:** about six times the walls (80 to 217 on a 24 × 18 m level, up to
  71 KB of JSON, made in one batch that subscribers reload). Pathfinding
  drops the waypoints where walls meet along a straight run, which kept
  planning under 0.1 s.
- **Alternative considered:** merging solid cells into maximal convex
  pieces (#310's rectangles). Fewer entities, but it leaks the layout.

## 2026-11-24: a step goes at most speed × 5 s, and 1 m/s is the usual speed
- A `step` longer than the mover's **reach**, `speed` × `Step.MAX_DURATION`
  (5 s), is invalid. A fast entity picks points further away in one move;
  a slow one has to stop and choose again sooner, which gives the others
  their turns. 5 s keeps a step at room scale for a walker, and a step is
  still interrupted on contact.
- **1 m/s** is the usual speed of an entity that walks: the diver and the
  orbiter are seeded at it (from 0.5). The mouse stays at 0.5 m/s. A
  pebble flies; it doesn't step.
- Entities already stored keep their speed; only new seeds and new dive
  games get the new one.


## 2026-11-24: items are resources, and an item on the floor is always in a stash (#81)
- **Items are resources** (`item:<uuid>`), children of the entity that holds
  them: a stash, for now; later a character's inventory. Each has its own
  version, as the contract has said since 2026-11-09 (`game ⊃ area ⊃ entity
  ⊃ item`).
  - **Alternative considered:** a stash's items inline on the stash entity,
    as plain values. Far smaller, but an item that is carried, named or
    enchanted needs an identity, and moving them out later is a migration.
- **Always in a stash.** A lone item is a stash of one; a stash is destroyed
  with its last item. One rule for everything on the floor, and no item is a
  child of an area. Stash radius 0.5 m (it was 0.3 in the first proposal).
- **Like items combine**, so debris stays bounded without decay. Each item
  prototype has a `measure`: `count` (pebbles: a whole `count`, and the total
  `mass`) or `mass` (rubble: only a `mass`). Alike means the same prototype.
- **A landing pebble breaks** with its `p` into rubble of its own mass, or
  stays a pebble; either way it settles as an item. Nothing in the test area
  decays any more. Rubble is no longer an entity.
- **Settling** is decided once, when an item comes to rest: join the nearest
  stash within the radius, else start one. Stashes don't move or merge.
- **Start clean** (as on 2026-11-14 and 2026-11-23): the deployed test area
  holds pebble and rubble entities, some decaying with params that no longer
  parse, so a migration empties it and the seed runs again.

## 2026-11-24: physical values are derived; walls have a per-level material; a game maps materials to patterns from its seed
- **A materials catalogue** in `libs/world-model` (`materials.json`, read by
  `Materials`): 14 wall materials, each a `name`, a real `density` (grams per
  cubic metre, so a mass needs no conversion: granite 2 700 000, oak 750 000,
  steel 7 850 000), a `weight` for the level draw, and the wall `patterns` a
  game may draw it with. Data, not code: nothing compares a material's name.
  - **Alternative considered:** depth decides the material. Left to #312
    with the other choices by depth; the weights favour stone for now.
- **Walls are made of a material.** The prototype is `wall` (it was
  `stone-wall`, whose `material: "stone"` and 5000 kg no longer describe
  anything): it has no material and no mass, and `Material.wall(polygon)`
  makes one, named "granite wall", weighing density × area × 3 m. Every
  level draws its material once (`level.material`, a categorical by weight,
  logged in its generation snapshot); the hand-built test room is granite.
  Renaming the prototype is safe on the wire: no client reads `stone-wall`
  (the web client draws a polygon by its `material`), and the stored walls
  go with the clean start below.
- **Derived, not written.** A prototype with a `material`, a shape and no
  `mass` weighs that column of it, 3 m tall: the pillar is granite, πr² × 3 m
  (6 362 kg; the 6 360 kg it had was this, rounded). The stairs' masses are
  varied (`Draws.vary`, `stairs.up.mass`, `stairs.down.mass`) around their
  prototypes' 1000 kg, like the mouse's.
  - **Left as data:** the stairs' 1000 kg (a flight of steps has no volume
    we know without making up a fill fraction), creatures' masses (the
    mouse's 20 g, the diver's and orbiter's 70 kg: biology, not geometry),
    the pebble's 30 g (varied when thrown), items (made from what landed,
    so their mass is already derived), and geometry (radii, wall thickness,
    room and level sizes, clearances).
- **A game draws a material → pattern map** (`materialPatterns` on the game)
  when it is made: one of each material's candidate patterns, a uniform
  index per material (`game.pattern.<material>`; none for a material with
  one candidate), so every area of a game made of granite looks alike and
  two games may differ.
- **A generated game has a seed** (`seed: {value, build}` on the game,
  review on #338): the map is drawn from `value` alone, so the game can be
  replayed, and `build` is the git sha of the server that made it, so a seed
  from an older build can be told and its players warned that remaking it
  may differ (the world logs a warning at start for such a game). The draws
  themselves go to the debug log only, not to an area's snapshot: the seed
  replays them. The sha comes from the `GIT_SHA` build arg CI already passes
  to every image, set as `WORLD_BUILD_SHA` in services/world's image
  (`world.build.sha`; `unknown` in a local build).
  - **Alternatives considered:** the git-commit-id Maven plugin or Spring
    Boot's build-info (the Docker context has no `.git`, so they'd need it
    passed in anyway), and logging the draws in depth 0's snapshot (first
    proposal; a game's draws don't belong to one of its areas).
- **A stored map that no longer fits is remade, not an error**: a material
  gone from the catalogue, or a pattern it no longer allows, makes `Game`
  draw the map again from its seed (each material's first pattern without
  one) when it is read, and it is written so the next time the game is.
- The test game is built by
  hand and draws nothing: its map is each material's first pattern, which
  is also `content/sprites`' fallback `materials`. The world model can't
  read `content/sprites`, so the candidates live in the catalogue, and the
  sprites test checks that each names a pattern that exists.
- **Start clean** (`V14__start_clean`), as on 2026-11-23: the stored walls
  are `stone-wall`s and the games have no map or seed.

## 2026-11-25: an area keeps its cells; walls name their cell; paths are planned over floor cells (#349, #350)
An area stores the cells it was generated from as `cell` resources:
`floor`, `wall` or `rock`, each with its neighbours, and with `clearance`
and `width` for planning (`resources.md`, "Cells"). A `wall` entity names
its cell and takes its shape from it. This reverses part of 2026-11-23,
which didn't store the tessellation and turned down floor cells as a
navigation mesh.
- **Why:** walls will change. Digging, doors and the Abyss (walls that
  appear and vanish) change a cell's kind. Cave-ins and explosions split
  cells. With the cells stored, each of these is a change to a few cells
  that paths, clients and the log already follow. Without them, every
  change would have to be fitted into walls that don't know their
  neighbours.
- **Why not plan from the walls' shapes:** the visibility graph over wall
  corners (#237) grows as corners² × entities, rebuilt every turn. It ran
  the diver out of memory on a 205-wall level (#346), and caching it means
  invalidating it on every change above.
- **Kept from 2026-11-23:** collision is one rule, a circle against the
  obstacles' shapes. Cells are for structure and planning, and no rule
  tests whether a mover is inside the floor. The objection then, that every
  movement must test it stays in the floor, doesn't apply.
- **Kept from 2026-11-24:** one wall per cell, never bigger.
- **One source of truth.** The cell holds the outline and the adjacency;
  the wall entity holds what the wall is (name, material, mass, later hp).
  A wall has no `polygon` of its own, so the two can't disagree, which is
  the kind of bug #345 was: the planner and the rules saw different walls.
- **A tiling with no T-junctions**, so a split stays local: the cut's ends
  go into the neighbours' polygons as vertices on their edges. In memory
  each edge knows its twin.
- **Planning:** a straight leg first (most mobs chase a player they can
  see), else A* over floor cells, with a budget on the search, then
  string-pulling through the edges crossed. So movement stays in floats and
  only the search uses cells. A mover fits through an edge by `clearance`
  and `width`, not by the edge's length, which would stop a wide mover in
  any open room tiled with small cells.
- **Alternatives considered:**
  - A grid laid over the area for A*: a narrow passage can lose every grid
    point, and a pinch point can gain points on both sides and look open.
  - Keeping the visibility graph and caching it per area: stale on every
    change to a wall.
  - One resource holding all of an area's cells: every change would
    publish all of them. One resource per cell publishes only what changed,
    and uses the versions, log and subscriptions that already exist.
- **Cost:** an area has about three times the resources (a 30 × 22 level
  of 0.8 m squares is 660 cells besides its walls), and `rock` cells show
  the floor plan behind the walls until fog of war filters them.
- **Start clean**, as on 2026-11-23 and 2026-11-24: stored walls have
  polygons and no cells, so a migration empties the games and the seed runs
  again (#353).

## 2026-11-25: a stash's radius is that of a pile of its items' mass

Supersedes the `0.1 × log10(grams)` stash radius (#336), which made a stash
of under 100 kg a metre across and a 1 kg one 60 cm.
- **A stash is a hemispherical pile** of its items' total mass at a bulk
  density of 1.6 t/m³ (`Stash.PILE_DENSITY`: rock at about 2.7 t/m³ packed
  to about 60%): `radius = cbrt(3 × mass / (2π × density))`, still clamped
  to [0.1, 1.0] m. 10 kg is 0.144 m, 100 kg 0.310 m, 1 t 0.668 m; up to
  about 3.35 kg is the 0.1 m floor, from about 3.35 t the 1.0 m cap.
- Physical, like #338's derived values, and it grows as the cube root of
  mass: eight times the mass, twice the radius.
- **One density for every pile**, not the items' own: items have no
  material yet. When they do, the volume can be the sum of each item's
  mass over its material's density, packed.
- Stored stashes keep their old radius until an item next joins, leaves or
  stacks onto them; no migration.

## 2026-11-25: items combine by mass, by count, or not at all

An item's `measure` now has three values, from its prototype:
- **`mass`** (rubble, dirt, guts, water): combine by adding grams.
- **`count`** (pebbles, arrows, consumables): combine by adding the count,
  and the grams.
- **`unique`** (weapons, armour, trophies): never combine; no `count`. Two
  short swords are two items. A stash may hold any number of them.
- **Anything of its own makes an item `unique`**: when items get stats,
  notes or enhancements of their own, an item that has any is `unique`
  whatever its prototype says, split off its stack and never rejoining it.
  No item has such keys yet, so this is the rule they will follow.
- **Alternatives considered:** a separate `stacks: bool` beside `measure`
  (a `mass` item that doesn't stack makes no sense, and a non-stacking
  `count` item is just one item, so one key covers it); comparing every key
  to decide likeness (fragile as keys are added; `unique` says it once).

## 2026-11-26: Postgres runs with jit=off (#400)
The resource store's SELECT (a correlated `children` subquery per row) on a
dive level of ~750 cells has a planner cost above the default
`jit_above_cost` of 100000, so every call JIT-compiled: a page of 200 cells
took 195 ms with JIT (168 ms of it inlining, optimisation and emission) and
6.7 ms without; loading a level's cells 203 ms against 7.7 ms. A dive level's
warm-up (~290 mouse turns) spent most of its ~450 ms per turn on that.
- **JIT is off for the whole server** (`args: ["-c", "jit=off"]` in
  `k8s-resources/platform/postgres.yaml`), not tuned by threshold: our
  queries are short and OLTP-like, so compiling never pays back.

## 2026-11-26: intelligence services get their turns by POST (#372)

Mobs are played by **intelligence services** (`microbe`, and more to come, one per kind of
intelligence): world POSTs each turn to the service with the entity's surroundings, and the
response is the intent. npc services that simulate players (`orbital`, `diver`) keep the
WebSocket turn feed and the intents API. The contract is in `actions.md`, "Intelligence
services".
- **Why:** a mouse's turn cost three hops and a full re-read of its area (~750 cells) every
  time, about 0.45 s, so a level's 500 s warm-up took two minutes. With the context in the
  request, the service decides without reading anything, holds no socket or state, and can run
  as N replicas behind a Service (#342). It also lets world call the service from inside one
  advance (a warm-up as one advance, next).
- **The context is what's in range:** the cells within `range` of the entity, the entities
  within it, and the walls of those cells. `range` is per service in world's registry for now.
  Items aren't sent: no mob holds any yet.
- **No timeout, no default:** a failing service is retried with backoff forever, and its areas
  pause. A game whose mice stop thinking should stop, not have world invent their moves. #151
  (a turn timeout) now covers players and npc services only.
- **The outbox for turns not decided in an advance:** a turn is a row written in the advance's
  transaction, dispatched after commit with `FOR UPDATE SKIP LOCKED`, so a crash or a second
  world pod neither loses nor doubles a turn. Turns are normally decided inside the advance
  (next entry); the outbox is where one goes when that can't happen.
- **world is a service principal** (`sub=world`, #374) only to call intelligence services; it
  posts no intents of its own, and applies the answers as the entity's controller.
- **Alternatives considered:** keeping the turn feed and sending the context in the `turn`
  frame (still a socket per service, still a hop through subscriptions, and no way to call it
  inside an advance); sending the whole area (~500 kB per mouse turn on a dive level).

## 2026-11-26: an advance decides mobs' turns inside it

An advance now runs to the next turn of a player or an npc service. Every mob turn on the way is
asked of its intelligence service inside the advance, and started like an intent
(`actions.md`, "Game time"). A level's warm-up is then one advance in the crossing's transaction.
- **Why:** a player only needs the game state at their own turn. Committing, publishing and
  dispatching once per mob turn made a dive level's warm-up 290 transactions and about two minutes,
  and spectators watched the mouse move in real time before the diver arrived. One advance
  per player turn is one transaction, one log chain and one change batch. The client replays the
  mobs' moves from the log at its own pace.
- **Not specific to warm-up:** the rule is the same for every advance; a warm-up is an advance
  that ends at game time.
- **The area lock is held while a service thinks.** That reverses "no area lock is held while a
  service thinks" from the entry above. Nobody else could act in the area meanwhile anyway: it
  isn't their turn. Reads are not blocked. A wall-clock budget per advance (`advance-budget`, 10 s)
  bounds it. Past it, the advance commits and the outbox goes on.
- **Failures fall back to the outbox:** a service that fails (or failed within the last
  `timeout`) ends the advance at its turn, and the dispatcher retries with backoff as before. An
  answer the start rules reject ends it too, logged as blocked.
- **The engine stays pure:** it takes a `Decider` (`libs/world-engine`); world's makes the HTTP call.
- **Alternatives considered:** a warm-up-only loop in `Crossing` (the same latency remains on every
  ordinary turn of a level with mobs); batching several mobs per request (later, if a level has
  many mobs; one call per turn keeps each decision on the state it sees).

## 2026-11-26: a warm-up is 100 s, not 500 s

`Arrive.WARM_UP` is now 100 s: a new level starts at game time minus 100, and a returned one at
game time minus min(time away, 100). This replaces the 500 of `decisions-settled.md` (2026-11-16,
crossing areas).
- **Why:** with every mob turn decided inside the advance, a dive level's 500 s warm-up is one
  advance of ~290 mouse turns at ~20 ms each, about 6 s. That's close to `advance-budget` (10 s), and
  past the budget the rest runs from the outbox, so spectators see the level before the arrival.
  100 s is about a fifth of that time, with the mobs still spread from where generation put them.
- **For now:** if levels need more settling, or calls get cheaper (several mobs per request), the
  warm-up can grow again.

## 2026-11-26: one NOTIFY channel per area, and turn notices on their own (#378, #342)
Every subscriptions pod used to LISTEN on one channel, `resource_changes`, and
get every area's batches, so more pods meant more work and no more capacity.
- **A channel per area.** A batch goes on `area_<32 hex>`. A subscriptions pod
  LISTENs on an area when its first socket subscribes, before loading the
  version map (so nothing falls between), and UNLISTENs when the last leaves.
  A pod that starts mid-game builds its maps the same way. Two pods serving
  one area stay correct, which is normal while pods are added or removed.
  Routing an area's sockets to one pod (consistent hashing on `?area=`,
  #379, #380) then only saves duplicate work.
- **Turn notices on `resource_turns`.** The turn feed joins a controller to
  areas it is up in, including areas none of the pod's sockets is in, so it
  can't depend on per-area channels. A batch that changes who is up also
  sends a small notice with the new `controller` (or "read the area", for a
  reload or a stub of the area). Every pod gets every notice. That is one
  small payload per turn instead of every batch.
- Channel names come from the id (the UUID's hex digits, or a SHA-256 prefix
  for other ids) and are checked before they go in a `LISTEN` statement.
  LISTEN can't take a bind parameter.
- **Rollout.** world and subscriptions deploy separately. Until both run the
  new code, batches go to channels nobody LISTENs on. As with any lost
  NOTIFY, clients catch up through the checksum and the logSeq chain, and
  controllers resubscribe when subscriptions restarts.
