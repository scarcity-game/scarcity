// patterns: the natural rock walls, one seamless tile each: patterns/<name>.svg and its sprites.json entry, and
// docs/patterns.png, every wall pattern repeated to see the seams. `node scripts/draw/patterns.mjs` (needs
// rsvg-convert). The other wall patterns have no script; the floors are floors.mjs's.
import { execFileSync } from 'node:child_process';
import { readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { loadSheets, root } from '../lib.mjs';
import { random } from './kit.mjs';
import { TILE, blob, painter, plates, scatter, tileSheet, tileSymbol, withFallbacks } from './tile.mjs';

const middle = (points) => [0, 1].map((axis) => points.reduce((sum, point) => sum + point[axis], 0) / points.length);

/** `points` drawn toward `centre`, to `k` of their distance, and moved by (dx, dy). */
const shrunk = (points, k, [cx, cy], dx = 0, dy = 0) => points.map(([x, y]) => [cx + (x - cx) * k + dx, cy + (y - cy) * k + dy]);

/** `points` with every corner cut off, twice: a convex shape stays convex. */
function rounded(points, times = 2) {
  if (times === 0) return points;
  const mix = (p, q, t) => [p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t];
  return rounded(points.flatMap((p, i) => {
    const q = points[(i + 1) % points.length];
    return [mix(p, q, 0.27), mix(p, q, 0.73)];
  }), times - 1);
}

/** `points` slanted by one tile down for each tile across, so that the tile still repeats, about a middle in the tile. */
function slanted(points) {
  const slant = points.map(([x, y]) => [x, y + x]);
  const down = Math.floor(middle(slant)[1] / TILE) * TILE;
  return slant.map(([x, y]) => [x, y - down]);
}

const PATTERNS = {
  crag: {
    seed: 4, metres: 2.4, colours: { body: '#706a66', detail: '#4f4a48', accent: '#918a83', outline: '#262220' },
    description: 'Jagged rock, all facets and fissures: hard natural walls.',
    ground: 'outline',
    draw: (rng, group) => {
      // Long slanted crags, each rising to a peak off its middle; a facet is as light as it faces the light, up and
      // to the left. The gap between two crags is the fissure.
      const tones = [[], [], [], [], []];
      for (const crag of plates(scatter(rng, 11, 13).map(([x, y]) => [x, y, 9 * rng()]), 0.8).map(slanted)) {
        const [cx, cy] = middle(crag);
        const peak = [cx + (rng() - 0.5) * 6, cy + (rng() - 0.5) * 6];
        crag.forEach((p, i) => {
          const q = crag[(i + 1) % crag.length];
          const facing = Math.atan2((p[1] + q[1]) / 2 - peak[1], (p[0] + q[0]) / 2 - peak[0]);
          const light = Math.cos(facing + 2.2) + (rng() - 0.5) * 0.5;
          tones[Math.max(0, Math.min(4, Math.round(2 + 2 * light)))].push([peak, p, q]);
        });
      }
      const all = tones.flat();
      return [group('body', all), group('detail', tones[0]), group('detail', tones[1], 0.5), group('accent', tones[3], 0.5), group('accent', tones[4])];
    },
  },
  boulders: {
    seed: 12, metres: 2.4, colours: { body: '#7d705e', detail: '#5c5245', accent: '#978973', outline: '#29231c' },
    description: 'Rounded lumps of rock grown together: water-worn natural walls.',
    ground: 'outline',
    draw: (rng, group) => {
      const spots = scatter(rng, 14, 11).map(([x, y], i) => [x, y, i < 4 ? 13 : 7 * rng()]);
      const lumps = plates(spots, 0.2).filter((plate) => plate.length > 2).map((plate) => rounded(plate));
      const lit = lumps.map((lump) => shrunk(lump, 0.82, middle(lump), -0.9, -1.1));
      const shine = lumps.map((lump) => shrunk(lump, 0.42, middle(lump), -2.2, -2.8));
      return [group('detail', lumps), group('body', lit), group('accent', shine, 0.6), group('outline', scatter(rng, 9, 14).map(([x, y]) => blob(rng, x, y, 0.9, 5)), 0.5)];
    },
  },
  strata: {
    seed: 9, metres: 2.4, colours: { body: '#857b6c', detail: '#665d51', accent: '#a0957f', outline: '#332c25' },
    description: 'Rock in uneven, folded layers: natural walls of old sea beds.',
    draw: (rng, group) => {
      const xs = [0, 9, 17, 28, 36, 47, 55];
      const count = 8;
      const fold = (x) => 4 * Math.sin((2 * Math.PI * x) / TILE + 0.8) + 1.6 * Math.sin((4 * Math.PI * x) / TILE + 2.4);
      const depths = Array.from({ length: count }, (_, i) => (i + (rng() - 0.5) * 0.8) * (TILE / count));
      const edges = depths.map((y) => xs.map((x) => y + fold(x) + (rng() - 0.5) * 2.6));
      // Layer i between its edge and the next one's (the last one's is the first, a tile down), in quads that overlap a little.
      const band = (i, from, to) => xs.map((x, at) => {
        const [next, wide] = [(at + 1) % xs.length, (xs[at + 1] ?? TILE) - x + 0.2];
        const under = (k) => (i + 1 < count ? edges[i + 1][k] : edges[0][k] + TILE);
        const y = (k, t) => edges[i][k] + (under(k) - edges[i][k]) * t;
        return [[x, y(at, from)], [x + wide, y(next, from)], [x + wide, y(next, to)], [x, y(at, to)]];
      });
      const layers = [...Array(count).keys()];
      const of = (kind) => layers.filter((i) => i % 3 === kind);
      const joints = layers.flatMap((i) => {
        const at = Math.floor(rng() * (xs.length - 1));
        const [top, bottom] = [edges[i][at], i + 1 < count ? edges[i + 1][at] : edges[0][at] + TILE];
        const lean = (rng() - 0.5) * 3;
        return [[[xs[at] - 0.6, top], [xs[at] + 0.6, top], [xs[at] + lean + 0.3, bottom], [xs[at] + lean - 0.3, bottom]]];
      });
      return [group('detail', of(1).flatMap((i) => band(i, 0, 1))), group('accent', of(2).flatMap((i) => band(i, 0, 1)), 0.65),
        group('accent', layers.flatMap((i) => band(i, 0.12, 0.34)), 0.5), group('outline', layers.flatMap((i) => band(i, 0, 0.16)), 0.85),
        group('outline', joints, 0.7)];
    },
  },
};

const manifestFile = join(root, 'sprites.json');
const manifest = JSON.parse(readFileSync(manifestFile, 'utf8'));
for (const [name, { seed, metres, colours, description, ground = 'body', draw }] of Object.entries(PATTERNS)) {
  const file = `patterns/${name}.svg`;
  writeFileSync(join(root, file), tileSheet(tileSymbol(name, colours, ground, draw(random(seed), painter(colours)))));
  manifest.patterns[name] = { file, tile: TILE, metres, fallbackColor: colours.body, description };
}
writeFileSync(manifestFile, `${JSON.stringify(manifest, null, 2)}\n`);

const PER_ROW = 5;
const SIDE = 80;
const names = Object.keys(manifest.patterns).filter((name) => !name.startsWith('floor-'));
const sheets = loadSheets(manifest);
const symbols = names.map((name) => sheets[manifest.patterns[name].file].replace(/<\/?svg[^>]*>/g, ''));
const shown = names.map((name, i) => {
  const [x, y] = [24 + (i % PER_ROW) * 264, 50 + Math.floor(i / PER_ROW) * 304];
  const uses = [0, 1, 2].flatMap((row) => [0, 1, 2].map((col) => `<use href="#pattern.${name}" x="${x + col * SIDE}" y="${y + row * SIDE}" width="${SIDE}" height="${SIDE}"/>`));
  return `${uses.join('')}<text x="${x}" y="${y + 260}">${i + 1}. ${name}</text>`;
});
const height = 50 + Math.ceil(names.length / PER_ROW) * 304 + 18;
const sheet = `<svg xmlns="http://www.w3.org/2000/svg" width="1344" height="${height}"><rect width="100%" height="100%" fill="#14110d"/><defs>${symbols.join('')}</defs>`
  + `<g fill="#ddd" font-family="sans-serif" font-size="16"><text x="24" y="32" font-size="18">Wall patterns: each 64-unit tile repeated 3 x 3 (seams should not show)</text>${shown.join('')}</g></svg>`;
execFileSync('rsvg-convert', ['-o', join(root, 'docs/patterns.png')], { input: withFallbacks(sheet) });
