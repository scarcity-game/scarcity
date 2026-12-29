// Draws the scenery (docs/areas.md, "Scenery"), a static category each, and their entries in sprites.json:
// `node scripts/draw/scenery.mjs`. What has a `direction` the client turns to it, so it is drawn pointing right: a lamp
// or a banner has its wall to the left, and lichen and reeds look as good any way round.
import { readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { root } from '../lib.mjs';

const slot = (name, fallback) => `var(--sprite-${name}, ${fallback})`;
const OUTLINE = slot('outline', '#231d17');
const wrap = (inner) => `<g stroke="${OUTLINE}" stroke-width="1.5" stroke-linejoin="round" stroke-linecap="round">${inner}</g>`;
const poly = (points, fill) => `<polygon points="${points}" fill="${fill}"/>`;
const circle = (cx, cy, r, fill, more = '') => `<circle cx="${cx}" cy="${cy}" r="${r}" fill="${fill}"${more}/>`;
const rect = (x, y, width, height, fill) => `<rect x="${x}" y="${y}" width="${width}" height="${height}" fill="${fill}"/>`;

function lamp({ body, accent, detail }) {
  const glow = (r, opacity) => circle(3, 0, r, accent, ` fill-opacity="${opacity}" stroke="none"`);
  return glow(12.8, 0.3) + glow(8.6, 0.45) + rect(-6, -5, 3, 10, body) + rect(-3, -1.3, 4, 2.6, body)
    + poly('0,-4 5,-5.4 9.4,0 5,5.4 0,4', detail) + circle(3.8, 0, 3, accent, ' stroke="none"');
}

function lichen({ body, accent, detail }) {
  // Lobes that run into each other, over the same a little larger: one crusty edge round them all.
  const lobes = [[-6, -5, 5], [-1, -8, 3.6], [-10, -1, 3.2], [-3, 0, 4.6], [3, 3, 5], [8.5, 5.5, 3.6], [3.5, 9, 3.4], [7, -1, 3], [9.5, -9, 2.6], [-8.5, 8.5, 3]];
  const layer = (more, fill, shown = lobes) => `<g fill="${fill}">${shown.map(([x, y, r]) => `<circle cx="${x}" cy="${y}" r="${Math.round((r + more) * 10) / 10}"/>`).join('')}</g>`;
  return `<g stroke="none">${layer(1.3, OUTLINE)}${layer(0, body)}${layer(-2, accent, lobes.slice(0, 7))}${layer(-3.4, detail, lobes.filter(([, , r]) => r > 4.4))}</g>`;
}

function statue({ body, accent, detail }) {
  return rect(-9, 10.5, 18, 4, detail) + rect(-7, 7, 14, 4, body)
    + poly('-5,7.5 -6,-2 -4,-6 4,-6 6,-2 5,7.5', body) + poly('-6,-2 -9,3 -7,4.5 -4.5,0.5', body)
    + rect(8, -12, 2, 19, detail) + poly('6,-2 9.6,-3 9.8,-0.6 5.4,1.5', body)
    + circle(0, -9.5, 4, body) + `<path d="M -3 -5 L -1.5 6.5 M 1 -5 L 1.5 6.5" fill="none" stroke="${detail}"/>`
    + `<path d="M -2.4 -10.6 Q -1.8 -12 0.2 -12.2" fill="none" stroke="${accent}"/>`;
}

function gravestone({ body, accent, detail }) {
  return `<ellipse cx="0" cy="11.5" rx="11.5" ry="2.8" fill="${detail}"/>`
    + `<path d="M -8 11 L -8 -4 C -8 -13.5 8 -13.5 8 -4 L 8 11 Z" fill="${body}"/>`
    + `<path d="M 0 -7.5 L 0 2.5 M -3.6 -4 L 3.6 -4 M -4 6.5 L 4 6.5" fill="none" stroke="${detail}" stroke-width="2"/>`
    + `<path d="M -5.6 -3 C -5.6 -7 -3.6 -9 -1.4 -9.4" fill="none" stroke="${accent}"/>`;
}

function stalagmite({ body, accent, detail }) {
  return poly('-13,12 -8.6,0 -4.5,12', detail) + poly('4,12 8.8,-3 13,12', detail) + poly('-7,13 -0.8,-13.5 7,13', body)
    + `<path d="M -4 5 C -2 6.5 1.5 6.5 4.4 4.6 M -2.4 -2 C -1 -1 1 -1 2.4 -2.4" fill="none" stroke="${detail}"/>`
    + `<path d="M -1.6 -7 L -4.4 8.6" fill="none" stroke="${accent}"/>`;
}

function brazier({ body, accent, detail }) {
  return `<g stroke="none">${circle(0, -3, 12.6, accent, ' fill-opacity="0.3"')}</g>`
    + `<path d="M -5 5 L -8.5 13 M 5 5 L 8.5 13 M 0 6 L 0 13.5" fill="none" stroke-width="2.6"/>`
    + `<path d="M -6.5 -0.5 C -8 -6 -3.4 -7 -4 -12 C 0 -10 0.6 -8 1 -13.5 C 4.6 -10 7.8 -6 6.5 -0.5 Z" fill="${detail}"/>`
    + `<path d="M -3 -0.5 C -3.4 -4 -0.4 -4.4 0.4 -8 C 2.6 -5.6 3.6 -3 3 -0.5 Z" fill="${accent}" stroke="none"/>`
    + `<path d="M -10 -1 L 10 -1 C 9 5 5 7.5 0 7.5 C -5 7.5 -9 5 -10 -1 Z" fill="${body}"/>`;
}

// Seen from the floor, it hangs from a pole along the wall to its left, its foot towards the room.
function banner({ body, accent, detail }) {
  return rect(-9, -11, 3.4, 22, detail) + poly('-6,-8.5 9,-8.5 5,-4.2 9,0 5,4.2 9,8.5 -6,8.5', body)
    + `<path d="M -3.4 -8.5 L -3.4 8.5" fill="none" stroke="${accent}"/>` + poly('-0.8,0 1.6,-3.4 4,0 1.6,3.4', accent);
}

function reeds({ body, accent, detail }) {
  const stems = [[-9, 11, -11, -5], [-4.5, 12, -4, -10], [0.5, 11, 3, -6], [5, 12, 7.5, -11], [9.5, 11, 12, -3]];
  const stem = ([x1, y1, x2, y2], colour, width) => `<path d="M ${x1} ${y1} Q ${x1} ${(y1 + y2) / 2} ${x2} ${y2}" fill="none" stroke="${colour}" stroke-width="${width}"/>`;
  const leaf = (x, tip) => `<path d="M ${x} 12 Q ${x} 3 ${tip} -1 Q ${x + 2} 5 ${x + 2.2} 12 Z" fill="${accent}"/>`;
  return stems.map((each) => stem(each, OUTLINE, 3.6)).join('') + stems.map((each) => stem(each, body, 1.8)).join('')
    + leaf(-7.5, -13) + leaf(2, -1.5) + leaf(6.5, 12.5)
    + stems.filter((_, index) => index % 2 === 1).map(([, , x, y]) => `<ellipse cx="${x}" cy="${y}" rx="1.9" ry="4" fill="${detail}"/>`).join('');
}

function tree({ body, accent, detail }) {
  const crown = [[-6, -4, 6.5], [6, -4, 6.5], [0, -8.5, 6], [0, -1, 6.5]];
  return poly('-2.6,3 -3.4,14 3.4,14 2.6,3', detail) + crown.map(([x, y, r]) => circle(x, y, r, body)).join('')
    + `<g stroke="none">${crown.map(([x, y, r]) => circle(x, y, r - 0.7, body)).join('')}${circle(-6, -7, 2.2, accent)}${circle(1, -11, 2, accent)}${circle(6, -7.5, 1.8, accent)}${circle(-1, -4, 1.8, accent)}</g>`;
}

function giantMushroom({ body, accent, detail }) {
  return `<path d="M -3.6 0 C -3 6 -4.6 9 -5 13 L 5 13 C 4.6 9 3 6 3.6 0 Z" fill="${accent}"/>`
    + `<path d="M -13 1.5 C -12.5 -9 -6 -13 0 -13 C 6 -13 12.5 -9 13 1.5 C 7 4.4 -7 4.4 -13 1.5 Z" fill="${body}"/>`
    + `<g stroke="none">${circle(-6.4, -4, 2.2, accent)}${circle(1, -8.6, 1.9, accent)}${circle(6.8, -3.2, 2.4, accent)}${circle(0, -2, 1.4, accent)}</g>`
    + `<path d="M -2 7 L -2.6 11 M 1.6 6.6 L 2 11" fill="none" stroke="${detail}"/>`;
}

function bookcase({ body, accent, detail }) {
  const books = (y, widths) => {
    let x = -9.4;
    return widths.map((width, index) => {
      const book = rect(x, y + (index % 3 ? 0 : 1.2), width, 6 - (index % 3 ? 0 : 1.2), [accent, detail, body][index % 3]);
      x += width;
      return book;
    }).join('');
  };
  return rect(-12, -13.5, 24, 27, body) + rect(-9.8, -11.6, 19.6, 6.8, OUTLINE) + rect(-9.8, -3, 19.6, 6.8, OUTLINE) + rect(-9.8, 5.4, 19.6, 6.4, OUTLINE)
    + `<g>${books(-10.8, [4.2, 5, 4, 5])}${books(-2.2, [5, 4, 4.6])}${books(5.8, [4, 4.8, 4.4, 5])}</g>`;
}

function hotPool({ body, accent, detail }) {
  return `<path d="M -13 1 C -14 -7 -6 -10 1 -9 C 9 -11 14 -4 13 2 C 14 9 6 12 -1 11 C -9 13 -14 8 -13 1 Z" fill="${detail}"/>`
    + `<path d="M -10.4 1 C -11 -5 -5 -7.4 1 -6.6 C 7.6 -8 11 -3 10.4 2 C 11 7 5 9.2 -1 8.4 C -7.4 10 -11 6.4 -10.4 1 Z" fill="${body}"/>`
    + `<path d="M -6 -1 Q -4 -3 -2 -1 Q 0 1 2 -1 M 0 4.4 Q 2 2.4 4 4.4 Q 6 6.4 8 4.4" fill="none" stroke="${accent}"/>`
    + `<g stroke="none">${circle(-5, 5, 1.5, accent)}${circle(5.4, -2.6, 1.2, accent)}</g>`;
}

function lava({ body, accent, detail }) {
  return `<path d="M -13 2 C -14 -6 -7 -11 0 -9 C 8 -12 14 -5 13 1 C 14 8 7 12 0 10 C -8 13 -13 9 -13 2 Z" fill="${body}"/>`
    + `<path d="M -10 5 C -6 1 -5 -3 -1 -6 M -1 6 C 1 2 6 3 9.6 -3" fill="none" stroke="${accent}" stroke-width="2.2"/>`
    + poly('-10.6,-2 -7.6,-6.6 -4.4,-5.4 -7,-0.6', detail) + poly('0.6,-1 3.6,-6.4 7.4,-5.4 5,-0.4', detail) + poly('-6.6,7 -4,2.4 -1.6,3 -3,8', detail) + poly('4,7.4 8.6,3.4 9.6,5.6 7,8', detail);
}

function oreCart({ body, accent, detail }) {
  return poly('-10,-4 -7,-9.5 -2,-7.6 1.6,-11 6,-8 10,-4', accent) + poly('-12.4,-4.6 12.4,-4.6 9.4,7 -9.4,7', body)
    + rect(-13.2, -6, 26.4, 3, detail) + `<path d="M -5 -3 L -4 7 M 5 -3 L 4 7" fill="none"/>`
    + [-6, 6].map((x) => circle(x, 9.4, 3.8, detail) + circle(x, 9.4, 1.2, body)).join('');
}

function sarcophagus({ body, accent, detail }) {
  return poly('-13.5,-6 -11,-8.6 11,-8.6 13.5,-6 13.5,8.6 -13.5,8.6', detail) + poly('-11.6,-5.6 -8,-7 9,-7 11.6,-5.6 11.6,4.6 -11.6,4.6', body)
    + circle(-7.2, -1, 2.6, accent) + poly('-4.4,-3 5,-3.4 9,-2 9,0 5,1.4 -4.4,1', accent) + `<path d="M -1.6 -3 L -1.6 1" fill="none" stroke="${detail}"/>`;
}

const GENERIC = {
  body: { paints: 'the main mass', large: true },
  accent: { paints: 'the bright bit' },
  detail: { paints: 'shade or a second colour' },
  outline: { paints: 'the dark edge' },
};
const SCENERY = {
  lamp: { draw: lamp, fallbackColor: '#e8b34a' },
  lichen: { draw: lichen, fallbackColor: '#7f9a5a' },
  statue: { draw: statue, fallbackColor: '#9a958c' },
  gravestone: { draw: gravestone, fallbackColor: '#8b8f94' },
  stalagmite: { draw: stalagmite, fallbackColor: '#a3937a' },
  brazier: { draw: brazier, fallbackColor: '#e0762a' },
  banner: { draw: banner, fallbackColor: '#8a2a2a' },
  reeds: { draw: reeds, fallbackColor: '#6f8a42' },
  tree: { draw: tree, fallbackColor: '#5f7a3a' },
  'giant-mushroom': { draw: giantMushroom, fallbackColor: '#b06a5a' },
  bookcase: { draw: bookcase, fallbackColor: '#6a4a2a' },
  'hot-pool': { draw: hotPool, fallbackColor: '#4a98a8' },
  lava: { draw: lava, fallbackColor: '#d8481a' },
  'ore-cart': { draw: oreCart, fallbackColor: '#5a5e64' },
  sarcophagus: { draw: sarcophagus, fallbackColor: '#a8a294' },
};

const manifestPath = join(root, 'sprites.json');
const manifest = JSON.parse(readFileSync(manifestPath, 'utf8'));
for (const [name, { draw, fallbackColor }] of Object.entries(SCENERY)) {
  const fills = { body: slot('body', fallbackColor), accent: slot('accent', '#d8c890'), detail: slot('detail', '#6a655c') };
  const file = `categories/${name}.svg`;
  writeFileSync(join(root, file), `<svg xmlns="http://www.w3.org/2000/svg" viewBox="-16 -16 32 32">\n<symbol id="${name}.static.0" viewBox="-16 -16 32 32">${wrap(draw(fills))}</symbol>\n</svg>\n`);
  manifest.categories[name] = {
    kind: 'static', file, fallbackColor, slots: GENERIC, states: { static: { frames: [`${name}.static.0`], frameMs: 0 } },
  };
}
writeFileSync(manifestPath, `${JSON.stringify(manifest, null, 2)}\n`);
console.log(`wrote ${Object.keys(SCENERY).length} categories`);
