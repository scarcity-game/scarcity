# The setting

What Scarcity is set in, and how it should look and sound. Content and art
work from this file; why it was chosen is in
[`decisions-settled.md`](decisions-settled.md) (2026-11-19).

## Setting and tone
Low fantasy, underground. A delve into an old, deep dungeon where everything
is scarce: light, food, health, time. The tone is grim and practical, a little
wry (DCSS rather than high epic). Magic exists, but it is costly and physical;
the orbiter's thrown stones are the model. The deeper the level, the older and
stranger it gets.

## Palette direction
- **The world:** dungeon stone greys and earth browns.
- **Warm accent:** torchlight amber, for light, fire and the delver.
- **Creatures:** muted natural hues.
- **One cool accent** (teal or violet), kept for magic and nothing else.
- **The client** gets dark backgrounds that suit this. Sprites carry a dark
  outline slot so they also read on light ground
  ([`content/sprites/AGENTS.md`](../content/sprites/AGENTS.md)).

## Categories
A sprite shows its category at a glance; appearances differ by the colours of
the category's paint slots and by overlays, not by silhouette (as every `o` in DCSS is an orc, and the colour
says which kind).

| category | kind | prototypes |
|---|---|---|
| `humanoid` | animated | `player`, `diver` (lantern), `orbiter` (mage's hood), `goblin` (green skin, no overlay); also `goblin-warrior`, `goblin-chief`, `orc`, `orc-warrior`, `orc-chieftain`, `cutthroat`, `bandit`, `bandit-captain`, `wight` |
| `rodent` | animated | `mouse`; later `rat` and kin; also `giant-rat` |
| `canine` | animated | `wild-dog`; later `wolf` and kin; also `jackal`, `wolf`, `dire-wolf`, `warg` |
| `bear` | animated | `brown-bear`, `cave-bear`: a hump over the shoulders, a round short-nosed head |
| `arachnid` | animated | `cave-spider`; later spiders and scorpions (`docs/categories.md` in `content/sprites` lists the categories to come); also `giant-spider`, `giant-scorpion` |
| `ooze` | animated | `green-slime`; later jellies and slimes (`docs/categories.md` in `content/sprites` lists the categories to come); also `grey-ooze`, `ochre-jelly`, `black-pudding` |
| `spectre` | animated | `ghost`; later ghosts and wraiths (`docs/categories.md` in `content/sprites` lists the categories to come); also `wraith` |
| `fungus` | animated | `toadstool`; later mushrooms and moulds (`docs/categories.md` in `content/sprites` lists the categories to come); also `razorcap` |
| `bird` | animated | `crow`; later crows, owls and vultures; also `eagle` |
| `serpent` | animated | `adder`; later snakes and adders; also `python` |
| `dragon` | animated | `wyrmling`; later dragons and wyverns; also `ancient-dragon` |
| `drake` | animated | `cave-drake`, `fire-drake`: a wingless dragon on stout legs, spines down its back |
| `insect` | animated | `giant-wasp`; later wasps, moths and flies |
| `ant` | animated | `fire-ant`: a head, a thin waist and a big abdomen on long legs |
| `beetle` | animated | `giant-beetle`: a tall domed shell, a horn and jaws |
| `centipede` | animated | `giant-centipede`: a long wave of segments with a pair of legs under each |
| `bat` | animated | `cave-bat`; later bats and giant bats; also `giant-bat` |
| `eye` | animated | `floating-eye`; later floating eyes; also `gazer` |
| `skeleton` | animated | `skeleton`; later skeletons and liches (crown overlay); also `skeleton-warrior`, `skeleton-knight` |
| `feline` | animated | `wildcat`; later cat, lynx; also `lynx`, `panther`, `lion` |
| `smallfolk` | animated | `kobold`; later kobolds and gnomes (the goblin stays on `humanoid`); also `kobold-warrior` |
| `lizard` | animated | `giant-newt`; later lizards, newts and drakes; also `giant-lizard`, `crocodile`, `basilisk` |
| `ungulate` | animated | `wild-boar`; later boar, yak, deer, horse; also `dire-boar`, `wild-bull` |
| `giant` | animated | `young-ogre`; later ogres and trolls; also `ogre`, `ogre-warlord`, `troll` |
| `titan` | animated | `hill-giant`, `frost-giant`: a giant person, upright, with a tiny head and a beard over huge shoulders |
| `shambler` | animated | `zombie`, `ghoul`: a stooped corpse with its arms stretched out ahead and a ragged tunic |
| `demon` | animated | `imp`; later imps and demons; also `lesser-demon`, `greater-demon` |
| `stone` | animated | `pebble` (a thrown sling stone) |
| `pillar` | static | `pillar` |
| `rubble` | static | `rubble` |
| `stairs` | static | `stairs-down`, `stairs-up` |
| `stash` | static | `stash` (a tied sack with stones at its foot: items left on the floor) |

## Walls
Each level's walls are of one material, drawn when the level is made:
mostly stone (granite, limestone, sandstone, basalt, slate, marble,
obsidian), sometimes brick or concrete, rarely timber (oak, pine), iron,
steel or ice ([`resources.md`](resources.md), "Materials"). Each game picks
one pattern per material from that material's candidates, so a game's
granite always looks the same and another game's may not. Walls are filled
with that tileable pattern
([`content/sprites/AGENTS.md`](../content/sprites/AGENTS.md), "Patterns"):
`ashlar` (dressed blocks, built halls), `brick`, `rubble` (fieldstone in
mortar), `setts`, `cave-rock` (natural caverns), `mossy` (wet levels),
`basalt` (column ends, deep and strange), `sandstone` (bedded layers),
`carved` (worn glyph blocks, the oldest depths), `timber` (shoring) and `bedrock` (near-black, cross-hatched strata: only the walls on an area's outline, the edge of the world, never a rock a level is made of).

New creatures join an existing category with an appearance of their own where they can; a new
silhouette is a new category.

## Names
Prototype and action names are not renamed to fit the setting. If a name
clashes with it, file an issue.
