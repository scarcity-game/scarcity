// splatter: the decals of a stain (docs/resources.md, "Stains"), a few splats of blood the client picks one of,
// turns along the way the blood flew, stretches, mirrors and tints (AGENTS.md, "Stains"). Each splat points
// along +x (the way the blood flew), with its main pool about the origin, of radius about 10: the client scales
// that to the stain's radius. Painted with two slots: `blood`, and `outline`, the darker drying edge and the thick
// middle, which keep each splat of a pile readable through the ones over it.
import { f, paints, sheet } from './kit.mjs';

const P = paints({ blood: '#8a1414', outline: '#4a0808' });
const RIM = 1.5;

/** A small seeded random source (mulberry32), so a redraw gives the same splats. */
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

/** A closed smooth path through `points` (Catmull-Rom, as cubic Béziers). */
function closed(points) {
  const n = points.length;
  const at = (i) => points[(i + n) % n];
  let d = `M${f(points[0][0])} ${f(points[0][1])}`;
  for (let i = 0; i < n; i += 1) {
    const [p0, p1, p2, p3] = [at(i - 1), at(i), at(i + 1), at(i + 2)];
    const c1 = [p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6];
    const c2 = [p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6];
    d += `C${f(c1[0])} ${f(c1[1])} ${f(c2[0])} ${f(c2[1])} ${f(p2[0])} ${f(p2[1])}`;
  }
  return `${d}Z`;
}

/**
 * An irregular pool about (cx, cy) of radius `r` (`rx`, `ry` for an oval): `n` points on an edge that wobbles
 * smoothly by `rough`, longer toward +x by `lean`, with `fingers`: [angle (radians, 0 = +x), length (times the
 * radius), half width (radians, default narrow)], each a run of blood out from the edge.
 */
function pool(rng, { cx = 0, cy = 0, r = 9, rx = r, ry = r, n = 18, rough = 0.12, lean = 0, fingers = [] }) {
  const waves = [2, 3, 5].map((k) => [k, (rough / Math.sqrt(k - 1)) * (0.6 + 0.4 * rng()), rng() * 2 * Math.PI]);
  const edge = (a) => (1 + waves.reduce((sum, [k, amp, phase]) => sum + amp * Math.sin(k * a + phase), 0))
    * (1 + lean * Math.max(0, Math.cos(a)));
  const near = (a, b) => Math.abs(Math.atan2(Math.sin(a - b), Math.cos(a - b)));
  const points = [];
  for (let i = 0; i < n; i += 1) {
    const a = (i / n) * 2 * Math.PI;
    if (!fingers.some(([at, , width = 0.16]) => near(a, at) < width * 1.6)) points.push([a, edge(a)]);
  }
  for (const [at, length, width = 0.16] of fingers) {
    points.push([at - width, edge(at - width)], [at - width * 0.25, length * 0.92], [at + width * 0.25, length * 0.95], [at + width, edge(at + width)]);
  }
  points.sort((p, q) => ((p[0] % (2 * Math.PI)) + 2 * Math.PI) % (2 * Math.PI) - ((q[0] % (2 * Math.PI)) + 2 * Math.PI) % (2 * Math.PI));
  return closed(points.map(([a, k]) => [cx + rx * k * Math.cos(a), cy + ry * k * Math.sin(a)]));
}

/** The drop at the end of each finger of a pool, [x, y, r]: blood that ran on past it. */
const fingerDrops = ({ cx = 0, cy = 0, r = 9, rx = r, ry = r, fingers = [] }, gap = 1.6) => fingers.map(([at, length], i) => [
  cx + (rx * length + gap + (i % 2)) * Math.cos(at), cy + (ry * length + gap + (i % 2)) * Math.sin(at), 1.1 - (i % 3) * 0.2,
]);

/** Drops, [x, y, r] circles with no edge: in blood, the smallest in the outline colour so they still show. */
function drops(list) {
  const circles = (ds) => ds.map(([x, y, r]) => `<circle cx="${f(x)}" cy="${f(y)}" r="${f(r)}"/>`).join('');
  const big = list.filter(([, , r]) => r >= 0.9);
  const small = list.filter(([, , r]) => r < 0.9);
  return `<g stroke="none">${circles(big)}${small.length ? `<g fill="${P.outline}">${circles(small)}</g>` : ''}</g>`;
}

