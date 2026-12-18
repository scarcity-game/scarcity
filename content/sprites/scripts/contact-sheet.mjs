// Writes docs/contact-sheet.svg: every appearance (and each unused category's sample), every frame, on dark and light ground.
// Render it with `rsvg-convert -z 1 docs/contact-sheet.svg -o docs/contact-sheet.png`.
import { writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { loadAppearances, loadManifest, loadSheets, symbolBodies, composeFrame, root, shownAppearances, remainsLook, stainLook } from './lib.mjs';

const CELL = 72;
const LABEL = 120;
const SMALL = 60;
const REMAINS_STATES = new Set(['dead', 'bones']);
const GROUNDS = [{ name: 'dark', bg: '#16130f', fg: '#d8cfc0' }, { name: 'light', bg: '#d9d2c3', fg: '#2a241d' }];

const manifest = loadManifest();
const bodies = symbolBodies(loadSheets(manifest));

/** One frame as the client draws it (overlays at their anchors, the effect icon when acted upon). */
function sprite(appearance, state, i, x, y, px, effect) {
  const inner = composeFrame(manifest, bodies, appearance.category, state, i, appearance, effect);
  return `<g transform="translate(${x},${y}) scale(${px / 32})">${inner}</g>`;
}

function row(proto, appearance, y, ground) {
  const category = manifest.categories[appearance.category];
  const living = Object.entries(category.states).filter(([state]) => !REMAINS_STATES.has(state));
  const frames = living.flatMap(([state, s]) => s.frames.map((_, i) => ({ state, i, look: appearance })));
  // Then the remains, each stage in its own tint: every pose of a fresh corpse, of a rotten one, and of the bones.
  for (const stage of Object.keys(manifest.remains)) {
    const remains = remainsLook(manifest, appearance, stage);
    if (remains) category.states[remains.state].frames.forEach((_, i) => frames.push({ state: remains.state, i, look: remains.appearance }));
  }
  const firstState = Object.keys(category.states)[0];
  let out = `<text x="8" y="${y + 40}" fill="${ground.fg}" font-family="sans-serif" font-size="13">${proto}</text>`;
  out += sprite(appearance, firstState, 0, LABEL + 8, y + 28, 16) + sprite(appearance, firstState, 0, LABEL + 40, y + 36, 32);
  // The two acted-upon frames show both effect kinds: physical, then magic.
  frames.forEach(({ state, i, look }, n) => {
    const effect = state === 'acted-upon' && i === 1 ? 'magic' : 'physical';
    out += sprite(look, state, i, LABEL + SMALL + 40 + n * CELL, y + CELL / 2, 64, effect);
  });
  return out;
}

/** A blood colour's stains: every splat at each stage, at the stage's opacity. */
function stainRow(bloodColor, y, ground) {
  const { category } = manifest.stains;
  let out = `<text x="8" y="${y + 40}" fill="${ground.fg}" font-family="sans-serif" font-size="13">${bloodColor} blood</text>`;
  let n = 0;
  for (const stage of Object.keys(manifest.stains.stages)) {
    const { appearance, opacity } = stainLook(manifest, bloodColor, stage);
    manifest.categories[category].states.splat.frames.forEach((_, i) => {
      out += `<g opacity="${opacity}">${sprite(appearance, 'splat', i, LABEL + SMALL + 40 + n * CELL, y + CELL / 2, 64)}</g>`;
      n += 1;
    });
  }
  return out;
}

const protos = shownAppearances(manifest, loadAppearances());
const bloods = Object.keys(manifest.stains.bloodColors);
const rows = protos.length + bloods.length;
const width = LABEL + SMALL + 20 + 19 * CELL;
const height = GROUNDS.length * (rows * CELL + 30);
let body = '';
GROUNDS.forEach((ground, g) => {
  const top = g * (rows * CELL + 30);
  body += `<rect x="0" y="${top}" width="${width}" height="${rows * CELL + 30}" fill="${ground.bg}"/>`;
  body += `<text x="8" y="${top + 20}" fill="${ground.fg}" font-family="sans-serif" font-size="12">${ground.name} ground: 16 px, 32 px, then every frame at 64 px (idle, moving, acting, acted-upon: hit by a physical effect, then a magic one; then the remains: corpse, rotten corpse, bones; and each blood colour's splats: fresh, dried, stain)</text>`;
  protos.forEach(([proto, appearance], i) => {
    body += row(proto, appearance, top + 30 + i * CELL, ground);
  });
  bloods.forEach((blood, i) => {
    body += stainRow(blood, top + 30 + (protos.length + i) * CELL, ground);
  });
});
const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}">${body}</svg>\n`;
writeFileSync(join(root, 'docs/contact-sheet.svg'), svg);
console.log(`wrote docs/contact-sheet.svg (${width} x ${height})`);
