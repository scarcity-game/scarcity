// floors: the floor textures (docs/areas.md, "Floors"), one seamless tile each: patterns/floor-<name>.svg and its
// sprites.json entries, and docs/floors.png to see the seams. `node scripts/draw/floors.mjs` (needs rsvg-convert).
// Quieter than the wall patterns, so that what stands on a floor reads: the parts of a tile are close in tone.
import { execFileSync } from 'node:child_process';
import { readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { root } from '../lib.mjs';

const TILE = 64;
const n = (value) => Number(value.toFixed(1));

/** A small seeded random source (mulberry32), so a redraw is the same. */
function random(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/** The part of convex-clipped `points` where a·x + b·y <= c. */
function cut(points, a, b, c) {
  const side = ([x, y]) => a * x + b * y - c;
  return points.flatMap((p, i) => {
    const q = points[(i + 1) % points.length];
    const [sp, sq] = [side(p), side(q)];
    const kept = sp <= 0 ? [p] : [];
    if (sp < 0 === sq < 0 || sp === 0 || sq === 0) return kept;
    const t = sp / (sp - sq);
    return [...kept, [p[0] + t * (q[0] - p[0]), p[1] + t * (q[1] - p[1])]];
  });
}

/** `points` in the tile: its pieces on every side it crosses, cut flush. */
function wrapped(points) {
  const pieces = [];
  for (const dx of [-TILE, 0, TILE]) {
    for (const dy of [-TILE, 0, TILE]) {
      let piece = points.map(([x, y]) => [x + dx, y + dy]);
      for (const [a, b, c] of [[-1, 0, 0], [1, 0, TILE], [0, -1, 0], [0, 1, TILE]]) piece = cut(piece, a, b, c);
      if (piece.length > 2) pieces.push(piece);
    }
  }
  return pieces;
}

const FILL = {};
function group(slot, shapes, opacity) {
  const polygons = shapes.flatMap(wrapped)
    .map((piece) => `<polygon points="${piece.map(([x, y]) => `${n(x)},${n(y)}`).join(' ')}"/>`);
  return `<g fill="var(--sprite-${slot}, ${FILL[slot]})"${opacity ? ` fill-opacity="${opacity}"` : ''}>${polygons.join('')}</g>`;
}

function blob(rng, x, y, r, sides = 8, flat = 0.75) {
  const turn = rng() * Math.PI;
  return Array.from({ length: sides }, (_, i) => {
    const angle = turn + (i * 2 * Math.PI) / sides;
    const reach = r * (0.75 + 0.45 * rng());
    return [x + reach * Math.cos(angle), y + reach * flat * Math.sin(angle)];
  });
}

/** `count` spots of the tile, no two nearer than `gap` across its edges either. */
function scatter(rng, count, gap) {
  const spots = [];
  for (let tries = 0; spots.length < count && tries < 4000; tries += 1) {
    const spot = [rng() * TILE, rng() * TILE];
    const near = ([x, y]) => {
      const [dx, dy] = [Math.abs(x - spot[0]), Math.abs(y - spot[1])];
      return Math.hypot(Math.min(dx, TILE - dx), Math.min(dy, TILE - dy)) < gap;
    };
    if (!spots.some(near)) spots.push(spot);
  }
  return spots;
}

const blobs = (rng, count, gap, r, sides, flat) =>
  scatter(rng, count, gap).map(([x, y]) => blob(rng, x, y, r * (0.7 + 0.6 * rng()), sides, flat));

/** The plates between cracks: each spot's nearest ground, across the tile's edges, drawn in by `gap`. */
function plates(spots, gap) {
  const copies = spots.flatMap(([x, y]) => [-TILE, 0, TILE].flatMap((dx) => [-TILE, 0, TILE].map((dy) => [x + dx, y + dy])));
  return spots.map(([x, y]) => {
    let plate = [[x - TILE, y - TILE], [x + TILE, y - TILE], [x + TILE, y + TILE], [x - TILE, y + TILE]];
    for (const [ox, oy] of copies) {
      const [dx, dy] = [ox - x, oy - y];
      const away = Math.hypot(dx, dy);
      if (away > 0) plate = cut(plate, dx / away, dy / away, (dx * (x + ox) + dy * (y + oy)) / 2 / away - gap / 2);
    }
    return plate;
  });
}

const FLOORS = {
  dirt: {
    seed: 11, colours: { body: '#7a5c41', detail: '#6a4f37', accent: '#957657', outline: '#54402e' },
    description: 'Trodden earth with pebbles.',
    draw: (rng) => [group('detail', blobs(rng, 9, 17, 8)), group('outline', blobs(rng, 16, 9, 1.5, 6), 0.7), group('accent', blobs(rng, 15, 10, 1.7, 6))],
  },
  clay: {
    seed: 5, colours: { body: '#9c5a40', detail: '#8d4f38', accent: '#a9674b', outline: '#6d3a29' },
    description: 'Dried clay, cracked into plates.',
    ground: 'outline',
    draw: (rng) => {
      const all = plates(scatter(rng, 19, 11), 1.3);
      return ['body', 'detail', 'accent'].map((slot, i) => group(slot, all.filter((_, at) => at % 3 === i)));
    },
  },
  sand: {
    seed: 23, colours: { body: '#b39a62', detail: '#a38a54', accent: '#c4ac76', outline: '#8a7445' },
    description: 'Drifted sand in ripples.',
    draw: (rng) => {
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
    draw: (rng) => [group('detail', blobs(rng, 12, 14, 7, 9, 0.9)), group('accent', blobs(rng, 22, 9, 3, 8, 0.9)), group('outline', blobs(rng, 20, 9, 1.1, 5), 0.7)],
  },
  flagstone: {
    seed: 8, colours: { body: '#5d6f82', detail: '#536476', accent: '#697c90', outline: '#3a4754' },
    description: 'Worn slabs, fitted together.',
    ground: 'outline',
    draw: (rng) => {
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
};

const manifestFile = join(root, 'sprites.json');
const manifest = JSON.parse(readFileSync(manifestFile, 'utf8'));
const symbols = [];
for (const [name, floor] of Object.entries(FLOORS)) {
  Object.assign(FILL, floor.colours);
  const ground = floor.ground ?? 'body';
  const shapes = floor.draw(random(floor.seed)).join('\n');
  const symbol = `<symbol id="pattern.floor-${name}" viewBox="0 0 64 64"><rect x="0" y="0" width="64" height="64" fill="var(--sprite-${ground}, ${FILL[ground]})"/>\n${shapes}</symbol>`;
  writeFileSync(join(root, `patterns/floor-${name}.svg`), `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">\n${symbol}\n</svg>\n`);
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
// rsvg doesn't resolve var(): it gets each slot's fallback.
execFileSync('rsvg-convert', ['-o', join(root, 'docs/floors.png')], { input: sheet.replace(/var\(--sprite-[a-z]+, (#[0-9a-f]+)\)/g, '$1') });