/** Drops thrown out in a cone about angle `aim` (radians, 0 = +x), `spread` wide, from `from` to `to` out. */
function thrown(rng, count, { aim = 0, spread = Math.PI, from = 10, to = 14.5, big = 1.6, small = 0.6 }) {
  return Array.from({ length: count }, (_, i) => {
    const a = aim + (i / Math.max(1, count - 1) - 0.5) * spread + (rng() - 0.5) * (spread / count);
    const t = rng();
    return [(from + (to - from) * t) * Math.cos(a), (from + (to - from) * t) * Math.sin(a), big + (small - big) * t];
  });
}

/** A splat: its pools (paths, with an edge) and drops in blood, and its thick middle in the outline colour, half seen. */
function splat(pools, dropList, middle) {
  return `<g fill="${P.blood}" stroke="${P.outline}" stroke-width="${RIM}" stroke-linejoin="round">`
    + `${pools.map((p) => `<path d="${p}"/>`).join('')}${drops(dropList)}`
    + `<path d="${middle}" fill="${P.outline}" fill-opacity="0.4" stroke="none"/></g>`;
}

/** A round splash: a pool with fingers all round, a drop past each, a few more further out. */
function splash(seed) {
  const rng = random(seed);
  const main = { r: 7.5, fingers: [[0.3, 1.55], [1.5, 1.35], [2.4, 1.5], [3.5, 1.3], [4.5, 1.6], [5.5, 1.4]] };
  return splat(
    [pool(rng, main)],
    [...fingerDrops(main), ...thrown(rng, 4, { spread: 2 * Math.PI, from: 13.5, to: 14.8, big: 0.9, small: 0.6 })],
    pool(rng, { r: 4, n: 9, rough: 0.2 }),
  );
}

/** A throw: a pool leaning toward +x, fingers that way, a tail of shrinking drops after it. */
function throwOf(seed) {
  const rng = random(seed);
  const main = { cx: -4, r: 7, lean: 0.3, fingers: [[-0.35, 1.75], [0.35, 1.6], [2.6, 1.2]] };
  const tail = Array.from({ length: 4 }, (_, i) => [8.5 + i * 2, (rng() - 0.5) * 1.5, 1.9 - i * 0.35]);
  return splat(
    [pool(rng, main)],
    [...tail, ...fingerDrops(main), ...thrown(rng, 3, { spread: 1.2, from: 12, to: 14.5, big: 0.8, small: 0.5 })],
    pool(rng, { cx: -5, r: 3.6, n: 9, rough: 0.2 }),
  );
}

/** A smear: a long low pool, as if dragged, with a lobe off one side and a drop or two at its ends. */
function smear(seed) {
  const rng = random(seed);
  return splat(
    [pool(rng, { rx: 12, ry: 4.2, n: 20, rough: 0.14, fingers: [[0, 1.12], [1.2, 1.9, 0.4], [-1.9, 1.5]] })],
    [[-13.6, 2.5, 1.2], [14.6, -1, 0.9], [9.5, 7.5, 0.7]],
    pool(rng, { cx: -2, rx: 7, ry: 1.7, n: 9, rough: 0.15 }),
  );
}

/** A spray: a small core with fingers toward +x and many drops in a cone that way. */
function spray(seed) {
  const rng = random(seed);
  const main = { cx: -7, r: 5, fingers: [[-0.3, 1.8], [0.25, 2], [3.1, 1.3]] };
  return splat(
    [pool(rng, main)],
    [...thrown(rng, 6, { spread: 1.1, from: 4, to: 14, big: 1.8, small: 0.7 }),
      ...thrown(rng, 5, { spread: 2, from: 6, to: 13, big: 1.1, small: 0.5 })],
    pool(rng, { cx: -7.3, r: 2.6, n: 8, rough: 0.2 }),
  );
}

sheet('splatter', { splat: [splash(7), throwOf(11), smear(5), spray(3)] }, {
  wrap: (svg) => svg,
  slots: {
    blood: { paints: 'the blood', large: true },
    outline: { paints: 'the drying edge and the thick middle' },
  },
  sample: { blood: '#b02020', outline: '#4a0808' },
});
