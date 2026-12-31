# content/sprites: module agent notes

**Kind:** content · **Stack:** SVG + one JSON manifest, checked by a Node script
(`ajv`, `fast-xml-parser`) · **Deployed:** no; `clients/web` bundles it

## Purpose
The pictures of every entity. Setting and palette:
[`docs/setting.md`](../../docs/setting.md). **Category first, appearance second:**
a sprite shows its category at a glance (every rodent is the same silhouette), and
an appearance differs only by the **colours** of the category's paint slots and by
**overlays**, never by a new silhouette.

Appearances are not here. The game writes each entity's `appearance`
([`docs/creatures.md`](../../docs/creatures.md), "Appearance") from `libs/codex`, and
the client draws from it.

## Files
- `categories/<category>.svg`, `overlays.svg`, `items.svg`, `effects.svg` and
  `patterns/<name>.svg` hold the symbols; `sprites.json` is the manifest, with
  its schema in `sprites.schema.json`.
- **Sheets are written by scripts, not by hand:** `scripts/draw/<category>.mjs`
  writes a category's sheet and its manifest entry, `effects.mjs` the effect icons, and
  `gear.mjs` the combat gear and quality marks, `scenery.mjs` the scenery, `floors.mjs` the
  floors and `patterns.mjs` the natural rock and sandstone walls. A few categories and the other patterns have no
  script (`rubble`, `stairs`, `stash`), nor do the overlays
  named at the top of `gear.mjs`: those are typed by hand.
- `items.svg` has the picture of every item lying by itself, by the `overlay` of its
  look, written by `scripts/draw/items.mjs`: a worn overlay is too small to tell on
  the floor.
- `docs/contact-sheet.png`, `docs/patterns.png` and `docs/floors.png` are committed, to review the art
  without a browser. Regenerate them when the art or a pattern changes.

## The manifest
`sprites.schema.json` has the shape. What it doesn't say:
- **Slots:** every category has `outline`. Most use the generic `body`, `accent`,
  `detail` and `outline`; one that wears clothes has slots of its own, as
  `humanoid` does. Mark a slot `large` when it fills a large area.
- **Anchors** are points of one frame, `[x, y]` or `[x, y, deg]`, deg clockwise
  from pointing right. Every acted-upon frame needs `impact`, where the effect's
  icon goes. `leg.*` is at the ankle along the shin (straight down is 90);
  `foot.*` is at the ankle, upright; `main` is the front leg.
- **Overlays** hang on an `anchor` and are moved and turned from their rest point
  `at`. Every frame of a category that wears one needs that anchor (the remains
  excepted), and it paints only with that category's slots.
- **An equipment overlay** paints with its own `body`, `accent` and `detail` and
  the wearer's `outline`. Its anchor is needed on every category whose body slots
  can wear the item, and it needs a `mark`, where the quality mark goes.
- **Quality marks** are too small for a stroke: a shape over a larger one in the
  wearer's `outline`.
- `sample` colours are for review before a category's first prototype exists.
- `floors` gives each `floor` (`Floor.java`) its pattern, `floor-<name>`, written with
  its manifest entry by `node scripts/draw/floors.mjs`. Keep its parts close in tone, so
  that what stands on it reads, and out of grey: the client repaints remembered floor
  in greys through the slots.
- `materials` gives each material the pattern used when a game has no map of its
  own. It must be one of that material's `patterns` in `libs/world-model`.

## Scenery and marks
- A `static` category has one frame, or up to 4 **shapes** (`frameMs` 0) so that a floor
  doesn't repeat one stamp. The client picks one by the entity's id; it is never animated.
- **What hangs on a wall points right.** The wall's edge is at about x = -1.8, and the client
  draws it half way up the wall's face, under the wall's top: where the face is turned away, or
  thin, near the middle of the view, the top hides what is behind it, mostly what is left of
  the edge. A front view is folded down, its top to the left, and the same on both sides of
  the x axis. The origin is what is hung half way up, so a piece is centred on it, like the
  banner: no drawing reaches further toward the wall than about x = -11.
- **A mark** (a stain, mould, a crack, weeds, a relief) lies flat and must stay quieter than anything
  on it: see-through fills close to the floor's tone and **no outline**, with a paler rim
  or a soft shade under it instead, so it reads on the dark floors too. It must never look
  like an item, a creature or fresh blood, nor have an up side: the client turns those on
  the ground to any angle.

## Remains
A creature with a `body` leaves a corpse, then a rotten corpse and, if it has bones,
bones ([`docs/creatures.md`](../../docs/creatures.md), "Corpses"). They are drawn from its own
category.
- **`dead`:** 2-3 poses lying dead, seen from above, drawn with the category's own
  function, `deadEye` and `lying`. **Poses must differ in shape, not only in
  angle:** the client turns each corpse by an angle of its own.
- **`bones`:** 2-3 poses from a body plan in `scripts/draw/bones.mjs`, only for a
  creature with an internal skeleton. They paint only with `bone` and `outline`,
  so every skeleton is the same colour.
- They are poses, not an animation: `frameMs` 0, no anchors, no overlays. `sheet()`
  centres each one and shrinks it to fit.

