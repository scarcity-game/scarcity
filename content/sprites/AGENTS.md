# content/sprites: module agent notes

**Kind:** content · **Stack:** SVG + one JSON manifest, checked by a Node script
(`ajv`, `fast-xml-parser`) · **Deployed:** no; `clients/web` bundles it (#208)

## Purpose
The pictures of every entity. Setting and palette direction:
[`docs/setting.md`](../../docs/setting.md). **Category first, appearance second:** a
sprite shows its category at a glance (every rodent is the same silhouette) and
an appearance differs only by the **colours** of the category's paint slots and
by **overlays**, never by a new silhouette. Each prototype's default appearance
is data in `sprites.json`, not code.

## Files
| path | holds |
|---|---|
| `categories/<category>.svg` | one sheet per category: one `<symbol id="<category>.<state>.<n>">` per frame (static: `<category>.static.0`) |
| `overlays.svg` | one `<symbol id="overlay.<name>">` per overlay |
| `effects.svg` | one `<symbol id="effect.<kind>">` per effect kind (`physical`, `magic`), centred on the origin; written by `node scripts/draw/effects.mjs` |
| `patterns/<name>.svg` | one wall pattern: a single tileable `<symbol id="pattern.<name>" viewBox="0 0 64 64">` |
| `sprites.json` | the manifest; `sprites.schema.json` is its JSON Schema |
| `docs/categories.md` | the creature categories to draw: research, and one brief per category (silhouette, neighbours, slots, motion, sample colours) |
| `scripts/draw/<category>.mjs` | the script that writes `categories/<category>.svg` and its `sprites.json` entry; `scripts/draw/kit.mjs` holds the shared pieces: the generic slots `S`, `paints` (a category's own named slots), `limbs` (outlined limbs), `tube` (a tapering body), `leaf` (a pointed oval: wing, ear, flame), `turn` (rotate points), `bar` (a straight arm or shin, with its angle for a hand anchor), `held` (a club, spear or staff in a hand, with a knob), `deadEye` and `lying` (for dead poses) and `sheet` (the writer; `{ fit: true }` moves every frame by one offset so they all fit the box). `scripts/draw/bones.mjs` draws the `bones` poses from a body plan (`biped`, `quadruped`, `serpent`, `bird`, `winged`) `humanoid.mjs` is the model for gear anchors (hands with the forearm's angle) and for named slots. Every creature category has one |
| `scripts/draw/gear.mjs` | `node scripts/draw/gear.mjs` writes the combat gear overlays (gloves, gauntlets, leggings, chausses, greaves, boots, iron boots), the weapon families (axe, great axe, spear, glaive, halberd, pike, staff, mace, morning star, hammer, maul, flail, great flail: `body` is the head, `detail` the haft, `accent` the binding or chain; clubs, swords and daggers keep their older overlays) and the quality marks into `overlays.svg`, and their entries (and the `mark` of the older equipment overlays) into `sprites.json`; each symbol it owns is replaced, so a redraw changes only those. The other overlays are typed by hand |
| `scripts/sheet.mjs` | `npm run sheet -- <category> --png` writes `docs/sheet-<category>.png` (git-ignored): every frame at 128 px on the grid with the radius circle, every frame at 16, 32 and 64 px on dark and light ground, and every category side by side, filled and as a silhouette |
| `scripts/check.mjs` | `npm test`: the rules below |
| `scripts/preview.mjs` | `npm run preview` writes `preview.html` (git-ignored): every appearance and state, animated, at 16, 32, 64 px on dark and light ground |
| `docs/patterns.png` | every pattern (bedrock too) repeated 3 x 3, to see the seams; regenerate it when a pattern changes |
| `scripts/contact-sheet.mjs` | `npm run contact-sheet` writes `docs/contact-sheet.svg` (git-ignored); the committed `docs/contact-sheet.png` is `rsvg-convert docs/contact-sheet.svg -o docs/contact-sheet.png` of it, for reviewing the art without a browser. Regenerate it when art changes |

## The manifest (`sprites.json`)
- `grid`: `32`.
- `categories`: name to `{kind: "static"|"animated"|"decal", file, fallbackColor, slots, sample?, states: {<state>: {frames: [symbol id...], frameMs, anchors?}}}`.
  `slots` names the category's paint slots, the parts an appearance colours: slot to `{paints, large?}` (what
  it paints; `large` when it fills a large area, so its sample colour must read on dark ground). Every
  category has `outline`. Most use the generic four, `body` (the main mass), `accent` (the bright or magic
  bit), `detail` (skin, shade, a second colour) and `outline`; `humanoid` has its own, `skin`, `hair`, `eyes`,
  `primary` (the tunic), `secondary` (belt and gear trim), `limbs` and `outline`, so one sheet can be dressed.
  `anchors` has one entry per frame: named points of that frame, `[x, y]` or `[x, y, deg]` (deg clockwise
  from pointing right): `impact` (where an effect's icon goes; every acted-upon frame needs one), and as gear
  needs them `head`, `hand.main`, `hand.off`, `hip.main`, `back`, and for legged wearers `leg.main`/`leg.off`
  (at the ankle, turned along the shin: straight down is 90; leggings and greaves) and `foot.main`/`foot.off`
  (at the ankle, upright: boots; `main` is the front leg). Draw scripts write them (`sheet()`).
  Static categories have one state `static` with one frame and `frameMs` 0.
  Animated ones have `idle` (2-4 frames), `moving` (4), `acting` (2-4) and
  `acted-upon` (2-4); `stone` has only `idle` and `moving`. They may also have the **remains** states,
  `dead` (2-3 poses of the dead creature) and `bones` (2-3 of its skeleton), with `frameMs` 0: the client
  picks one pose per corpse, not an animation (see "Remains"). A decal category (`splatter`) has one state,
  `splat`: 3-4 splats with `frameMs` 0 (see "Stains").
- `remains`: a remains prototype (`corpse`, `rotten-corpse`, `bones`) to `{state, tint: {colour, amount}, colours?}`:
  the client draws a corpse from its `of` prototype's appearance, in that category's `state`, every colour mixed
  toward `tint.colour` by `tint.amount` (a fresh corpse greyed, a rotten one green-grey), then `colours` over them
  (`bone`: the colour of every skeleton). No overlays: the corpse holds no gear (yet).
- `stains`: `{category, bloodColors: {<bloodColor>: colour}, stages: {<stain prototype>: {tint, outline, opacity}}}`:
  how a stain is drawn (see "Stains"): a splat of the decal `category`, its `blood` slot the colour of the
  stain's `bloodColor` mixed toward the stage's `tint`, its `outline` that mixed toward the stage's `outline`,
  the whole splat at the stage's `opacity`. Fresh blood is bright and nearly opaque, dried blood darker and
  browner, a bloodstain faded.
- `overlays`: name to a symbol id (drawn where it is), or `{symbol, anchor, at, mark?}`: drawn moved (and turned) from
  its rest point `at` to the frame's `anchor`, so it follows the pose; `anchor` may be a list, and the symbol is drawn
  at each (gloves on both hands). `mark` is the point of the symbol where a quality mark goes (below); every equipment
  overlay has one. Every frame of a category that an
  appearance with it uses needs that anchor, and the overlay paints only with that category's slots. An
  **equipment** overlay (a worn item, `libs/codex`'s `appearances.json` `equipment`) paints with its own
  `body`, `accent`, `detail` (the item's colours, which its look gives) and the wearer's `outline`; its anchor is
  needed on every frame of each category whose body slots can wear the item.
- `qualities`: `{<quality>: {symbol, colours}}`, one for each `Quality` of the game (`crude`, `fine`, `masterwork`;
  the check reads `Quality.java`): the mark the client draws on a worn item that isn't of the common quality
  (docs/resources.md, "Appearance"), at its overlay's `mark`, moved and turned with it, once (on the first anchor).
  The symbols are `quality.<quality>` in `overlays.svg`; they are too small for a 1.5 stroke, so each is
  its shape over a larger one in the wearer's `outline`, with no stroke, painted in the quality's own `colours`.
  Crude is a rusty blot, fine a silver diamond, masterwork a larger golden one.
- `effects`: `{kinds: {<kind>: {symbol, colours}}, types: {<effect type>: <kind>}, default}`. The client draws
  the icon of an effect's kind, in the kind's own colours, at the `impact` anchor of whatever the effect acts
  upon (even a static sprite: then above the middle). Effect types not in `types` are `default` (`physical`).
- Appearances are not here: the game writes each entity's `appearance` (docs/resources.md, "Appearance": a mob
  class's colours, `libs/codex`'s `appearances.json` for the rest) and the client draws from it. `npm test`
  checks each against the categories (a colour for every slot of its category and no others, known overlays);
  `preview` and `sheet` read them from the same place (`lib.mjs`, `loadAppearances`).
- `fallbackColor` is what the client draws as a plain disc for a prototype with no appearance.
- `sample` (optional): a colour for each slot of a category, for the preview, the contact sheet and
  `npm run sheet` while no appearance uses it, so a new category can be drawn and reviewed before its first
  prototype exists.
- `patterns`: name to `{file: "patterns/<name>.svg", tile: 64, metres, fallbackColor, description}`. A wall
  (a polygon entity, docs/resources.md "Walls") is filled with its material's pattern, repeated every `metres`
  in the area (1.6 m: two 0.8 m cells); `fallbackColor` is its flat fill.
- `floors`: an area's `floorColor` (docs/resources.md, "Floors") to its colour, one entry per name in
  `FloorColor.java`. The client mixes it into the page's background. None is grey: that is remembered floor.
- `materials`: an entity `material` to the pattern it is drawn with when its game has no
  `materialPatterns` of its own (docs/resources.md, "Materials"): one entry per material of
  `libs/world-model/src/main/resources/materials.json`, the first of that material's `patterns`
  (`granite` → `ashlar`, `oak` → `timber`). A game draws its own map over the same candidates.

## Remains
A creature with a `body` (docs/resources.md, "Bodies") leaves a corpse, which ages into a rotten corpse and, with
bones, into bones. They are drawn from the dead creature's own category:
- **`dead`**: 2-3 poses of the creature lying dead, seen from above: on its side or back with the limbs stiff or
  sprawled, curled up, belly up. Draw them with the category's own function (its slots, a `dead` flag that
  crosses out the eyes with `deadEye`), turned with `lying(svg, deg)`. Poses must differ in **shape**, not only
  in angle: the client turns each corpse by an angle of its own (from its id), so any pose is seen at any angle.
- **`bones`**: 2-3 poses of its skeleton, for a creature with an internal skeleton (not an arachnid, insect, ooze,
  fungus, eye, spectre or skeleton). Use a plan of `scripts/draw/bones.mjs`: on its back or side, folded, and
  fallen apart. A bones frame paints only with `bone` and `outline`, so every skeleton is the same bone colour.
- `sheet()` centres each remains pose on the origin (the client turns it about there) and shrinks one that is
  bigger than the box; `fit` leaves them alone. They need no anchors, and overlays are not drawn on them.
- A category without `dead` poses is drawn lying in its first idle frame; one without `bones` in its `dead` poses.

## Stains
Blood from a wound is a stain (docs/resources.md, "Stains"), drawn from the `splatter` sheet
(`scripts/draw/splatter.mjs`). A spot hit many times holds many splats, so a few shapes must make a mess:
- **`splat`**: 3-4 splats: a round splash, a throw with a tail, a smear and a spray. Each points along **+x**
  (the way the blood flew), with its main pool about the origin at radius about 10 (the client draws that the
  size of the stain's `radius`) and drops out to the box. They are seeded noise (`pool`, `thrown`), so a redraw
  is the same.
- Two slots: `blood`, and `outline`: the darker drying edge round each pool and its thick middle. The edge is
  what keeps each splat of a pile readable through the ones over it. Drops have no edge.
- The client picks a splat, a size, a stretch, a mirror and a small colour shift from the stain's id, turns it
  to the stain's `direction`, and draws it at its stage's opacity; one on a wall lies along the wall, flattened.

## Patterns
- **Tile:** `viewBox="0 0 64 64"`, everything inside the tile. It repeats edge to edge, so **nothing may show a
  seam**: a shape that crosses an edge is drawn as its pieces on both sides (cut flush at the edge, fill only,
  no stroke along the cut; outlines are a slightly larger dark shape underneath), and a regular grid's period
  must divide 64.
- Same element, attribute and colour rules as sprites, with the generic four slots (with fallbacks, so a game could recolour one);
  no `<pattern>` element: the client wraps the symbol in its own.
- A tile is under 12 KB: group runs of one fill in a `<g fill>` rather than repeating the slot string.
- The setting's stone greys and earth browns; deeper and stranger levels get the stranger ones (`basalt`,
  `carved`). Keep teal or violet for magic (a `carved` variant with a magic accent may use it).

## Drawing rules
- **Grid:** 32 x 32, `viewBox="-16 -16 32 32"` on the sheet and every symbol, origin at
  the entity's `position`. The circle of radius 16 is the entity's `radius`
  (#206); the client scales each sprite to it. Keep the silhouette inside the box and mostly inside the circle.
- **View:** front three-quarter, upright like a token, never rotated. Animated sprites face **right**. The remains poses are the exception: lying, seen from above, turned by the client ("Remains").
- **Legible at 16 px and good at 64 px:** bold solid shapes, no detail below 2 units, no stroke thinner than 1.5.
- **Colour only through slots:** `fill`/`stroke` are `var(--sprite-<slot>, #fallback)` with a slot of the
  category's `slots`, `none` or `currentColor`. Every sprite has an outline (slot `outline`, 1.5 wide) so it
  reads on light and dark ground. A script with its own slots builds the colour strings with
  `paints(sample)` and passes `slots` to `sheet()`; one that paints a large area (wings, legs) in a generic
  slot other than `body` passes `slots` too, with that one marked `large`.
- **Allowed SVG:** `symbol`, `g`, `path` (absolute `M L H V C Q Z` only), `circle`, `ellipse`, `rect`,
  `polygon`, `polyline`, `line`, with geometry, `fill`, `stroke`, `stroke-*`, `*-opacity`,
  `fill-rule`, `id` and `transform` (`translate`, `scale`, `rotate`). Nothing else: no `script`, `image`,
  `foreignObject`, `style`, `text`, filters, gradients, `href`s or data.
- **Size:** each frame (and overlay) symbol at most 2 KB. Today's frames are about 1.1 KB; the cap is a backstop against pasted-in art, not a style rule (decisions.md, 2026-11-27).
- **No effect art in frames.** A hit is a pose (a recoil, a flinch); the star or sparkle is the client's,
  drawn from `effects.svg` at the frame's `impact` anchor, so it reads on every appearance and says physical or magic.
- **Anchored overlays follow the pose**: give every frame the anchors its gear hangs on (humanoid's hood on
  `head`, lantern on `hip.main`). The sheet view shows them as blue dots.

## The check (`npm test`, run in CI)
Fails when: the manifest breaks the schema; a file isn't XML; a pattern's tile isn't 0..64, its symbol isn't
`pattern.<name>` in `patterns/<name>.svg`, or a material names no pattern; a symbol named in the manifest
is missing or a symbol is not named (stray) or misnamed; an element, attribute or colour is
outside the rules; a shape has no `fill`; a stroke is under 1.5; a symbol's bounding box
(strokes included) leaves the viewBox; a frame or overlay symbol is over 2 KB, or a pattern tile over 12 KB; a state has the wrong number
of frames; a frame paints with a slot its category lacks, an overlay with one an appearance's category
lacks, a bones frame with anything but `bone` and `outline`, or a pattern with one other than the generic four; a remains state has the wrong number of poses or a `frameMs` other than 0; a prototype with a `body` is drawn from a category with no `dead` poses, or with bones and no `bones` poses; a `remains` entry is no prototype; a decal category has other than one `splat` state of 3-4 frames with `frameMs` 0; `stains` names no decal category, misses a `bloodColor` of the game (`BloodColor.java`) or names one it lacks, or a stage that is no prototype; a fixed prototype others stand on with no `radius` (a mark) is neither a `stains` stage nor a `remains`; an appearance or a sample misses a slot or names
one its category lacks; a large slot's sample colour has contrast under 2.4 with the dark ground; or a prototype in `libs/world-model/src/main/resources/prototypes/*.json` or
`libs/world-seed/src/main/resources/seed/*.json` has no appearance (`placeholder` excepted, and any fixed prototype with no `radius`: it is a polygon, drawn with its material's pattern, #297). The test also reads the materials catalogue (`libs/world-model/src/main/resources/materials.json`): every pattern a material names must be in `patterns`, and `materials` must have exactly the catalogue's materials, each mapped to one of its own patterns. `bedrock` (very dark, cross-hatched and banded in strata) is the marker pattern of the walls on an area's outline: it is no rock, so keep it unlike every rock pattern.
It also reads the game's body categories (`libs/world-model/src/main/resources/categories.json`, docs/resources.md
"Equipment"): each must be a category here, a prototype's `category` must be the category its appearance is drawn
as, and a creature (`mob`, `npc`, `player`) drawn as one of them must name it in `category`.
Those two directories are in this module's `paths` in `modules.yaml`, so **a new prototype
fails CI here until it has an appearance**: add one (an existing category with new colours and
overlays if it can be, else a new category and sheet).

## Adding a sprite
1. New appearance of an existing category: give it in the game, the mob class's `colours()` (then `MobsTest` of `libs/codex` with `-Dgolden.update=true`) or `libs/codex`'s `appearances.json` (a colour per slot + overlays; a new overlay is a symbol in `overlays.svg` plus an entry in `overlays`).
2. New category: follow its brief in `docs/categories.md` (or add one), then the loop below. The draw
   script writes its entry in `categories` (pass `sample` to `sheet()`); add its row to the setting
   table in `docs/setting.md`. Nothing changes in `clients/web`: the client globs `categories/*.svg`.
3. `npm test`, `npm run preview`, then `npm run contact-sheet`, render it and commit the PNG.

## Drawing a category
Write `scripts/draw/<category>.mjs` rather than typing the SVG: describe the creature once as a function of
a few parameters (offset, a lifted leg, a raised head) and make each frame a call to it, so frames stay
consistent and a change is one edit. Then loop, looking at the PNG every time (you can read images):
```sh
npm run draw -- <category>   # writes the sheet and its manifest entry, prints each frame's extent, runs npm test, writes docs/sheet-<category>.png
```
It writes the PNG even when the check fails, so you can see what is out of the box. Before the check it
prints a table (`npm run extent -- <category>` alone): each frame's x and y range, strokes included, and the
room left to each edge (negative = over), so one round can fit every pose, and each sample slot's contrast
with the dark ground (marking the large ones); a bounds failure also names the first shapes and points outside it. When the poses
are right but the whole creature sits too far to one side, pass `{ fit: true }` to `sheet()` rather than
nudging each frame: it moves all frames together (no jitter) and says by how much.
Lessons from the first one (`arachnid`):
- **Look at it at 16 px first.** The silhouette line-up is the test: does it read apart from every other
  category with no colour at all?
- **Chunky beats accurate.** A big body and few, thick (2 + outline) limbs; thin long legs vanish at 32 px
  and turn into a cage at 128.
- **The sample colours must read on both grounds.** Body near black disappears on dark ground; keep the
  body mid-tone (contrast 2.4 or more with `#16130f`, checked) and let the outline carry the edge. The same
  goes for any slot that fills a large area (wings, legs, a mane): the bat's and dragon's wings and the
  ungulate's legs vanished in a dark `detail`. Mark such a slot `large` (checked); the extent table flags
  each slot under 2.4.
- **A category's silhouette must differ from the others', not only its colour.** The first serpent read as
  the bird (a round head top right, a point sticking right, a mass lower left). The line-up shows the
  categories on your branch only: also compare the sheet images of the other open `sprites: draw the` PRs.
- **Draw order is the readability.** Limbs behind the main mass keep its shape whole; limbs in front of the
  head hide the face.
- **Frames of one state must differ at a glance**, not by a half-unit nudge: in `acted-upon` the arachnid
  first jolts back with its front legs up, then cowers flat. Compare
  each state's frames side by side in the sheet view.
- **Bytes:** `limbs()` draws a set of limbs as one path stroked twice and lets the outline pass inherit the
  frame group's stroke; shapes that share a fill can share a `<g>`. A frame is about 1.1 KB that way.
- **Bounds include strokes**: a foot at x 14 with a 4-wide outlined limb ends at 16; keep feet inside
  ±13.5 and remember the frame offsets (`dx`) of moving and acted-upon frames. Draw the creature to fill
  about ±13 at rest, so lunges, raised heads and flung tails have room.
- **No headroom for the effect icon.** The `impact` anchor must be inside the box, but the icon centred on
  it (about 8 across each way) may stick out: the client doesn't clip it. Put `impact` on or just above the
  head and don't shrink the creature for it.
- **Gear anchors only where gear fits.** Give `hand.*`, `hip.main` and `back` only to creatures that could
  hold, hang or carry something there (a fungus has none); `head` where a hat or crown could sit.

## Out of scope
Restyling the client, renaming prototypes. The client (`clients/web/src/sprites/`) draws the sprites;
`clients/web`'s `paths` in `modules.yaml` include this module, so an art change rebuilds the client.
The `placeholder` entity has no sprite; the client draws the arriving entity's own, faded.
