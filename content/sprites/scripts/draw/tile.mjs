// The geometry of a seamless tile (AGENTS.md, "Patterns"), shared by floors.mjs and patterns.mjs: convex shapes in
// units of a 64-unit tile, laid across its edges and cut flush there.
import { f } from './kit.mjs';

export const TILE = 64;

/** The part of convex-clipped `points` where a·x + b·y <= c. */
export function cut(points, a, b, c) {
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

/** A function that fills convex `shapes` with a slot of `colours` ({slot: fallback colour}), across the tile's edges. */
export const painter = (colours) => (slot, shapes, opacity) => {
  const polygons = shapes.flatMap(wrapped)
    .map((piece) => `<polygon points="${piece.map(([x, y]) => `${f(x)},${f(y)}`).join(' ')}"/>`);
  return `<g fill="var(--sprite-${slot}, ${colours[slot]})"${opacity ? ` fill-opacity="${opacity}"` : ''}>${polygons.join('')}</g>`;
};

/** The symbol of a tile: `shapes` over a ground in the slot `ground`. */
export const tileSymbol = (name, colours, ground, shapes) =>
  `<symbol id="pattern.${name}" viewBox="0 0 64 64"><rect x="0" y="0" width="64" height="64" fill="var(--sprite-${ground}, ${colours[ground]})"/>\n${shapes.join('\n')}</symbol>`;

/** A pattern's sheet: its one symbol. */
export const tileSheet = (symbol) => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">\n${symbol}\n</svg>\n`;

/** SVG for rsvg-convert, which doesn't resolve var(): each slot gets its fallback. */
export const withFallbacks = (svg) => svg.replace(/var\(--sprite-[a-z]+, (#[0-9a-f]+)\)/g, '$1');

export function blob(rng, x, y, r, sides = 8, flat = 0.75) {
  const turn = rng() * Math.PI;
  return Array.from({ length: sides }, (_, i) => {
    const angle = turn + (i * 2 * Math.PI) / sides;
    const reach = r * (0.75 + 0.45 * rng());
    return [x + reach * Math.cos(angle), y + reach * flat * Math.sin(angle)];
  });
}

/** `count` spots of the tile, no two nearer than `gap` across its edges either. */
export function scatter(rng, count, gap) {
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

export const blobs = (rng, count, gap, r, sides, flat) =>
  scatter(rng, count, gap).map(([x, y]) => blob(rng, x, y, r * (0.7 + 0.6 * rng()), sides, flat));

/**
 * The plates between cracks: each spot's nearest ground, across the tile's edges, drawn in by `gap`. A spot
 * [x, y, r] with a size takes more ground than one with a smaller r.
 */
export function plates(spots, gap) {
  const copies = spots.flatMap(([x, y, r = 0]) => [-TILE, 0, TILE].flatMap((dx) => [-TILE, 0, TILE].map((dy) => [x + dx, y + dy, r])));
  return spots.map(([x, y, r = 0]) => {
    let plate = [[x - TILE, y - TILE], [x + TILE, y - TILE], [x + TILE, y + TILE], [x - TILE, y + TILE]];
    for (const [ox, oy, other] of copies) {
      const [dx, dy] = [ox - x, oy - y];
      const away = Math.hypot(dx, dy);
      if (away > 0) plate = cut(plate, dx / away, dy / away, (dx * (x + ox) + dy * (y + oy) + r * r - other * other) / 2 / away - gap / 2);
    }
    return plate;
  });
}