## Stains
Blood ([`docs/creatures.md`](../../docs/creatures.md), "Stains") is drawn from the `splatter`
sheet. The client picks, sizes, stretches, mirrors and tints a splat, so a few
shapes must make a mess.
- Each splat points along **+x**, the way the blood flew, with its main pool about
  the origin at radius about 10: the client scales that to the stain's `radius`.
- Two slots: `blood`, and `outline` for the darker edge and thick middle. The edge
  keeps each splat of a pile readable through the ones over it. Drops have none.
- The noise is seeded, so a redraw is the same.

## Patterns
- **A tile repeats edge to edge, so nothing may show a seam.** Its box is 0 to 64.
  A shape that crosses an edge is drawn as its pieces on both sides, cut flush, fill only,
  with no stroke along the cut (an outline is a slightly larger dark shape
  underneath). A regular grid's period must divide 64.
- Same element and colour rules as sprites, with the generic four slots. No
  `<pattern>` element: the client wraps the symbol.
- Keep a tile under its byte cap by grouping runs of one fill in a `<g fill>`.
- Stone greys and earth browns; the deeper the floor, the stranger the pattern. Teal or
  violet only for magic.
- **`bedrock` marks the walls on an area's outline.** It is no rock, so keep it
  unlike every rock pattern: very dark, cross-hatched and banded.

## Drawing rules
- **Grid:** 32 x 32, `viewBox="-16 -16 32 32"` on the sheet and every symbol, origin
  at the entity's `position`. The circle of radius 16 is the entity's `radius`.
  Keep the silhouette inside the box and mostly inside the circle.
- **View:** front three-quarter, upright like a token, never rotated, facing
  **right**. Only the remains lie down.
- **Legible at 16 px and good at 64 px:** bold solid shapes, no detail below 2
  units, no stroke thinner than 1.5.
- **Colour only through slots:** `var(--sprite-<slot>, #fallback)`, `none` or
  `currentColor`. Every sprite but a mark has an outline 1.5 wide, so it reads on light and
  dark ground.
- **Allowed SVG** is in `scripts/svg-rules.mjs`: plain shapes and groups, paths
  with absolute commands only. No scripts, images, styles, text, filters,
  gradients or links.
- **Size:** each frame or overlay at most 2 KB. The cap is a backstop against
  pasted-in art, not a style rule.
- **No effect art in frames.** A hit is a pose (a recoil, a flinch); the client
  draws the icon at `impact`, so it reads on every appearance.
- **Gear anchors only where gear fits:** `hand.*`, `hip.main` and `back` on
  creatures that could hold, hang or carry something there, `head` where a hat
  could sit.

## The check
`npm test` (`scripts/check.mjs`) holds the manifest, the symbols and the game's
data together, and says what is wrong. It reads prototypes, materials, body
categories and appearances from `libs/`, so **a new prototype, material, quality,
floor or blood colour fails here until it can be drawn**. A fixed entity drawn as a
polygon needs no appearance.

## Adding a sprite
1. **A new appearance** of an existing category (the usual case) is given in the
   game: the mob class's `colours()`, then `MobsTest` of `libs/codex` with
   `-Dgolden.update=true`, or `libs/codex`'s `appearances.json`. A new overlay is
   a symbol plus an entry in `overlays`.
2. **A new category** only when no silhouette fits: add its line to
   [`docs/categories.md`](docs/categories.md), then draw it as below. Nothing
   changes in `clients/web`.
3. `npm test`, `npm run preview`, `npm run contact-sheet`, then render the PNG and
   commit it: `rsvg-convert docs/contact-sheet.svg -o docs/contact-sheet.png`. `floors.mjs`
   and `patterns.mjs` render their own.

## Drawing a category
Describe the creature once, as a function of a few parameters (an offset, a lifted
leg, a raised head), and make each frame a call to it. Shared pieces are in
`scripts/draw/kit.mjs`; `humanoid.mjs` is the model for gear anchors. Then loop,
**looking at the PNG every time**:

```sh
npm run draw -- <category>   # sheet, manifest entry, extents, check, docs/sheet-<category>.png
```

It writes the PNG even when the check fails, and prints the room left to each edge
and each sample slot's contrast with the dark ground.
- **Look at 16 px first.** Does the silhouette read apart from every other category
  with no colour at all? Compare it with open PRs that draw categories too.
- **Chunky beats accurate.** A big body and few, thick limbs; thin long legs
  vanish.
- **Sample colours must read on both grounds.** Keep the body and any `large` slot
  mid-tone and let the outline carry the edge.
- **Draw order is the readability.** Limbs go behind the main mass; in front of the
  head they hide the face.
- **Frames of one state must differ at a glance**, not by a half-unit nudge. In
  `acted-upon`: a recoil, then a cower.
- **Bounds include strokes.** Fill about ±13 at rest, so lunges and raised heads
  have room. If the whole creature sits off centre, pass `{ fit: true }` to
  `sheet()` rather than nudging frames: it moves all of them together.
- **No headroom for the effect icon.** Put `impact` on or just above the head; the
  icon may stick out of the box.

## Out of scope
Restyling the client, renaming prototypes. `placeholder` has no sprite: the
client draws the arriving entity's own, faded.
