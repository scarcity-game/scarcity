# The setting

What Scarcity is set in, and how it should look and sound. Content and art work
from this file.

## Setting and tone
Low fantasy, underground. A delve into an old, deep dungeon where everything is
scarce: light, food, health, time. The tone is grim and practical, a little wry
(DCSS rather than high epic). Magic exists, but it is costly and physical; the
orbiter's thrown stones are the model. The deeper the level, the older and
stranger it gets.

## Palette direction
- **The world:** dungeon stone greys and earth browns.
- **Warm accent:** torchlight amber, for light, fire and the delver.
- **Creatures:** muted natural hues.
- **One cool accent** (teal or violet), kept for magic and nothing else.
- **The client** gets dark backgrounds that suit this. Sprites have a dark
  outline, so they also read on light ground.

## Categories
A sprite shows its category at a glance. Creatures of one category differ by
colours and overlays, not by silhouette (every `o` in DCSS is an orc, and the
colour says which kind). A new creature joins an existing category where it can;
a new silhouette is a new category. Drawing rules:
[`content/sprites/AGENTS.md`](../content/sprites/AGENTS.md).

## Walls
Dressed stone, brick and timber belong to built halls and the upper levels, raw rock
to natural caverns, basalt and carved blocks to the deep. What each pattern stands for is
its `description` in `content/sprites/sprites.json`.

## Names
Prototype and action names are not renamed to fit the setting. If a name
clashes with it, file an issue.
