// Draws the scenery (docs/areas.md, "Scenery"), a static category each, and their entries in sprites.json:
// `node scripts/draw/scenery.mjs`. What has a `direction` the client turns to it, so it is drawn pointing right: a lamp
// has its wall to the left, and lichen looks as good any way round.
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
