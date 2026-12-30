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
- Sprites have a dark outline, so they read on the client's light ground too.

## The client's palette
Defined once, in `clients/web/src/styles/palette.css`; no other colour in the client's
own controls. Light and dark swap the first two.

|name|light|dark|for|
|---|---|---|---|
|paper|`#ece8e1`|`#16171a`|the ground|
|ink|`#16171a`|`#ece8e1`|text, lines, icons, and by a mix of the two all greys|
|flame|`#96100f`|`#e8453f`|danger and what went wrong|
|mark|`#985000`|`#ffcf5c`|what needs the user or what they chose, and a hard foe; a deadly one is flame|
|glow|`#f5b93a`|`#ffcf5c`|the light of the logo, and nothing else|

Apart from these are the art of the map, the health bars, and the log's rows, which have
a pair of colours for each mode that the user can change (`src/prefs/messages.ts`).

## The logo
A candle burnt down to a nub, on a holder that runs into its finger loop. Its light is a
disc; on a picture of 100 pixels or more it may be a soft glow. Beside it the name, in
small letters set wide. The shapes are in `clients/web/src/brand/marks.ts`, the banner and
the organisation's picture in `docs/brand/`.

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
