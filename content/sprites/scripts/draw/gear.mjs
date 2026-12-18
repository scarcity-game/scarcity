// Draws the combat gear overlays (the hands, legs and boots, the weapon families) and the quality marks into overlays.svg, and their `overlays` and `qualities`
// entries in sprites.json: `node scripts/draw/gear.mjs`. The older overlays (dagger, short-sword, great-club,
// buckler, leather-cap, leather-armour, cloak, lantern, hood, chevrons) are not drawn here; this only adds their
// `mark`. Each symbol is replaced when it exists, so a redraw changes only these.
//
// An equipment overlay is drawn at rest in its symbol, then moved (and turned) from `at` to the frame's anchor
// (docs: AGENTS.md, "The manifest"). `anchor` may name several: the symbol is drawn at each (a pair of gloves,
// of boots). `mark` is where, in the symbol, the quality mark of a crude, fine or masterwork piece goes; it
// turns with the overlay.
//   hands  on hand.main and hand.off, at the hand, the forearm pointing right (rest 0 degrees);
//   legs   on leg.main and leg.off, at the ankle, the shin pointing down (rest 90 degrees), the leg above it;
//   boots  on foot.main and foot.off, at the ankle, upright, the toe to the right;
//   weapons on hand.main, the grip at the hand and the weapon pointing right along the forearm (rest 0 degrees):
//          `body` is the head (metal), `detail` the haft (wood), `accent` a binding, ferrule or chain.
import { readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { root } from '../lib.mjs';

const OUTLINE = 'var(--sprite-outline, #231d17)';
const slot = (name, fallback) => `var(--sprite-${name}, ${fallback})`;
const wrap = (inner) =>
  `<g stroke="${OUTLINE}" stroke-width="1.5" stroke-linejoin="round" stroke-linecap="round">${inner}</g>`;
const poly = (points, fill) => `<polygon points="${points}" fill="${fill}"/>`;
const rect = (x, y, width, height, fill) => `<rect x="${x}" y="${y}" width="${width}" height="${height}" fill="${fill}"/>`;
const circle = (cx, cy, r, fill) => `<circle cx="${cx}" cy="${cy}" r="${r}" fill="${fill}"/>`;

const GEAR = {
  // A leather glove: a round fist and a short soft cuff on the sleeve.
  gloves: {
    anchor: ['hand.main', 'hand.off'], at: [0, 0, 0], mark: [-3.2, 0],
    svg: (b = slot('body', '#7a5534'), d = slot('detail', '#5e3f25')) =>
      rect(-4.6, -2.3, 3.4, 4.6, d) + circle(0, 0, 2.6, b),
  },
  // A steel gauntlet: a flared cuff over the sleeve and a blocky fist.
  gauntlets: {
    anchor: ['hand.main', 'hand.off'], at: [0, 0, 0], mark: [-4, 0],
    svg: (b = slot('body', '#aeb2ba'), a = slot('accent', '#7e828a')) =>
      poly('-6.4,-3.2 -2,-2.4 -2,2.4 -6.4,3.2', a) + rect(-2.4, -2.4, 4.8, 4.8, b),
  },
  // Cloth or leather trousers to the ankle, with a cuff at the top.
  leggings: {
    anchor: ['leg.main', 'leg.off'], at: [0, 0, 90], mark: [0, -3.4],
    svg: (b = slot('body', '#6a4a2e'), d = slot('detail', '#4e3520')) =>
      rect(-2.6, -5.8, 5.2, 4.4, b) + rect(-2.6, -5.8, 5.2, 1.6, d),
  },
  // Mail: the same leg in ringed steel, one row of rings down it.
  chausses: {
    anchor: ['leg.main', 'leg.off'], at: [0, 0, 90], mark: [0, -3.6],
    svg: (b = slot('body', '#9a9ea8'), a = slot('accent', '#6e727c')) =>
      rect(-2.8, -6, 5.6, 4.6, b) + `<polyline points="-1.6,-4 0,-2.4 1.6,-4" fill="none" stroke="${a}"/>`,
  },
  // Plate shin guards: a plate narrowing to the ankle under a rounded knee cop.
  greaves: {
    anchor: ['leg.main', 'leg.off'], at: [0, 0, 90], mark: [0, -3.2],
    svg: (b = slot('body', '#b4b8c0'), a = slot('accent', '#8a8e96')) =>
      poly('-3,-5.6 3,-5.6 2.4,-1.4 -2.4,-1.4', b) + circle(0, -5.6, 2.3, a),
  },
  // A leather boot: an ankle shaft, the foot and a thick sole.
  boots: {
    anchor: ['foot.main', 'foot.off'], at: [0, 0], mark: [0.2, -0.6],
    svg: (b = slot('body', '#7a5a38'), d = slot('detail', '#3e2c1c')) =>
      poly('-2.9,-2.4 2.9,-2.4 2.9,-0.6 5.7,0.6 5.8,2.5 -2.9,2.5', b) + rect(-2.9, 1.3, 8.7, 1.2, d),
  },
  // An iron boot: a heavy shaft, a toe cap and a thick sole.
  'iron-boots': {
    anchor: ['foot.main', 'foot.off'], at: [0, 0], mark: [-0.2, -0.8],
    svg: (b = slot('body', '#8e929a'), a = slot('accent', '#b8bcc4'), d = slot('detail', '#5e626a')) =>
      poly('-3.1,-2.6 3.1,-2.6 3.1,-0.4 5.8,0.7 5.9,2.5 -3.1,2.5', b)
      + poly('3.1,-0.4 5.8,0.7 5.9,2.5 3.1,2.5', a) + rect(-3.1, 1.3, 9, 1.2, d),
  },
};

const WEAPON = { anchor: 'hand.main', at: [0, 0, 0] };
/** A haft from `x1` to `x2`, 2.8 thick. */
const haft = (x1, x2, fill) => rect(x1, -1.4, x2 - x1, 2.8, fill);
const BODY = slot('body', '#9a9ea6');
const ACCENT = slot('accent', '#6a4a2e');
const WOOD = slot('detail', '#7a5a34');
/** A star of `points` spikes about (cx, cy), alternating radius `outer` and `inner`: a spiked ball. */
const star = (cx, cy, points, outer, inner) => Array.from({ length: points * 2 }, (_, i) => {
  const a = (Math.PI * i) / points;
  const r = i % 2 ? inner : outer;
  return `${Math.round((cx + Math.cos(a) * r) * 10) / 10},${Math.round((cy + Math.sin(a) * r) * 10) / 10}`;
}).join(' ');

/** The weapon families: each its own silhouette, so a creature's weapon reads at 32 px. */
const WEAPONS = {
  // An axe: a haft and one crescent blade on top.
  axe: { ...WEAPON, mark: [9.6, -3.2],
    svg: () => haft(-2.5, 9.5, WOOD) + poly('6.2,-1.4 7.6,-6 12.6,-7 12,-2.4 9.8,-1.4', BODY) + rect(4.4, -1.8, 1.2, 3.6, ACCENT) },
  // A great axe: a long haft and a broad blade each side.
  'great-axe': { ...WEAPON, mark: [11.4, 0],
    svg: () => haft(-3.5, 12.5, WOOD) + poly('8,-1.4 9.4,-6.4 14.4,-7.2 13.8,-1.4', BODY) + poly('8,1.4 9.4,6.4 14.4,7.2 13.8,1.4', BODY)
      + rect(5.8, -1.8, 1.2, 3.6, ACCENT) },
  // A spear (and a javelin): a shaft and a leaf-shaped head.
  spear: { ...WEAPON, mark: [12.8, 0],
    svg: () => haft(-4, 11.5, WOOD) + poly('9.8,-2.8 15.2,0 9.8,2.8', BODY) + rect(8.6, -1.9, 1.2, 3.8, ACCENT) },
  // A glaive: a pole with a long single-edged blade curving off the end.
  glaive: { ...WEAPON, mark: [12.2, -1.6],
    svg: () => haft(-3.5, 11, WOOD) + poly('8.6,-1.4 9.8,-5 13.4,-5.4 15.2,-2.6 15.2,0.4 8.6,1.4', BODY) + rect(7.2, -1.8, 1.2, 3.6, ACCENT) },
  // A halberd: a pole with an axe blade, a spike on top and a hook behind.
  halberd: { ...WEAPON, mark: [11.4, -2.6],
    svg: () => haft(-3.5, 13, WOOD) + poly('8,-1.4 9,-6.4 13.4,-5.6 12.4,-1.4', BODY) + poly('12,-1.8 15.2,0 12,1.8', BODY)
      + poly('8.6,1.4 10,4.4 11.6,1.4', BODY) },
  // A pike: a very long pole with a small head.
  pike: { ...WEAPON, mark: [13.8, 0],
    svg: () => haft(-5.5, 13, WOOD) + poly('11.4,-2.2 15.2,0 11.4,2.2', BODY) + rect(10.4, -1.9, 1.1, 3.8, ACCENT) },
  // A quarterstaff: a plain pole shod with iron at each end.
  staff: { ...WEAPON, mark: [5, 0],
    svg: () => haft(-6, 13, WOOD) + rect(-7, -2, 2, 4, ACCENT) + rect(12, -2, 2.4, 4, ACCENT) },
  // A mace: a haft and a flanged head.
  mace: { ...WEAPON, mark: [10.6, 0],
    svg: () => haft(-2.5, 8.5, WOOD) + poly('8,-3.6 10.6,-4.4 13,-3.6 13.8,0 13,3.6 10.6,4.4 8,3.6 7.2,0', BODY)
      + rect(9.8, -1.6, 1.6, 3.2, ACCENT) },
  // A morning star: a haft and a ball bristling with spikes.
  'morning-star': { ...WEAPON, mark: [9.8, 0],
    svg: () => haft(-2.5, 7, WOOD) + poly(star(9.8, 0, 6, 4.4, 2.8), BODY) + circle(9.8, 0, 1.2, ACCENT) },
  // A warhammer: a haft and a block head.
  hammer: { ...WEAPON, mark: [9.6, 0],
    svg: () => haft(-2.5, 8.5, WOOD) + rect(7.2, -4.2, 5.4, 8.4, BODY) + rect(7.2, -1.3, 5.4, 2.6, ACCENT) },
  // A maul: a long haft and a huge block head.
  maul: { ...WEAPON, mark: [12.6, 0],
    svg: () => haft(-3.5, 11.5, WOOD) + rect(9.6, -5.4, 5.6, 10.8, BODY) + rect(9.6, -1.5, 5.6, 3, ACCENT) },
  // A flail: a short haft, a chain of links and a spiked ball swinging beyond.
  flail: { ...WEAPON, mark: [11.4, 1.8],
    svg: () => haft(-2.5, 5, WOOD) + circle(6.6, 0.6, 1.3, ACCENT) + circle(8.6, 1.3, 1.3, ACCENT)
      + poly(star(11.4, 1.8, 6, 3.4, 2.2), BODY) },
  // A great flail: a long haft, a longer chain and two spiked balls.
  'great-flail': { ...WEAPON, mark: [11.6, -3],
    svg: () => haft(-3.5, 6, WOOD) + circle(7.4, 0.6, 1.3, ACCENT) + circle(9.2, 1.6, 1.3, ACCENT)
      + poly(star(11.2, 3.4, 6, 2.9, 1.9), BODY) + poly(star(11.6, -3, 6, 3.3, 2.1), BODY) },
};

/**
 * The quality marks: a small stud on a piece that was made well or badly, at its overlay's `mark`. Crude is a
 * rusty blot, fine a pale silver diamond, masterwork a larger golden one with a bright heart. They are too small
 * for the usual outline stroke, so each is its shape over a slightly larger one in the wearer's outline colour.
 * Painted in their own colours (`qualities` in sprites.json), not the item's.
 */
const edge = (points) => poly(points, OUTLINE);
const diamond = (r) => `0,${-r} ${r},0 0,${r} ${-r},0`;
const QUALITIES = {
  crude: {
    colours: { body: '#b8682e', accent: '#5e2e14' },
    svg: () => edge('-2.8,0.2 -1.3,-2.3 1,-2.5 2.7,-0.7 2.3,1.7 -0.2,2.6')
      + poly('-1.9,0.2 -0.9,-1.5 0.8,-1.6 1.8,-0.5 1.5,1.2 -0.2,1.7', slot('body', '#b8682e'))
      + circle(0.3, 0, 0.7, slot('accent', '#5e2e14')),
  },
  fine: {
    colours: { body: '#cfe3f6', detail: '#ffffff' },
    svg: () => edge(diamond(2.9)) + poly(diamond(2.1), slot('body', '#cfe3f6')) + poly(diamond(0.8), slot('detail', '#ffffff')),
  },
  masterwork: {
    colours: { body: '#f0bd3c', accent: '#b8801c', detail: '#fff2b8' },
    svg: () => edge(diamond(3.9)) + poly(diamond(3.1), slot('body', '#f0bd3c')) + poly(diamond(1.9), slot('accent', '#b8801c'))
      + poly(diamond(0.9), slot('detail', '#fff2b8')),
  },
};

/** The marks of the older overlays (everything but the lantern, hood and chevrons, which no item wears). */
const MARKS = {
  dagger: [5.5, 0], 'short-sword': [7, 0], 'great-club': [9, 0], buckler: [0, 0],
  'leather-cap': [0, -0.8], 'leather-armour': [0.5, -0.4], cloak: [-1, 5],
};

const symbol = (id, inner, wrapped = wrap) => `<symbol id="${id}" viewBox="-16 -16 32 32">${wrapped(inner)}</symbol>`;
const bare = (inner) => `<g stroke="none">${inner}</g>`;

/** overlays.svg with the symbol `id` replaced, or added before the closing tag. */
function withSymbol(text, id, markup) {
  const existing = new RegExp(`<symbol id="${id.replace('.', '\\.')}"[\\s\\S]*?</symbol>`);
  if (existing.test(text)) return text.replace(existing, markup);
  return text.replace('</svg>', `\n${markup}\n</svg>`);
}

const sheetPath = join(root, 'overlays.svg');
const manifestPath = join(root, 'sprites.json');
let sheetText = readFileSync(sheetPath, 'utf8');
const manifest = JSON.parse(readFileSync(manifestPath, 'utf8'));

for (const [name, { anchor, at, mark, svg }] of Object.entries(GEAR)) {
  sheetText = withSymbol(sheetText, `overlay.${name}`, symbol(`overlay.${name}`, svg()));
  manifest.overlays[name] = { symbol: `overlay.${name}`, anchor: anchor.length === 1 ? anchor[0] : anchor, at, mark };
}
for (const [name, { anchor, at, mark, svg }] of Object.entries(WEAPONS)) {
  sheetText = withSymbol(sheetText, `overlay.${name}`, symbol(`overlay.${name}`, svg()));
  manifest.overlays[name] = { symbol: `overlay.${name}`, anchor, at, mark };
}
for (const [name, mark] of Object.entries(MARKS)) manifest.overlays[name] = { ...manifest.overlays[name], mark };
manifest.qualities = {};
for (const [quality, { colours, svg }] of Object.entries(QUALITIES)) {
  sheetText = withSymbol(sheetText, `quality.${quality}`, symbol(`quality.${quality}`, svg(), bare));
  manifest.qualities[quality] = { symbol: `quality.${quality}`, colours };
}
writeFileSync(sheetPath, sheetText);
writeFileSync(manifestPath, `${JSON.stringify(manifest, null, 2)}\n`);
console.log(`wrote ${Object.keys(GEAR).length + Object.keys(WEAPONS).length} overlays and ${Object.keys(QUALITIES).length} quality marks`);
