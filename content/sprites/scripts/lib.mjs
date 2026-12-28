// Shared helpers: load the manifest, the game's appearances and the symbols of every sheet.
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

export const root = join(dirname(fileURLToPath(import.meta.url)), '..');
export const repo = join(root, '..', '..');

export const readJson = (path) => JSON.parse(readFileSync(path, 'utf8'));

export function loadManifest() {
  return readJson(join(root, 'sprites.json'));
}

/** The appearances of the prototypes that are data (docs/creatures.md, "Appearance"). */
export const GAME_APPEARANCES = 'libs/codex/src/main/resources/appearances.json';
/** Every mob class's prototype as JSON, one per line, written by `MobsTest` of `libs/codex`. */
export const MOB_DUMP = 'libs/codex/src/test/resources/golden/mobs.jsonl';

export const ITEM_DUMP = 'libs/codex/src/test/resources/golden/items.jsonl';

/** Every mob class's prototype, as parsed JSON, from the dump. */
export function loadMobs() {
  return readDump(MOB_DUMP);
}

/** Every item class's prototype, as parsed JSON, from the dump (its `ItemPrototypesTest` writes it). */
export function loadItems() {
  return readDump(ITEM_DUMP);
}

function readDump(path) {
  return readFileSync(join(repo, path), 'utf8').split('\n').filter((line) => line.trim()).map((line) => JSON.parse(line));
}

/**
 * The game's appearance of each prototype, by prototype (docs/creatures.md, "Appearance"): what it writes on each
 * entity, and so what the client draws. A mob class's from the dump, every other prototype's from `appearances.json`.
 */
export function loadAppearances() {
  return {
    ...readJson(join(repo, GAME_APPEARANCES)).appearances,
    ...Object.fromEntries(loadMobs().map((mob) => [mob.prototype, mob.appearance])),
  };
}

/** Raw text of each sheet, by manifest file path. */
export function loadSheets(manifest) {
  const files = [...Object.values(manifest.categories).map((c) => c.file), 'overlays.svg', 'items.svg', 'effects.svg',
    ...Object.values(manifest.patterns ?? {}).map((p) => p.file)];
  return Object.fromEntries(files.map((file) => [file, readFileSync(join(root, file), 'utf8')]));
}

/** Map symbol id to its inner markup, read from the raw sheet texts. */
export function symbolBodies(sheets) {
  const bodies = {};
  for (const text of Object.values(sheets)) {
    for (const match of text.matchAll(/<symbol id="([^"]+)"[^>]*>([\s\S]*?)<\/symbol>/g)) {
      bodies[match[1]] = match[2];
    }
  }
  return bodies;
}

