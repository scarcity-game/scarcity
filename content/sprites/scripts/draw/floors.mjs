// floors: the floor textures (docs/areas.md, "Floors"), one seamless tile each: patterns/floor-<name>.svg and its
// sprites.json entries, and docs/floors.png to see the seams. `node scripts/draw/floors.mjs` (needs rsvg-convert).
// Quieter than the wall patterns, so that what stands on a floor reads: the parts of a tile are close in tone.
import { execFileSync } from 'node:child_process';
import { readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { root } from '../lib.mjs';
import { random } from './kit.mjs';
import { TILE, blobs, painter, plates, scatter, tileSheet, tileSymbol, withFallbacks } from './tile.mjs';

const FLOORS = {
  dirt: {
    seed: 11, colours: { body: '#7a5c41', detail: '#6a4f37', accent: '#957657', outline: '#54402e' },
    description: 'Trodden earth with pebbles.',
    draw: (rng, group) => [group('detail', blobs(rng, 9, 17, 8)), group('outline', blobs(rng, 16, 9, 1.5, 6), 0.7), group('accent', blobs(rng, 15, 10, 1.7, 6))],
  },
  clay: {
    seed: 5, colours: { body: '#9c5a40', detail: '#8d4f38', accent: '#a9674b', outline: '#6d3a29' },
    description: 'Dried clay, cracked into plates.',
    ground: 'outline',
    draw: (rng, group) => {
      const all = plates(scatter(rng, 19, 11), 1.3);
      return ['body', 'detail', 'accent'].map((slot, i) => group(slot, all.filter((_, at) => at % 3 === i)));
    },
  },
  sand: {
    seed: 23, colours: { body: '#b39a62', detail: '#a38a54', accent: '#c4ac76', outline: '#8a7445' },
    description: 'Drifted sand in ripples.',
    draw: (rng, group) => {
      const ripple = (y, thick, phase) => {
        const edge = Array.from({ length: 17 }, (_, i) => i * 4);
        const wave = (x) => 2.2 * Math.sin((2 * Math.PI * x) / TILE + phase) + 0.9 * Math.sin((4 * Math.PI * x) / TILE + 2 * phase);
        // In quads, as the cut keeps only convex shapes whole.
        return edge.slice(0, -1).map((x) => [[x, y + wave(x)], [x + 4, y + wave(x + 4)], [x + 4, y + wave(x + 4) + thick], [x, y + wave(x) + thick]]);
      };
      const rows = Array.from({ length: 6 }, (_, i) => [(i * TILE) / 6 + 2 * rng(), 0.7 * Math.sin(i) + rng()]);
      return [group('detail', rows.flatMap(([y, phase]) => ripple(y, 2.4, phase))), group('accent', rows.flatMap(([y, phase]) => ripple(y + 2.4, 1.5, phase))), group('outline', blobs(rng, 12, 11, 0.8, 5), 0.6)];
    },
  },
  moss: {
    seed: 42, colours: { body: '#61763f', detail: '#536735', accent: '#768c4d', outline: '#414f2a' },
    description: 'Damp ground under moss.',
    draw: (rng, group) => [group('detail', blobs(rng, 12, 14, 7, 9, 0.9)), group('accent', blobs(rng, 22, 9, 3, 8, 0.9)), group('outline', blobs(rng, 20, 9, 1.1, 5), 0.7)],
  },
  flagstone: {
    seed: 8, colours: { body: '#5d6f82', detail: '#536476', accent: '#697c90', outline: '#3a4754' },
    description: 'Worn slabs, fitted together.',
    ground: 'outline',
    draw: (rng, group) => {
      const slabs = [];
      let y = 0;
      for (const height of [17, 13, 19, 15]) {
        let x = rng() * TILE;
        for (const width of rng() < 0.5 ? [25, 17, 22] : [19, 27, 18]) {
          const j = () => 0.7 + 0.5 * rng();
          slabs.push([[x + j(), y + j()], [x + width - j(), y + j()], [x + width - j(), y + height - j()], [x + j(), y + height - j()]]);
          x += width;
        }
        y += height;
      }
      return [...['body', 'detail', 'accent'].map((slot, i) => group(slot, slabs.filter((_, at) => at % 3 === i))), group('outline', blobs(rng, 9, 14, 0.9, 5), 0.5)];
    },
  },
  rock: {
    seed: 31, colours: { body: '#372f2a', detail: '#2f2824', accent: '#40372f', outline: '#211b17' },
    description: 'Dark bare rock, uneven and cracked.',
    draw: (rng, group) => {
      const slopes = plates(scatter(rng, 13, 13), 0);
      // A crack runs from a spot in three thin spikes.
      const cracks = scatter(rng, 5, 22).flatMap(([x, y]) => {
        const turn = rng() * 2 * Math.PI;
        return [0, 1, 2].map((i) => {
          const [a, long] = [turn + i * 2.1 + rng() * 0.6, 5 + 8 * rng()];
          return [[x - 0.7 * Math.sin(a), y + 0.7 * Math.cos(a)], [x + 0.7 * Math.sin(a), y - 0.7 * Math.cos(a)], [x + long * Math.cos(a), y + long * Math.sin(a)]];
        });
      });
      return [group('detail', slopes.filter((_, at) => at % 3 === 0)), group('accent', slopes.filter((_, at) => at % 3 === 1), 0.7),
        group('detail', blobs(rng, 12, 13, 4, 6), 0.7), group('accent', blobs(rng, 12, 12, 2.6, 5), 0.8), group('outline', cracks, 0.8)];
    },
  },
  soil: {
    seed: 17, colours: { body: '#3b2c1e', detail: '#33261a', accent: '#483726', outline: '#241910' },
    description: 'Dark packed soil, with crumbs in it.',
    draw: (rng, group) => [group('detail', blobs(rng, 10, 16, 8, 9)), group('accent', blobs(rng, 7, 19, 5, 8), 0.4),
      group('outline', blobs(rng, 22, 8, 1.2, 5), 0.6), group('accent', blobs(rng, 26, 7, 1, 5))],
  },
};

const manifestFile = join(root, 'sprites.json');
const manifest = JSON.parse(readFileSync(manifestFile, 'utf8'));
const symbols = [];
for (const [name, floor] of Object.entries(FLOORS)) {
  const symbol = tileSymbol(`floor-${name}`, floor.colours, floor.ground ?? 'body', floor.draw(random(floor.seed), painter(floor.colours)));
  writeFileSync(join(root, `patterns/floor-${name}.svg`), tileSheet(symbol));
  symbols.push(symbol);
  manifest.patterns[`floor-${name}`] = { file: `patterns/floor-${name}.svg`, tile: TILE, metres: 3.2, fallbackColor: floor.colours.body, description: floor.description };
}
manifest.floors = Object.fromEntries(Object.keys(FLOORS).map((name) => [name, `floor-${name}`]));
writeFileSync(manifestFile, `${JSON.stringify(manifest, null, 2)}\n`);

const names = Object.keys(FLOORS);
const uses = names.flatMap((name, i) => [0, 1, 2].flatMap((row) => [0, 1, 2].map((col) =>
  `<use href="#pattern.floor-${name}" x="${20 + i * 210 + col * TILE}" y="${20 + row * TILE}" width="64" height="64"/>`)));
const labels = names.map((name, i) => `<text x="${20 + i * 210}" y="234" fill="#ddd" font-family="sans-serif" font-size="14">${name}</text>`);
const sheet = `<svg xmlns="http://www.w3.org/2000/svg" width="${names.length * 210 + 20}" height="250"><rect width="100%" height="100%" fill="#14110d"/><defs>${symbols.join('')}</defs>${uses.join('')}${labels.join('')}</svg>`;
execFileSync('rsvg-convert', ['-o', join(root, 'docs/floors.png')], { input: withFallbacks(sheet) });
