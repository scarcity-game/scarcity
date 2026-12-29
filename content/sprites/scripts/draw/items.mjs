// Draws items.svg, the pictures of the items that lie on a floor, and their `items` entry in sprites.json:
// `node scripts/draw/items.mjs`. An item's look (docs/creatures.md, "Appearance") names one: gear by the overlay it
// is worn as, so each of those has a picture here too, and anything else by a name of its own.
//
// A worn overlay is a few units across, on a hand or a foot; here the item fills the grid. Long weapons lie along
// the diagonal, their point up right, which is the longest line in the box. `mark` is where the quality mark goes.
import { readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { root } from '../lib.mjs';

const slot = (name, fallback) => `var(--sprite-${name}, ${fallback})`;
const OUTLINE = slot('outline', '#231d17');
const BODY = slot('body', '#a8acb4');
const ACCENT = slot('accent', '#7e828a');
const DETAIL = slot('detail', '#7a5a34');

const poly = (points, fill) => `<polygon points="${points}" fill="${fill}"/>`;
const path = (d, fill) => `<path d="${d}" fill="${fill}"/>`;
const line = (d, stroke, width = 1.5) => `<path d="${d}" fill="none" stroke="${stroke}" stroke-width="${width}"/>`;
const rect = (x, y, width, height, fill) => `<rect x="${x}" y="${y}" width="${width}" height="${height}" fill="${fill}"/>`;
const circle = (cx, cy, r, fill) => `<circle cx="${cx}" cy="${cy}" r="${r}" fill="${fill}"/>`;
const ring = (rx, ry, cy, width) =>
  `<ellipse cx="0" cy="${cy}" rx="${rx}" ry="${ry}" fill="none" stroke="${OUTLINE}" stroke-width="${width + 3}"/>`
  + `<ellipse cx="0" cy="${cy}" rx="${rx}" ry="${ry}" fill="none" stroke="${BODY}" stroke-width="${width}"/>`;
const round = (value) => Math.round(value * 10) / 10;

/** A star of `points` spikes about (cx, cy): a spiked ball. */
const star = (cx, cy, points, outer, inner) => Array.from({ length: points * 2 }, (_, i) => {
  const angle = (Math.PI * i) / points;
  const reach = i % 2 ? inner : outer;
  return `${round(cx + Math.cos(angle) * reach)},${round(cy + Math.sin(angle) * reach)}`;
}).join(' ');

/** Drawn pointing right along the x axis, laid along the diagonal and moved by (dx, dy); `mark` goes with it. */
const long = (mark, inner, [dx, dy] = [0, 0]) => ({
  mark: [round((mark[0] + mark[1]) * Math.SQRT1_2 + dx), round((mark[1] - mark[0]) * Math.SQRT1_2 + dy)],
  svg: `<g transform="translate(${dx} ${dy}) rotate(-45)">${inner}</g>`,
});
const haft = (from, to, thick = 3.4) => rect(from, -thick / 2, to - from, thick, DETAIL);
const sword = (tip, guard) => rect(-15, -1.8, 7, 3.6, DETAIL) + circle(-15.5, 0, 2, ACCENT)
  + poly(`-7,-2.8 ${tip - 5},-2.8 ${tip},0 ${tip - 5},2.8 -7,2.8`, BODY) + line(`M -5 0 L ${tip - 7} 0`, ACCENT)
  + rect(-9, -guard, 3, guard * 2, ACCENT);

const ITEMS = {
  dagger: long([1, 0], rect(-11, -1.8, 7, 3.6, DETAIL) + poly('-3,-3 6,-2.4 12,0 6,2.4 -3,3', BODY) + rect(-5, -5, 2.8, 10, ACCENT)),
  'short-sword': long([4, 0], sword(17, 6)),
  'great-club': long([10, 0], poly('-15,-1.8 -4,-2.4 10,-5.8 15,-4 16,0 15,4 10,5.8 -4,2.4 -15,1.8', BODY)
    + line('M -11 -2 L -11 2 M -8 -2 L -8 2', DETAIL) + line('M 4 -1.5 L 8 -2 M 6 2 L 11 1.5', DETAIL)),
  axe: long([10.5, -7], haft(-15, 13) + path('M 6 -1.7 L 5 -9 C 9 -12 14 -11.5 16 -8.5 L 13 -1.7 Z', BODY) + rect(5, -2.4, 9, 4.8, ACCENT), [0, 3]),
  'great-axe': long([9, 0], haft(-15, 15) + path('M 6 -1.7 L 3.5 -9.5 C 7 -12 12 -12 15 -9.5 L 12 -1.7 Z', BODY)
    + path('M 6 1.7 L 3.5 9.5 C 7 12 12 12 15 9.5 L 12 1.7 Z', BODY) + rect(6, -2.6, 6, 5.2, ACCENT), [-2.4, 2.4]),
  spear: long([12, 0], haft(-18, 9, 3) + poly('7,-1.8 11,-4.2 18.5,0 11,4.2 7,1.8', BODY) + rect(4.5, -2.4, 3, 4.8, ACCENT)),
  glaive: long([10, -3], haft(-18, 6, 3) + path('M 4 -2 L 6 -6 C 11 -8 16 -6 18 -1 L 14 1.8 L 4 1.8 Z', BODY) + rect(2, -2.6, 3, 5.2, ACCENT), [0, 0.6]),
  halberd: long([8, -6], haft(-18, 12, 3) + path('M 4 -1.5 L 3 -8.5 C 6 -10.5 10 -10 12 -8 L 11 -1.5 Z', BODY)
    + poly('5,1.5 7,7.5 10,1.5', BODY) + poly('11,-2.4 18.5,0 11,2.4', BODY) + rect(3, -2.2, 9, 4.4, ACCENT)),
  pike: long([14, 0], haft(-19, 12, 2.8) + poly('10,-3 18.8,0 10,3', BODY) + rect(7, -2.2, 3.4, 4.4, ACCENT)),
  staff: long([0, 0], haft(-17, 17, 3.6) + rect(-18, -2.6, 5, 5.2, ACCENT) + rect(13, -2.6, 5, 5.2, ACCENT)),
  mace: long([9, 0], haft(-15, 5) + poly('4,-3 6,-6.5 12,-6.5 15,-3 15,3 12,6.5 6,6.5 4,3', BODY) + line('M 5 -2.2 L 14 -2.2 M 5 2.2 L 14 2.2', ACCENT)),
  'morning-star': long([8.5, 0], haft(-15, 3) + poly(star(8.5, 0, 8, 8.5, 5), BODY) + circle(8.5, 0, 2.6, ACCENT)),
  hammer: long([9, 0], haft(-15, 13) + rect(5, -8, 8, 16, BODY) + rect(5, -2.4, 8, 4.8, ACCENT)),
  maul: long([9, 0], haft(-15, 14, 3.8) + rect(3.5, -9.5, 11, 19, BODY) + rect(3.5, -3, 11, 6, ACCENT), [-2, 2]),
  flail: { mark: [7, 6], svg: `<g transform="rotate(-60)">${rect(-12, -7.5, 17, 3.4, DETAIL)}</g>` + line('M -3 -8.5 L 2 -10 L 6 -6 L 7 0', OUTLINE, 4.5)
    + line('M -3 -8.5 L 2 -10 L 6 -6 L 7 0', ACCENT, 2) + poly(star(7, 6, 8, 7.5, 4.8), BODY) },
  'great-flail': { mark: [8, 7], svg: `<g transform="rotate(-60)">${rect(-14, -8, 20, 3.6, DETAIL)}</g>`
    + line('M -3 -10 L 4 -10 L 8 -5 L 8 4 M -3 -10 L 1 -5 L 0 5', OUTLINE, 4.5) + line('M -3 -10 L 4 -10 L 8 -5 L 8 4 M -3 -10 L 1 -5 L 0 5', ACCENT, 2)
    + poly(star(-0.5, 8, 7, 5.5, 3.4), BODY) + poly(star(8, 7, 7, 6.2, 3.8), BODY) },
  buckler: { mark: [0, 0], svg: circle(0, 0, 13, ACCENT) + circle(0, 0, 10, BODY) + line('M 0 -9 L 0 9 M -9 0 L 9 0', ACCENT, 2) + circle(0, 0, 3.6, ACCENT) },
  'leather-cap': { mark: [0, -3], svg: path('M -11 4 C -11 -13 11 -13 11 4 Z', BODY) + path('M -13.5 3 L 13.5 3 L 13.5 8 L -13.5 8 Z', DETAIL) + line('M 0 -8 L 0 2.5', DETAIL) },
  'leather-armour': { mark: [0, 0], svg: path('M -5.5 -12 C -3 -8 3 -8 5.5 -12 L 13 -8.5 L 11 -1 L 8 -2 L 8.5 12 L -8.5 12 L -8 -2 L -11 -1 L -13 -8.5 Z', BODY)
    + line('M -8 6 L 8 6', OUTLINE, 3) + line('M 0 -8 L 0 4', OUTLINE) },
  cloak: { mark: [0, -8], svg: path('M -5 -12 L 5 -12 C 8 -4 11 5 13 12 C 8 9.5 5 13 0 11 C -5 13 -8 9.5 -13 12 C -11 5 -8 -4 -5 -12 Z', BODY)
    + line('M -3.5 -3 C -4 2 -5 6 -6 9 M 3.5 -3 C 4 2 5 6 6 9', OUTLINE) },
  gloves: { mark: [-2, 2], svg: path('M -8 12 L -8 -1 L -10 -7 L -6.5 -8 L -5 -4 L -4.5 -12 L 6.5 -12 L 7 0 L 5 12 Z', BODY) + rect(-9, 7, 15, 5.5, DETAIL) + line('M -1 -11 L -1 -4 M 3 -11 L 3 -4', DETAIL) },
  gauntlets: { mark: [-1, 1], svg: path('M -7 7 L -7 -1 L -10 -7 L -6.5 -8.5 L -5 -4 L -4.5 -12 L 6.5 -12 L 7 0 L 6 7 Z', BODY)
    + poly('-7,4 6,4 10,13 -11,13', ACCENT) + line('M -4 -5 L 6.5 -5 M -1 -11 L -1 -6 M 3 -11 L 3 -6', ACCENT) },
  leggings: { mark: [0, -5], svg: path('M -8 -9 L 8 -9 L 9.5 12.5 L 2.5 12.5 L 0 -1 L -2.5 12.5 L -9.5 12.5 Z', BODY) + rect(-8.5, -12.5, 17, 4.5, DETAIL) },
  chausses: { mark: [0, -5], svg: path('M -8 -9 L 8 -9 L 9.5 12.5 L 2.5 12.5 L 0 -1 L -2.5 12.5 L -9.5 12.5 Z', BODY) + rect(-8.5, -12.5, 17, 4.5, ACCENT)
    + line('M -7 1 L -5 3 L -3 1 M 3 1 L 5 3 L 7 1 M -7.5 7 L -5.5 9 L -3.5 7 M 3.5 7 L 5.5 9 L 7.5 7', ACCENT) },
  greaves: { mark: [-6, 2], svg: [-6, 6].map((x) => poly(`${x - 5},-6 ${x + 5},-6 ${x + 3.5},12.5 ${x - 3.5},12.5`, BODY) + circle(x, -7.5, 4.6, ACCENT)).join('') },
  boots: { mark: [-3, -4], svg: path('M -8 -12 L 3 -12 L 3 1 C 8 1 12.5 3 12.5 8 L -8 8 Z', BODY) + rect(-9, 7.5, 22, 4, DETAIL) + line('M -7.5 -7.5 L 2.5 -7.5', DETAIL) },
  'iron-boots': { mark: [-3, -3], svg: path('M -8 -9 L 3 -9 L 3 1 L -8 1 Z', BODY) + path('M -8 0 L 3 0 C 8 0 12.5 3 12.5 8 L -8 8 Z', BODY)
    + path('M 6 1.5 C 10 2.5 12.5 5 12.5 8 L 6 8 Z', ACCENT) + rect(-9, -12.5, 13, 4.5, ACCENT) + rect(-9, 7.5, 22, 4.5, DETAIL) },
  barding: { mark: [0, -4], svg: path('M -13 -6 C -6 -9.5 6 -9.5 13 -6 L 13 9 L 7 11.5 L 0 9 L -7 11.5 L -13 9 Z', BODY) + line('M -12 3 L 12 3', DETAIL, 2.5) + line('M -5 -7 L -5 9 M 5 -7 L 5 9', DETAIL) },
  collar: { mark: [0, 6], svg: [[-11.5, 0, -15, 3], [-7.5, 5.5, -10, 10], [0, 8, 0, 13.5], [7.5, 5.5, 10, 10], [11.5, 0, 15, 3]]
    .map(([x, y, tx, ty]) => poly(`${x - 2.5},${y} ${tx},${ty} ${x + 2.5},${y}`, ACCENT)).join('') + ring(10, 6.5, 0, 3) },
  amulet: { mark: [0, 6], svg: ring(8, 8, -5, 1.5) + poly('0,0 6,6 0,13.5 -6,6', ACCENT) + circle(0, 6.3, 2.3, DETAIL) },
  bracelet: { mark: [0, 8], svg: ring(10.5, 8, 0, 4) + circle(-6, 6.6, 1.4, ACCENT) + circle(0, 8, 1.4, ACCENT) + circle(6, 6.6, 1.4, ACCENT) },
  ring: { mark: [0, -8], svg: ring(7.5, 7.5, 4, 3) + poly('-5,-9 -2.5,-12.5 2.5,-12.5 5,-9 0,-2.5', ACCENT) },
  flask: { mark: [0, 5], svg: path('M -3 -7 L 3 -7 L 3 -2.5 C 13 1 12 13 4 13 L -4 13 C -12 13 -13 1 -3 -2.5 Z', ACCENT)
    + path('M -8 4 L 8 4 C 9 9 7 11 3.5 11 L -3.5 11 C -7 11 -9 9 -8 4 Z', BODY) + rect(-4.2, -13, 8.4, 6, DETAIL) },
  quintessence: { mark: [0, 0], svg: `<circle cx="0" cy="0" r="14.5" fill="${ACCENT}" fill-opacity="0.35" stroke="none"/>`
    + poly('0,-12.5 8,-4 8,4 0,12.5 -8,4 -8,-4', BODY) + poly('0,-12.5 3,-3 0,12.5 -3,-3', ACCENT) + path('M -8 -4 L -3 -3 L 3 -3 L 8 -4', 'none') },
  dart: long([5, 0], rect(-6, -1.2, 14, 2.4, DETAIL) + poly('6,-2.6 14,0 6,2.6', BODY) + poly('-5,0 -9,-5 -14,-5 -11,0 -14,5 -9,5', ACCENT)),
  rock: { mark: [0, 2], svg: poly('12,-3 13,5 6,11 -6,11 -13,6 -11,-5 -3,-11 7,-10', BODY) + poly('-8,-4 -2,-8.5 5,-7.5 -3,-1.5', ACCENT) + line('M 2 3 L 6 6 L 5 9', OUTLINE) },
  pebble: { mark: [0, 0], svg: poly('8,-4 9,2 4,7 -4,7 -9,3 -7,-4 -1,-7 5,-7', BODY) + poly('-6,-3 -1,-5.5 3,-5 -2,-1', ACCENT) },
  rubble: { mark: [0, 0], svg: poly('-13,9 -11,2 -5,0 -1,4 -1,10 -6,11', BODY) + poly('1,11 0,4 6,0 12,3 13,9 8,11', DETAIL) + poly('-6,1 -4,-7 3,-9 7,-3 5,2 0,4', BODY) + poly('-3,-5 2,-7 4,-3 -1,-2', ACCENT) },
};

const wrap = (inner) => `<g stroke="${OUTLINE}" stroke-width="1.5" stroke-linejoin="round" stroke-linecap="round">${inner}</g>`;
const symbols = Object.entries(ITEMS).map(([name, { svg }]) => `<symbol id="item.${name}" viewBox="-16 -16 32 32">${wrap(svg)}</symbol>`);
writeFileSync(join(root, 'items.svg'), `<svg xmlns="http://www.w3.org/2000/svg" viewBox="-16 -16 32 32">\n${symbols.join('\n')}\n</svg>\n`);

const manifestPath = join(root, 'sprites.json');
const manifest = JSON.parse(readFileSync(manifestPath, 'utf8'));
manifest.items = Object.fromEntries(Object.entries(ITEMS).map(([name, { mark }]) => [name, { symbol: `item.${name}`, mark }]));
writeFileSync(manifestPath, `${JSON.stringify(manifest, null, 2)}\n`);
console.log(`wrote ${symbols.length} item pictures`);