const SLOT_USE = /var\(--sprite-([a-z][a-z-]*),\s*(#[0-9a-fA-F]+)\)/g;

/** Replace each var(--sprite-<slot>, fallback) with the slot's colour in `colours`, else the fallback. */
export function paint(markup, colours) {
  return markup.replace(SLOT_USE, (_, slot, fallback) => colours[slot] ?? fallback);
}

/** The slot names a symbol's markup paints with. */
export function slotsIn(markup) {
  return new Set([...markup.matchAll(SLOT_USE)].map((m) => m[1]));
}

/**
 * What the preview and the contact sheet show: every prototype's appearance, then a
 * "<category> (sample)" row in its sample colours for each category no appearance uses yet.
 */
export function shownAppearances(manifest, appearances) {
  const used = new Set(Object.values(appearances).map((a) => a.category));
  const samples = Object.entries(manifest.categories)
    .filter(([name, c]) => c.sample && !used.has(name) && c.kind !== 'decal')
    .map(([name, c]) => [`${name} (sample)`, { category: name, colours: c.sample, overlays: [] }]);
  return [...Object.entries(appearances), ...samples];
}

/** A frame's anchors, {name: [x, y, deg?]}: the `i`th of its state's `anchors`, or none. */
export function anchorsOf(category, state, i) {
  return category.states[state]?.anchors?.[i] ?? {};
}

/** An overlay entry's symbol id (an entry is the id, or {symbol, anchor, at}). */
export const overlaySymbol = (overlay) => (typeof overlay === 'string' ? overlay : overlay.symbol);

/** The anchors an overlay hangs on: none for an unanchored one, else the one it names or each of several. */
export const overlayAnchors = (overlay) =>
  (typeof overlay === 'string' ? [] : [overlay.anchor].flat());

/**
 * The SVG transforms that put an overlay on a frame: one empty one for an unanchored overlay; for an anchored
 * one, one per anchor the frame has, moving it from its `at` to that anchor and turning it by the difference of
 * their angles (none when the frame lacks them all: the overlay is not drawn). The client does the same
 * (clients/web/src/sprites).
 */
export function overlayTransforms(overlay, anchors) {
  if (typeof overlay === 'string') return [''];
  return overlayAnchors(overlay).filter((name) => anchors[name]).map((name) => {
    const a = anchors[name];
    const deg = (a[2] ?? 0) - (overlay.at[2] ?? 0);
    return `translate(${a[0]} ${a[1]})${deg ? ` rotate(${deg})` : ''} translate(${-overlay.at[0]} ${-overlay.at[1]})`;
  });
}

/** The effect kind ({symbol, colours}) the client draws for an effect type. */
export function effectKind(manifest, type) {
  const { kinds, types } = manifest.effects;
  return kinds[types[type] ?? manifest.effects.default];
}

/**
 * One frame as the client draws it, as SVG markup on the 32-unit grid, painted in the appearance's colours:
 * the frame, the appearance's overlays at their anchors, and for an acted-upon frame the icon of `effect`
 * (an effect kind's name) at its `impact` anchor.
 */
export function composeFrame(manifest, bodies, categoryName, state, i, appearance, effect = manifest.effects.default) {
  const category = manifest.categories[categoryName];
  const anchors = anchorsOf(category, state, i);
  let out = paint(bodies[category.states[state].frames[i]], appearance.colours);
  for (const name of appearance.overlays) {
    const overlay = manifest.overlays[name];
    for (const t of overlayTransforms(overlay, anchors)) {
      out += `<g${t ? ` transform="${t}"` : ''}>${paint(bodies[overlaySymbol(overlay)], appearance.colours)}</g>`;
    }
  }
  for (const worn of appearance.equipment ?? []) {
    const overlay = manifest.overlays[worn.overlay];
    const colours = { ...appearance.colours, ...worn.colours };
    const quality = manifest.qualities[worn.quality];
    overlayTransforms(overlay, anchors).forEach((t, n) => {
      out += `<g${t ? ` transform="${t}"` : ''}>${paint(bodies[overlaySymbol(overlay)], colours)}`;
      if (quality && overlay.mark && n === 0) out += `<g transform="translate(${overlay.mark[0]} ${overlay.mark[1]})">${paint(bodies[quality.symbol], { ...appearance.colours, ...quality.colours })}</g>`;
      out += '</g>';
    });
  }
  if (state === 'acted-upon') {
    const kind = manifest.effects.kinds[effect];
    const [x, y] = anchors.impact ?? [0, -8];
    out += `<g transform="translate(${x} ${y})">${paint(bodies[kind.symbol], kind.colours)}</g>`;
  }
  return out;
}

/** `hex` (#rrggbb) mixed toward `toward` by `amount` (0..1). The client mixes the same way (clients/web/src/sprites). */
export function mix(hex, toward, amount) {
  const ch = (h, i) => parseInt(h.slice(i, i + 2), 16);
  return `#${[1, 3, 5].map((i) => Math.round(ch(hex, i) + (ch(toward, i) - ch(hex, i)) * amount)
    .toString(16).padStart(2, '0')).join('')}`;
}

/**
 * How a remains prototype (`corpse`, `rotten-corpse`, `bones`) of a creature drawn as `appearance` looks: the
 * appearance's category in the remains' state, each colour mixed toward the tint, its own colours over them,
 * and no overlays. Null when the category lacks that state.
 */
export function remainsLook(manifest, appearance, stage) {
  const remains = manifest.remains[stage];
  if (!manifest.categories[appearance.category].states[remains.state]) return null;
  const tinted = Object.fromEntries(Object.entries(appearance.colours)
    .map(([slot, colour]) => [slot, mix(colour, remains.tint.colour, remains.tint.amount)]));
  return { state: remains.state, appearance: { ...appearance, colours: { ...tinted, ...remains.colours }, overlays: [] } };
}

/**
 * A stain of `bloodColor` at `stage` as the client draws it (with no per-stain shift): an appearance of the decal
 * category, and the stage's opacity.
 */
export function stainLook(manifest, bloodColor, stage) {
  const { category, bloodColors, stages } = manifest.stains;
  const { tint, outline, opacity } = stages[stage];
  const blood = mix(bloodColors[bloodColor], tint.colour, tint.amount);
  return { appearance: { category, colours: { blood, outline: mix(blood, outline.colour, outline.amount) }, overlays: [] }, opacity };
}

/** The play view's dark ground, and the contrast a category's large slots need against it in its sample. */
export const DARK_GROUND = '#16130f';
export const MIN_SAMPLE_CONTRAST = 2.4;

/** WCAG contrast ratio of two #rrggbb colours. */
export function contrast(a, b) {
  const lum = (hex) => {
    const [r, g, bl] = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255)
      .map((c) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4));
    return 0.2126 * r + 0.7152 * g + 0.0722 * bl;
  };
  const [hi, lo] = [lum(a), lum(b)].sort((x, y) => y - x);
  return (hi + 0.05) / (lo + 0.05);
}
