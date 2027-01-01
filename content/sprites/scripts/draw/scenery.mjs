// Draws the scenery (docs/areas.md, "Scenery"), a static category each, and their entries in sprites.json:
// `node scripts/draw/scenery.mjs`. What has a `direction` the client turns to it, so it is drawn pointing right: a lamp
// or a banner has its wall to the left, and lichen and reeds look as good any way round.
import { readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { root } from '../lib.mjs';
import { closed, f, random } from './kit.mjs';

const slot = (name, fallback) => `var(--sprite-${name}, ${fallback})`;
const OUTLINE = slot('outline', '#231d17');
const wrap = (inner) => `<g stroke="${OUTLINE}" stroke-width="1.5" stroke-linejoin="round" stroke-linecap="round">${inner}</g>`;
const poly = (points, fill) => `<polygon points="${points}" fill="${fill}"/>`;
const circle = (cx, cy, r, fill, more = '') => `<circle cx="${cx}" cy="${cy}" r="${r}" fill="${fill}"${more}/>`;
const rect = (x, y, width, height, fill) => `<rect x="${x}" y="${y}" width="${width}" height="${height}" fill="${fill}"/>`;

/** `shape` (a path `d`) filled flat, `opacity` seen. */
const flat = (d, fill, opacity) => `<path d="${d}" fill="${fill}" fill-opacity="${opacity}"/>`;
const polar = (angle, r, [cx, cy] = [0, 0]) => [cx + r * Math.cos(angle), cy + r * Math.sin(angle)];
const straight = (points) => `M${points.map(([x, y]) => `${f(x)} ${f(y)}`).join('L')}Z`;
const between = (rng, least, most) => least + (most - least) * rng();
/** One shape for each seed. */
const shapes = (seeds, draw) => (fills) => seeds.map((seed, i) => draw(random(seed), fills, i));

/** The points of an uneven round edge about `at`, `rough` of its radius in and out; `k` draws the same edge smaller. */
function edge(rng, at, r, { n = 9, rough = 0.18, wide = 1 } = {}) {
  const reach = Array.from({ length: n }, () => 1 + (rng() - 0.5) * 2 * rough);
  return (k = 1) => closed(reach.map((by, i) => {
    const [x, y] = polar((i / n) * 2 * Math.PI, r * by * k);
    return [at[0] + x * wide, at[1] + y];
  }));
}

/** Spots in one path, each [x, y, r], as small uneven quads. */
const specks = (rng, list) => list.map(([x, y, r]) => {
  const turn = rng() * Math.PI;
  return straight([0, 1.4, 3, 4.6].map((a) => polar(turn + a, r * between(rng, 0.8, 1.2), [x, y])));
}).join('');

/** `count` spots about `at`, from `from` to `to` out, of radius `small` to `big`. */
const strewn = (rng, count, at, from, to, small, big) => Array.from({ length: count }, (_, i) => {
  const [x, y] = polar(((i + between(rng, 0.1, 0.9)) / count) * 2 * Math.PI, between(rng, from, to), at);
  return [x, y, between(rng, small, big)];
});

/** A thin sliver from `from` to `to`, `bow` off the straight in its middle. */
function sliver([x1, y1], [x2, y2], bow, width) {
  const long = Math.hypot(x2 - x1, y2 - y1);
  const [nx, ny] = [-(y2 - y1) / long, (x2 - x1) / long];
  const middle = (by) => `${f((x1 + x2) / 2 + nx * by)} ${f((y1 + y2) / 2 + ny * by)}`;
  return `M${f(x1)} ${f(y1)}Q${middle(2 * bow + width)} ${f(x2)} ${f(y2)}Q${middle(2 * bow - width)} ${f(x1)} ${f(y1)}Z`;
}

// The lights on a wall shed none, and are quieter than anything that lives or lies there: a small flame, a faint glow.
// What holds them is left of the wall's edge (x = -1.8) and the light right of it: the client draws them on the wall's
// face, and its top hides what is behind it.

/** A faint round glow, under a light. */
const halo = (cx, cy, r, fill, opacity) => circle(cx, cy, r, fill, ` fill-opacity="${opacity}" stroke="none"`);
/** A wall light's small flame at (x, y), its tip `long` further toward `deg`. */
const lightFlame = (x, y, fill, deg = 0, long = 3.4) => `<path d="M ${x} ${y - 1.7} Q ${x + long * 0.6} ${y - 1.5} ${x + long} ${y} Q ${x + long * 0.6} ${y + 1.5} ${x} ${y + 1.7} C ${x - 2.2} ${y + 1.7} ${x - 2.2} ${y - 1.7} ${x} ${y - 1.7} Z" fill="${fill}" stroke="none" transform="rotate(${deg} ${x} ${y})"/>`;

function lamp({ body, accent, detail }) {
  return halo(3, 0, 6.8, accent, 0.12) + rect(-6, -5, 3, 10, body) + rect(-3, -1.3, 4, 2.6, body)
    + poly('0,-3.4 4,-4.4 7.4,0 4,4.4 0,3.4', detail) + circle(3.4, 0, 1.8, accent, ' stroke="none"');
}

/** A stick through an iron ring, slanting out of the wall. */
function wallTorch({ body, accent, detail }) {
  const stick = 'M -5 4.6 L 6.6 -3.6';
  return halo(8.4, -5, 5.6, accent, 0.12) + rect(-6, -3.6, 2.8, 8, body)
    + `<path d="${stick}" fill="none" stroke-width="4.6"/><path d="${stick}" fill="none" stroke="${detail}" stroke-width="2"/>`
    + `<path d="M -3.4 0 L -1 0.6" fill="none" stroke-width="3"/><ellipse cx="1" cy="0.4" rx="1.9" ry="3.2" fill="none" stroke="${body}" stroke-width="1.8" transform="rotate(-35 1 0.4)"/>`
    + lightFlame(8, -4.8, accent, -35, 4);
}

/** Three candles of unlike size, each in a cup at the end of its own iron arm from the wall. */
function candles({ body, accent, detail }) {
  const cups = [[0.6, -7, 2.4], [6.2, 0, 2.9], [0.6, 7, 2.1]];
  const arms = cups.map(([x, y]) => `M -4.4 ${f(y * 0.3)} L ${x} ${y}`).join(' ');
  return cups.map(([x, y]) => halo(x, y, 4.4, accent, 0.12)).join('') + rect(-7.2, -4.4, 3, 8.8, detail)
    + `<path d="${arms}" fill="none" stroke-width="3.6"/><path d="${arms}" fill="none" stroke="${detail}" stroke-width="1.5"/>`
    + cups.map(([x, y, r]) => circle(x, y, r, body) + circle(x, y, r * 0.42, accent, ' stroke="none"')).join('');
}

/** Slime that clings along the wall's edge and hangs out from it in short drips: flat, with no outline, so that it is no ooze (the creature). */
const glowingOoze = shapes([12, 23, 39], (rng, { body, accent }, i) => {
  const drips = [[[-6, 4.6], [-0.6, 7], [5.6, 3]], [[-6.4, 2.4], [1, 5], [6, 6.6]], [[-4.6, 6.4], [2.4, 2.6], [7, 4.4]]][i];
  const bead = edge(rng, [-1.8, 0], 9, { wide: 0.36, rough: 0.2, n: 13 });
  const runs = drips.map(([y, to]) => `M -1.6 ${y} L ${to} ${y}`).join(' ');
  // Seen through as one, so that where its parts overlap is no darker.
  return `<g stroke="none">${halo(0, 0, 11, accent, 0.09)}</g>` + flat(bead(1.2), body, 0.3)
    + `<g opacity="0.75" stroke="none"><path d="${bead(0.9)}" fill="${body}"/><path d="${runs}" fill="none" stroke="${body}" stroke-width="2.4" stroke-linecap="round"/>${drips.map(([y, to]) => circle(to, y, 1.8, body)).join('')}</g>`
    + `<g stroke="none" fill-opacity="0.75">${[...drips.map(([y, to]) => [to - 0.3, y - 0.4, 0.8]), [-2.4, -3.2, 1.2], [-2, 2.8, 1]].map(([x, y, r]) => circle(f(x), y, r, accent)).join('')}</g>`;
});

/** A lantern on an arm from the wall: from above, its cap with the lit glass showing all round under it. */
function lantern({ body, accent, detail }) {
  return halo(5.4, 0, 9.4, accent, 0.11)
    + rect(-7.4, -3.6, 3, 7.2, body) + `<path d="M -4.4 0 L 0 0" fill="none" stroke-width="3.8"/><path d="M -4.4 0 L 0 0" fill="none" stroke="${body}" stroke-width="1.5"/>`
    + poly('-0.6,-3 2.4,-6 8.4,-6 11.4,-3 11.4,3 8.4,6 2.4,6 -0.6,3', detail)
    + `<g stroke="none" fill-opacity="0.45">${poly('0.8,-2.6 3,-4.6 7.8,-4.6 10,-2.6 10,2.6 7.8,4.6 3,4.6 0.8,2.6', accent)}</g>`
    + poly('1.8,0 5.4,-3.8 9,0 5.4,3.8', body) + circle(5.4, 0, 1.2, detail);
}

/** Points of light that sit on the wall's edge and hang out from it on short threads, with nothing to hold them. */
const glowWorms = shapes([17, 28, 43], (rng, { body, accent, detail }, i) => {
  // Each [y, x]: left of the wall's edge one sits on the wall, right of it one hangs.
  const worms = [
    [[-9, 2.4], [-5.5, -2.6], [-1.5, 5], [2, 0], [5.5, -2.4], [9, 2]],
    [[-10, -2.4], [-6, 4.6], [-2, -2.8], [1, 2.2], [4.5, 4], [8.5, -2]],
    [[-8, -2.8], [-4.5, 3.4], [-0.5, -1.6], [3, 5.4], [6.5, 0.6], [10, -2.6]],
  ][i].map(([y, x]) => [x + between(rng, -0.5, 0.5), y]);
  const threads = worms.filter(([x]) => x > -0.5).map(([x, y]) => `M -2.2 ${f(y * 0.9)} Q -0.4 ${f(y)} ${f(x)} ${f(y)}`).join(' ');
  return flat(sliver([-2.2, -11], [-2.2, 11], 0.5, 3), body, 0.45)
    + `<path d="${threads}" fill="none" stroke="${body}" stroke-width="1.5" stroke-opacity="0.5" stroke-linecap="round"/>`
    + `<g stroke="none">${worms.map(([x, y], n) => halo(f(x), y, 2.8, accent, 0.14) + circle(f(x), y, n % 3 ? 1.2 : 1.4, n % 3 ? accent : detail)).join('')}</g>`;
});

/** A skull on a ledge of the wall, seen from above, its face outward, with a stub of candle on its crown. */
function skullCandle({ body, accent, detail }) {
  return `<path d="M -7 -8.6 L 0 -8.6 C 4 -7.6 4 7.6 0 8.6 L -7 8.6 Z" fill="${detail}"/>`
    + `<path d="M -5.6 0 C -5.6 -7 3 -7.6 5 -4.4 L 8.2 -3 L 8.2 3 L 5 4.4 C 3 7.6 -5.6 7 -5.6 0 Z" fill="${body}"/>`
    + `<g stroke="none" fill="${OUTLINE}"><circle cx="4" cy="-2.4" r="1.8"/><circle cx="4" cy="2.4" r="1.8"/><polygon points="5.6,0 7.2,-1.1 7.2,1.1"/></g>`
    + halo(-1.8, 0, 4.4, accent, 0.14)
    + circle(-1.6, 0, 2.6, body) + lightFlame(-1.6, 0, accent, 180, 3);
}

/** A small cold light that hangs over a finger of metal: magic, so it is teal (docs/setting.md). */
function witchLight({ body, accent, detail }) {
  return halo(6.6, 0, 7, accent, 0.13) + rect(-8, -5, 3, 10, body)
    + poly('-5,-2.4 -0.6,-1.8 3,-0.8 3,0.8 -0.6,1.8 -5,2.4', body)
    + circle(7.6, 0, 3, accent, ' stroke="none"') + circle(7.6, 0, 1.3, detail, ' stroke="none"');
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

// What furnishes a fortress: plain wood and iron, quieter than what lives or lies there.

/** A bed in two tiers, a pillow at one end of each. */
function bunk({ body, accent, detail }) {
  const bed = (y) => rect(-12, y, 24, 4.6, body) + rect(-11, y - 2.6, 17, 2.6, detail) + rect(6, y - 3.4, 5.4, 3.4, accent);
  return bed(-4) + bed(8) + rect(-13.4, -11, 2.8, 25, body) + rect(10.6, -11, 2.8, 25, body);
}

/** Spears in a frame, a round shield leaning on it. */
function weaponRack({ body, accent, detail }) {
  const spear = (x) => `<path d="M ${x} 11 L ${x} -9" fill="none" stroke-width="2.4"/>` + poly(`${x - 2},-9 ${x},-14.4 ${x + 2},-9`, accent);
  return [-8.5, -3, 2.5, 8].map(spear).join('') + rect(-12, -5, 24, 2.8, body) + rect(-12, 9.6, 24, 3.4, body)
    + circle(4, 5, 7, detail) + circle(4, 5, 2.4, accent);
}

/** An upright cask, two hoops about it. */
function barrel({ body, accent, detail }) {
  return '<path d="M -8 -10 C -12.6 -3 -12.6 5 -8 12 L 8 12 C 12.6 5 12.6 -3 8 -10 Z" fill="' + body + '"/>'
    + rect(-10.6, -5.6, 21.2, 2.8, accent) + rect(-10.6, 4.6, 21.2, 2.8, accent)
    + `<ellipse cx="0" cy="-10" rx="8" ry="3" fill="${detail}"/>`;
}

/** A square box of planks, braced corner to corner. */
function crate({ body, accent, detail }) {
  return poly('-11,-6 -6,-11 13,-11 8,-6', accent) + poly('8,-6 13,-11 13,7 8,12', detail) + rect(-11, -6, 19, 18, body)
    + `<path d="M -8.4 9.4 L 5.4 -3.4" fill="none" stroke="${accent}" stroke-width="3"/>` + rect(-8.4, -3.4, 13.8, 12.8, 'none');
}

/** A long board on trestles, set with two bowls and a jug, a bench before it. */
function table({ body, accent, detail }) {
  return rect(-10.6, 0, 3, 8, detail) + rect(7.6, 0, 3, 8, detail) + poly('-14,-1 -10,-8 10,-8 14,-1', body) + rect(-14, -1, 28, 3, detail)
    + circle(-6, -4.4, 2, accent) + circle(5, -4, 2, accent) + poly('-1.4,-4 -1,-10 2,-10 2.4,-4', accent)
    + rect(-12, 7, 24, 3.2, body) + rect(-10, 10.2, 2.4, 3.4, detail) + rect(7.6, 10.2, 2.4, 3.4, detail);
}

// Seen from the floor as the banner, it hangs from a rod along the wall to its left: broad, with a woven figure.
function tapestry({ body, accent, detail }) {
  return rect(-9.4, -13, 3, 26, detail) + rect(-6.4, -11, 14.4, 22, body)
    + `<path d="M -3.4 -8 L -3.4 8 M 5 -8 L 5 8" fill="none" stroke="${detail}"/>`
    + poly('-1.8,0 1,-6 3.8,0 1,6', accent)
    + [-9, -5, -1, 3, 7].map((y) => poly(`8,${y} 10.6,${y + 1} 8,${y + 2}`, accent)).join('');
}

// What stands round an altar. The altar catches the eye: pale stone, a dark cloth and two flames, with a faint glow.
// The rest is quieter.

/** A small flame at (x, y), pointing up. */
const flame = (x, y, fill) => `<path d="M ${x} ${y - 3.2} Q ${x + 1.5} ${y - 1.9} ${x + 1.7} ${y} C ${x + 1.7} ${y + 2.2} ${x - 1.7} ${y + 2.2} ${x - 1.7} ${y} Q ${x - 1.5} ${y - 1.9} ${x} ${y - 3.2} Z" fill="${fill}" stroke="none"/>`;

/** A slab on a block, a cloth over its front and a bowl between two candles. */
function altar({ body, accent, detail }) {
  return halo(0, -0.5, 15, accent, 0.14)
    + rect(-13, 10, 26, 4, body) + rect(-10.5, -1, 21, 11, body)
    + poly('-4.5,-1 4.5,-1 4.5,9 0,6.5 -4.5,9', detail) + poly('-1.8,2.5 0,0.4 1.8,2.5 0,4.6', accent)
    + rect(-14, -5, 28, 4.4, body)
    + [-11, 7.8].map((x) => rect(x, -10, 3.2, 5, body) + flame(x + 1.6, -12, accent)).join('')
    + `<path d="M -4.5 -8.4 C -4 -4 4 -4 4.5 -8.4 Z" fill="${accent}"/>`;
}

/** Three candles on an iron stand. */
function candleStand({ body, accent, detail }) {
  const iron = 'M -6 13 L 0 8.5 L 6 13 M 0 8.5 L 0 -2 M -8 -3 C -8 3 8 3 8 -3';
  return [-8, 0, 8].map((x) => halo(x, -10, 4.4, accent, 0.14)).join('')
    + `<path d="${iron}" fill="none" stroke-width="3.6"/><path d="${iron}" fill="none" stroke="${body}" stroke-width="1.5"/>`
    + [-8, 0, 8].map((x) => rect(x - 2, x ? -7 : -8, 4, x ? 5 : 8, detail) + flame(x, x ? -9 : -10, accent)).join('');
}

/** A cloth hung from a crossbar on a pole that stands by itself: a banner with no wall. */
function standard({ body, accent, detail }) {
  return `<ellipse cx="0" cy="12.5" rx="7" ry="2.4" fill="${detail}"/>` + rect(-1.4, -12, 2.8, 24, detail)
    + poly('-8,-10 8,-10 8,7 4,3.6 0,7 -4,3.6 -8,7', body) + poly('0,-6.5 3,-2.4 0,1.7 -3,-2.4', accent)
    + rect(-10, -11.6, 20, 2.6, detail) + circle(0, -13, 2, accent);
}

/** A wide bowl of offerings between two stubs of candle, seen from above. */
function offeringBowl({ body, accent, detail }) {
  const stub = ([x, y]) => halo(x, y, 4.6, accent, 0.16) + circle(x, y, 2.6, body) + circle(x, y, 1.1, accent, ' stroke="none"');
  const left = [[-3, -2.6, 2.6], [2.8, -1.8, 2.4], [-0.4, 2.8, 2.8]];
  return circle(-1.5, 0, 9.6, body) + circle(-1.5, 0, 6.8, detail)
    + left.map(([x, y, r]) => circle(x - 1.5, y, r, body)).join('')
    + `<g stroke="none">${circle(1.8, 3.4, 1.3, accent)}${circle(-5, 2.2, 1.1, accent)}</g>`
    + [[9.6, -8], [10, 8.4]].map(stub).join('');
}

/** A rough slab worn hollow where two knees and shins go, seen from above, the altar to its right. */
function kneelingStone({ body, accent, detail }) {
  const hollow = (y) => `<path d="M -9 ${y - 1.4} C -5 ${y - 2.6} 0 ${y - 3.6} 3 ${y - 2.6} C 5.6 ${y - 1.4} 5.6 ${y + 1.4} 3 ${y + 2.6} C 0 ${y + 3.6} -5 ${y + 2.6} -9 ${y + 1.4} Z" fill="${detail}" fill-opacity="0.7" stroke="none"/>`;
  return `<path d="M -10 -10.5 L -2 -12 L 7 -10 L 8.6 -3 L 8 8 L 3 11.6 L -7 10.6 L -10.6 5 Z" fill="${body}"/>`
    + hollow(-4.4) + hollow(4.4)
    + `<path d="M -1 -11 L 0.6 -8.4 L -0.6 -7.4 M 7 7 L 5 6.4" fill="none" stroke="${detail}"/>`
    + `<path d="M 6.4 -8 L 6.8 -2" fill="none" stroke="${accent}"/>`;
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

// Marks (AGENTS.md, "Marks"): flat, see-through and with no outline, 3 shapes each, turned to any angle.

/** What was spilt dried from its edge inwards: a dark blot in a paler ring. */
const floorStain = shapes([3, 8, 21], (rng, { body, accent, detail }, i) => {
  const blots = [[[[-1, 0], 11.5, 1]], [[[-4, -2.5], 8.5, 1.05], [[6.5, 5.5], 5.6, 1]], [[[-1, -1], 6.6, 1.75]]][i];
  const edges = blots.map(([at, r, wide]) => edge(rng, at, r, { wide, rough: 0.2 }));
  const all = (k) => edges.map((d) => d(k)).join('');
  const drops = [[[9.5, -10, 1.6], [12.6, -6, 1]], [[-9, 9.5, 1.5], [6, -7, 1.3], [10, -9, 0.9]], [[-10, 9, 1.4], [8, -10, 1.7], [12, 7.5, 1.1]]][i];
  return flat(all(1), accent, 0.32) + flat(all(0.86), body, 0.5) + flat(all(0.5), detail, 0.35) + flat(specks(rng, drops), accent, 0.3);
});

/** Ragged tufts run together, paler inside, with dark spores on them and strays round about. */
const mould = shapes([5, 14, 27], (rng, { body, accent, detail }, i) => {
  const tufts = [
    [[-5, -4, 5.4], [2, -6, 4], [-7, 3, 3.6], [-0.5, 1.5, 4.6], [5, 4, 4.4], [9, -1.5, 2.2]],
    [[-6.5, 5, 4.4], [-8.5, -2, 3.4], [-4, -7.5, 3.4], [3.5, -8, 3.2], [8, -3, 3.6], [5, 6.5, 2.4]],
    [[-7, -6, 4.6], [-1, -3, 3.6], [-9, 1.5, 2.6], [5.5, 5.5, 4.8], [9.5, -0.5, 2.4], [0, 8.5, 2.8]],
  ][i];
  const ragged = tufts.map(([x, y, r]) => Array.from({ length: 8 }, (_, n) => [(n / 8) * 2 * Math.PI, r * between(rng, 0.72, 1.18), [x, y]]));
  const all = (k) => ragged.map((tuft) => straight(tuft.map(([angle, r, at]) => polar(angle, r * k, at)))).join('');
  const spores = tufts.flatMap(([x, y, r]) => strewn(rng, 1, [x, y], r * 0.2, r * 0.7, 0.7, 1.1));
  return flat(all(1), body, 0.42) + flat(all(0.55), accent, 0.16) + flat(specks(rng, spores), detail, 0.7)
    + flat(specks(rng, strewn(rng, 9, [0, 0], 10, 13.8, 0.6, 1.3)), body, 0.45);
});

/** Soot about where it burnt, thinner outwards and flung out in faint tongues, with a little ash left in it. */
const scorch = shapes([2, 9, 16], (rng, { body, accent, detail }, i) => {
  const [at, wide] = [[[0, 0], 1], [[-1, 0.5], 1.18], [[1, -1], 0.85]][i];
  const [halo, soot, core] = [10, 8.2, 4.8].map((r) => edge(rng, at, r, { wide, rough: 0.24, n: 10 }));
  const tongues = Array.from({ length: 8 }, (_, n) => {
    const angle = ((n + between(rng, 0, 0.8)) / 8) * 2 * Math.PI;
    return sliver(polar(angle, 4, at), polar(angle, between(rng, 9.8, 12), at), between(rng, -0.6, 0.6), 5);
  }).join('');
  return flat(halo(), detail, 0.35) + flat(tongues, body, 0.24) + flat(soot(), body, 0.42) + flat(core(), body, 0.5)
    + flat(specks(rng, strewn(rng, 6, at, 1.5, 6.5, 0.5, 1.1)), accent, 0.3);
});

/** Something hard dragged over the ground: pale scrapes with a dark side. */
const scuffs = ({ body, detail }) => [
  [[[-12, -5], [6, -7.5], 0.6], [[-8, -1.5], [12, -3.5], 0.8], [[-11.5, 3], [3, 1.5], 0.4], [[-3, 6.5], [11, 4.6], 0.5]],
  [[[-11, 7], [5, -9], -1.4], [[-6.5, 9.5], [10.5, -6.5], -1.6], [[-10, -6.5], [1, -1.5], 0.6], [[3, 4], [11.5, 8], 0.5]],
  [[[-12, 2], [10, -3], 3.4], [[-10, 6.5], [11.5, 1.6], 3.2], [[-6, 9.6], [8, 7], 1.8], [[-9, -7], [-1, -9], 0.6]],
].map((strokes) => {
  const all = (by) => strokes.map(([[x1, y1], [x2, y2], bow]) => sliver([x1, y1 + by], [x2, y2 + by], bow, 1.9)).join('');
  return flat(all(1.1), detail, 0.5) + flat(all(0), body, 0.42);
});

/** A crack along `points`, `width` wide where it is widest: [x, y] corners, narrowing to its end (and its start). */
function cracked(points, width, whole = true) {
  const last = points.length - 1;
  const side = (sign) => points.map(([x, y], i) => {
    const [a, b] = [points[Math.max(0, i - 1)], points[Math.min(last, i + 1)]];
    const long = Math.hypot(b[0] - a[0], b[1] - a[1]);
    const half = (width / 2) * (whole ? Math.sin((Math.PI * (i + 0.15)) / (last + 0.3)) : 1 - i / (last + 0.2));
    return [x - ((b[1] - a[1]) / long) * half * sign, y + ((b[0] - a[0]) / long) * half * sign];
  });
  return straight([...side(1), ...side(-1).reverse()]);
}

/** Cracks, each [points, width, whole], dark, over the same a little off: the lit lip. */
const cracks = (list, { body, accent }, [dx, dy] = [0.8, 0.9]) => {
  const all = (x0, y0) => list.map(([points, width, whole]) => cracked(points.map(([x, y]) => [x + x0, y + y0]), width, whole)).join('');
  return flat(all(dx, dy), accent, 0.35) + flat(all(0, 0), body, 0.85);
};

const floorCrack = (fills) => [
  [[[[-14, 3], [-9, 0.5], [-5.5, 3], [-1, -1], [3, 0.5], [7, -4], [13.5, -5.5]], 2.6, true], [[[-1, -1], [-3, -6], [0, -9], [-1.5, -13]], 1.8, false], [[[3, 0.5], [5, 5.5], [3.5, 8.5], [7, 12]], 1.8, false]],
  [[[[0.5, 0.5], [-4, -3.5], [-5, -8], [-9.5, -11]], 2.6, false], [[[0, 0], [5.5, -1.5], [8, -5.5], [13, -6.5]], 2.6, false], [[[0, 0], [1.5, 5], [-1.5, 8.5], [0.5, 13.5]], 2.6, false], [[[5.5, -1.5], [9, 1.5], [12.5, 1.5]], 1.7, false], [[[1.5, 5], [6, 7], [7.5, 10.5]], 1.7, false]],
  [[[[-13, -7], [-8, -7.5], [-5, -3], [0.5, -3.5], [3, 2], [8, 3], [12, 8]], 2.4, true], [[[-5, -3], [-8, 1.5], [-6.5, 5], [-10, 9]], 1.8, false], [[[3, 2], [0, 6], [1.5, 10.5]], 1.6, false]],
].map((list) => cracks(list, fills));

/** Blades from `at`, each [angle in degrees, length], bent a little, in one path. */
const blades = (at, list, width) => list.map(([deg, long], i) => sliver(at, polar((deg * Math.PI) / 180, long, at), (i % 2 ? 1 : -1) * long * 0.09, width)).join('');

/** Thin pale grass flattened round a few roots, seen from above. */
const weeds = shapes([8, 15, 30], (rng, { body, accent, outline }, i) => {
  const tufts = [
    [[[-4, 1], 9, 9.5], [[6.5, -5], 6, 6.5]],
    [[[-7, -5], 5, 7], [[1, 5.5], 7, 7.8], [[8, -3.5], 5, 6]],
    [[[-1, 0], 13, 13]],
  ][i].map(([at, count, long]) => [at, Array.from({ length: count }, (_, n) => [((n + between(rng, 0, 0.8)) / count) * 360, long * between(rng, 0.65, 1.05)])]);
  const all = (width, every = () => true) => tufts.map(([at, list]) => blades(at, list.filter((_, n) => every(n)), width)).join('');
  return flat(all(3.6), outline, 0.4) + flat(all(1.9), body, 0.85) + flat(all(1.7, (n) => n % 3 === 0), accent, 0.6);
});

/** A frond from `at` toward `deg`, `long`, curling, with `pairs` of leaflets swept to its tip: one jagged outline. */
function frond(at, deg, long, width) {
  const pairs = 5;
  const point = (along, off) => {
    const angle = (deg * Math.PI) / 180 + (0.55 * along) / long;
    return [at[0] + along * Math.cos(angle) - off * Math.sin(angle), at[1] + along * Math.sin(angle) + off * Math.cos(angle)];
  };
  const side = (sign) => Array.from({ length: pairs }, (_, i) => {
    const along = (long * (i + 0.7)) / (pairs + 0.6);
    return [point(along, sign * 0.7), point(along + long * 0.17, sign * width * (1 - 0.75 * (i / pairs)))];
  }).flat();
  return straight([at, ...side(1), point(long, 0), ...side(-1).reverse()]);
}

const fern = ({ body, accent, outline }) => [
  [[0, 1], [[-35, 12.5], [40, 11], [105, 12.5], [165, 10], [228, 13]]],
  [[-5, 5], [[-88, 13], [-45, 16], [-8, 14], [50, 8], [190, 8]]],
  [[1, 0], [[-110, 13], [-20, 12], [75, 13], [160, 12.5]]],
].map(([at, list]) => {
  const tip = ([deg, long], k) => polar((deg * Math.PI) / 180 + 0.55 * k, long * k, at);
  const shade = list.map((each) => sliver(at, tip(each, 1), -1.2, 7)).join('');
  const ribs = list.map((each) => sliver(at, tip(each, 0.8), -0.8, 1.1)).join('');
  return flat(shade, outline, 0.35) + flat(list.map(([deg, long]) => frond(at, deg, long, 4)).join(''), body, 0.9) + flat(ribs, accent, 0.5);
});

/** Still water: a damp edge, dark water, and a dull shine on two sides, so that no side is up. */
const puddle = shapes([6, 19, 33], (rng, { body, accent, outline }, i) => {
  const pools = [[[[0, 0], 9.4, 1.22]], [[[-2.5, -1.5], 8, 1.25], [[5, 5.5], 5.4, 1.1]], [[[-4.5, 3], 6.4, 1.25], [[4.5, -2.5], 6.6, 1.2]]][i];
  const edges = pools.map(([at, r, wide]) => edge(rng, at, r, { wide, rough: 0.2, n: 9 }));
  const all = (k) => edges.map((d) => d(k)).join('');
  const [[x, y], r, wide] = pools[pools.length - 1];
  const shine = (turn, long) => {
    const [a, b] = [turn - long, turn + long].map((angle) => polar(angle, r * 0.68, [0, 0]));
    return sliver([x + a[0] * wide, y + a[1]], [x + b[0] * wide, y + b[1]], -r * 0.13, 1.6);
  };
  return flat(all(1.12), outline, 0.35) + flat(all(0.96), body, 0.72) + flat(shine(-2.2, 0.5) + shine(0.9, 0.3), accent, 0.28);
});

/** A few small stones of the floor's own rock, each with its shadow; too many and too dull to be a find. */
const pebbles = shapes([7, 13, 29], (rng, { body, accent, detail, outline }, i) => {
  const stones = [
    [[-8, -3, 2.6], [-3.5, 1, 1.9], [-6, 5.5, 1.6], [2, -6, 1.7], [4, 3.5, 2.7], [9, -2, 1.8], [0.5, 9, 1.5], [10, 7.5, 1.4]],
    [[-10, 4, 1.7], [-5, 6.5, 2.4], [-1, 2.5, 1.6], [2.5, 6, 1.5], [5, -1.5, 2.3], [9.5, -5.5, 2], [6, -9, 1.4], [-6, -7, 1.5]],
    [[-2, -9, 2.2], [3, -5, 1.6], [-7, -4, 1.6], [-3, 0, 2.6], [4.5, 1.5, 1.8], [9, 5, 2.3], [-8.5, 5.5, 1.5], [1, 8.5, 1.7]],
  ][i].map(([x, y, r]) => {
    const turn = rng() * Math.PI;
    return (k, by = 0) => straight([0, 1, 2.1, 3, 4.2, 5.3].map((a) => {
      const [px, py] = polar(turn + a, r * k);
      return [x + px * 1.1 + by, y + py * 0.9 + by];
    }));
  });
  const some = (every, k, by) => stones.filter((_, n) => every(n)).map((stone) => stone(k, by)).join('');
  return flat(some(() => true, 1.2, 0.6), outline, 0.6) + flat(some((n) => n % 2 === 0, 1), body, 0.95) + flat(some((n) => n % 2 === 1, 1), detail, 0.95)
    + flat(some((n) => n % 3 === 0, 0.5, -0.4), accent, 0.5);
});

// On a wall's face. The face is at about x = -1.8: what is left of it lies on the wall, what is right of it on the floor.

/** A crack that opens at the wall's face and runs back into the wall, with crumbs at its foot. */
const wallCrack = (fills) => [
  [[[[1, 0], [-3, 1.5], [-5.5, -2], [-9.5, -1], [-14, -4]], 3.4, false], [[[-5.5, -2], [-7, -7], [-11, -10]], 2, false], [[[-3, 1.5], [-6, 6], [-5.5, 10], [-9, 13]], 2.2, false]],
  [[[[1, -4], [-4, -3], [-6, 1.5], [-11, 2.5], [-14, 6]], 3.2, false], [[[-4, -3], [-7, -7.5], [-6, -12]], 2, false], [[[1, 7], [-3, 8.5], [-5, 12], [-9.5, 13]], 2.6, false]],
  [[[[0, -13], [-3.5, -9], [-2.5, -4], [-6, 0], [-3.5, 5], [-5.5, 9], [-2, 13]], 3, true], [[[-6, 0], [-10, -1.5], [-14, 1.5]], 2, false], [[[-3.5, -9], [-8, -8], [-11, -10.5]], 1.8, false]],
].map((list, i) => cracks(list, fills) + flat(specks(random(40 + i), [[3, 1 - i * 3, 1.3], [4.6, 3.5 - i, 0.9], [2.4, 5 + i, 1]]), fills.detail, 0.8));

/** Water seeping out of the wall: a dark patch on it that runs down onto the floor, mould on its edge. */
const damp = shapes([4, 11, 25], (rng, { body, accent, detail }, i) => {
  const patches = [[[-6, -1], 7, 0.95, 1.45], [[-5.5, 1], 6.4, 1.1, 1.6], [[-7, 0], 6.4, 1, 1.3]][i];
  const [[x, y], r, wide, tall] = patches;
  const reach = Array.from({ length: 12 }, () => between(rng, 0.84, 1.08));
  const patch = (k) => closed(reach.map((by, n) => {
    const [px, py] = polar((n / 12) * 2 * Math.PI, r * by * k);
    return [x + px * wide, y + py * tall];
  }));
  const runs = [[[-7, 6.5], [-2, 4.6], [4, 7]], [[-8, 5], [1.5, 7]], [[-5.5, 7.5], [0, 5], [6, 4.4]]][i].map(([at, to]) => sliver([-6, at], [to, at + 0.4], 0.2, 4)).join('');
  const spots = strewn(rng, 9, [x, y], 5.6, 7.4, 0.7, 1.5).map(([sx, sy, sr]) => [Math.max(-14, sx), sy * 1.25, sr]);
  return flat(patch(1), detail, 0.4) + flat(patch(0.78), body, 0.45) + flat(runs, body, 0.5) + flat(specks(rng, spots), accent, 0.6);
});

/** Ivy: stems along the wall's face and back over it, and a few leaves hanging out over the floor. */
const ivy = shapes([10, 22, 35], (rng, { body, accent, detail, outline }, i) => {
  const stems = [
    [[-3, -14], [-5, -7], [-2, 0], [-6, 6], [-3, 13.5]],
    [[-12, -11], [-7, -8], [-4, -2], [-5, 4], [-10, 10]],
    [[-2, -13], [-7, -9], [-9, -2], [-4, 3], [-4, 12.5]],
  ][i];
  const leaves = stems.flatMap(([x, y], n) => [-1, 0, 1].map((side) => {
    const [lx, ly] = [x + side * 4 + between(rng, -1, 1), y + (side === 0 ? 3.4 : 0) + between(rng, -1.4, 1.4)];
    return [Math.max(-12, Math.min(5.5, lx)), Math.max(-12, Math.min(12, ly)), between(rng, 1.9, 2.8), (n * 3 + side + 1) % 3];
  }));
  // Three points and two notches: an ivy leaf, a drop at 16 px.
  const POINTS = [[-1.5, 1.05], [-0.75, 0.62], [0, 1.2], [0.75, 0.62], [1.5, 1.05], [2.9, 0.75]];
  const some = (list) => list.map(([x, y, r]) => {
    const turn = Math.atan2(y - stems[2][1], x + 5);
    return straight(POINTS.map(([a, k]) => polar(turn + a, r * k, [x, y])));
  }).join('');
  const shade = leaves.map(([x, y, r]) => straight([0, 1.6, 3.1, 4.7].map((a) => polar(a, r * 1.45, [x, y])))).join('');
  const stem = stems.slice(1).map((to, n) => sliver(stems[n], to, n % 2 ? 0.8 : -0.8, 1.7)).join('');
  return flat(shade, outline, 0.4) + flat(stem, detail, 0.9) + flat(some(leaves.filter(([, , , tone]) => tone)), body, 0.95) + flat(some(leaves.filter(([, , , tone]) => !tone)), accent, 0.85);
});

// Reliefs: carved into the wall, in no colour but the wall's own, darker where it is sunk and lighter where it stands
// out. Each is the same on both sides of the x axis, as it is seen from any side.

/** The outline of a shape, given its half [across, down], as it lies folded down from the wall, its top to the left. */
const middlePiece = (half) => straight([...half, ...half.map(([across, down]) => [-across, down]).reverse()].map(([across, down]) => [down, across]));
/** A shape beside the middle and its mirror image, both drawn the way round `middlePiece` is, so that overlaps don't cancel. */
const sidePieces = (points) => straight(points.map(([across, down]) => [down, across])) + straight(points.map(([across, down]) => [down, -across]).reverse());
/** What is sunk, then what stands out in it, then what is cut into that. */
const relief = ({ body, accent }, sunk, raised, cuts) => flat(sunk, body, 0.32) + flat(raised, accent, 0.2) + flat(cuts, body, 0.45);

/** A worn grotesque: a horned face, one with wings, and one with a mane and an open mouth. */
const gargoyle = (fills) => [
  relief(fills, middlePiece([[3.4, -13.6], [8, -13.6], [8.8, -8], [6.4, -3], [3, -1.8]]),
    middlePiece([[3.6, -9.4], [5, -6.4], [3.8, -3.2], [1.8, -2]]) + sidePieces([[1.6, -9.6], [4.4, -12.6], [6.8, -12.6], [6.2, -9.6], [4.4, -7.6]]),
    sidePieces([[1, -6.4], [3.8, -7.8], [3.4, -5.6]]) + middlePiece([[2.2, -4.2], [1.2, -2.6]])),
  relief(fills, middlePiece([[3, -11.6], [8, -14.4], [13.4, -12], [12.8, -5], [7, -3], [3, -1.8]]),
    middlePiece([[3, -10], [4, -6.6], [2.8, -3], [1.4, -2.2]]) + sidePieces([[4.8, -8.6], [8, -12.8], [12, -10.8], [11.6, -6.4], [9.6, -7.8], [8, -5], [6.4, -6.6], [4.6, -4.8]]),
    sidePieces([[0.8, -6.6], [3, -7.8], [2.8, -5.8]]) + middlePiece([[1.7, -4.2], [1, -2.8]])),
  relief(fills, middlePiece([[3, -14.4], [5, -12], [8, -12], [8, -9], [9.8, -7], [8, -4.6], [7, -1.6], [3, -1.8]]),
    middlePiece([[3, -11.6], [5.4, -9], [5.4, -5.4], [3, -2.4]]),
    sidePieces([[1.2, -8.4], [3.8, -9.4], [3.6, -7.4]]) + middlePiece([[1.4, -6.4], [2.6, -4.8], [1.4, -3.2]])),
];

/** A shallow niche: arched with a slab and a bowl, arched with an idol, and square with a standing stone. */
const wallAltar = (fills) => {
  const arch = (wide, top) => middlePiece([[wide * 0.4, top], [wide * 0.8, top + 1.8], [wide, top + 5], [wide, -1.8]]);
  const slab = middlePiece([[8.4, -3.8], [8.4, -1.8]]);
  return [
    relief(fills, arch(7, -13.6), slab + middlePiece([[3.4, -7], [2.2, -4]]), middlePiece([[2.2, -6.4], [1.4, -5.2]])),
    relief(fills, arch(6.6, -14.4), slab + middlePiece([[1.4, -12], [2.4, -10.6], [1.6, -8.8], [3.6, -7.6], [3, -4]]), sidePieces([[2.2, -6.6], [1.4, -4], [0.6, -4]])),
    relief(fills, middlePiece([[7.4, -12.4], [6.6, -1.8]]), slab + middlePiece([[1.6, -11], [2.8, -9.4], [2.8, -4]]), middlePiece([[1.4, -8.2], [1.4, -6.8]])),
  ];
};

/**
 * `draw`, moved `by` away from the wall. The client hangs a piece by the origin half way up the face, so its middle
 * belongs there: one drawn from the wall's edge (x = -1.8) toward the wall's top would reach over the rim.
 */
const outward = (by, draw) => (fills) => [draw(fills)].flat().map((inner) => `<g transform="translate(${by} 0)">${inner}</g>`);

const GENERIC = {
  body: { paints: 'the main mass', large: true },
  accent: { paints: 'the bright bit' },
  detail: { paints: 'shade or a second colour' },
  outline: { paints: 'the dark edge' },
};
const SCENERY = {
  lamp: { draw: lamp, fallbackColor: '#6a655c' },
  'wall-torch': { draw: wallTorch, fallbackColor: '#5c5852' },
  candles: { draw: candles, fallbackColor: '#8c8269' },
  'glowing-ooze': { draw: glowingOoze, fallbackColor: '#626a34', mark: true },
  lantern: { draw: lantern, fallbackColor: '#66625a' },
  'glow-worms': { draw: glowWorms, fallbackColor: '#7a8660', mark: true },
  'skull-candle': { draw: skullCandle, fallbackColor: '#948c78' },
  'witch-light': { draw: witchLight, fallbackColor: '#66686c' },
  lichen: { draw: lichen, fallbackColor: '#7f9a5a' },
  statue: { draw: statue, fallbackColor: '#9a958c' },
  gravestone: { draw: gravestone, fallbackColor: '#8b8f94' },
  stalagmite: { draw: stalagmite, fallbackColor: '#a3937a' },
  brazier: { draw: brazier, fallbackColor: '#e0762a' },
  banner: { draw: banner, fallbackColor: '#8a2a2a' },
  altar: { draw: altar, fallbackColor: '#c4bdae' },
  bunk: { draw: bunk, fallbackColor: '#7a5a3a' },
  'weapon-rack': { draw: weaponRack, fallbackColor: '#6a4a2a' },
  barrel: { draw: barrel, fallbackColor: '#8a5a2e' },
  crate: { draw: crate, fallbackColor: '#9a7340' },
  table: { draw: table, fallbackColor: '#7a5230' },
  tapestry: { draw: tapestry, fallbackColor: '#6a2a4a' },
  'candle-stand': { draw: candleStand, fallbackColor: '#5a5a62' },
  standard: { draw: standard, fallbackColor: '#7a2a44' },
  'offering-bowl': { draw: offeringBowl, fallbackColor: '#8a6a3a' },
  'kneeling-stone': { draw: kneelingStone, fallbackColor: '#77736b' },
  reeds: { draw: reeds, fallbackColor: '#6f8a42' },
  tree: { draw: tree, fallbackColor: '#5f7a3a' },
  'giant-mushroom': { draw: giantMushroom, fallbackColor: '#b06a5a' },
  bookcase: { draw: bookcase, fallbackColor: '#6a4a2a' },
  'hot-pool': { draw: hotPool, fallbackColor: '#4a98a8' },
  lava: { draw: lava, fallbackColor: '#d8481a' },
  'ore-cart': { draw: oreCart, fallbackColor: '#5a5e64' },
  sarcophagus: { draw: sarcophagus, fallbackColor: '#a8a294' },
  'floor-stain': { draw: floorStain, fallbackColor: '#3a2e22', mark: true },
  mould: { draw: mould, fallbackColor: '#6e7760', mark: true },
  scorch: { draw: scorch, fallbackColor: '#1c1815', mark: true },
  scuffs: { draw: scuffs, fallbackColor: '#8a7a66', mark: true },
  'floor-crack': { draw: floorCrack, fallbackColor: '#15110e', mark: true },
  weeds: { draw: weeds, fallbackColor: '#76794f', mark: true },
  fern: { draw: fern, fallbackColor: '#56694a', mark: true },
  puddle: { draw: puddle, fallbackColor: '#2c3337', mark: true },
  pebbles: { draw: pebbles, fallbackColor: '#6a6056', mark: true },
  gargoyle: { draw: outward(8, gargoyle), fallbackColor: '#0d0a08', mark: true },
  'wall-altar': { draw: outward(8, wallAltar), fallbackColor: '#0d0a08', mark: true },
  'wall-crack': { draw: outward(4, wallCrack), fallbackColor: '#15110e', mark: true },
  damp: { draw: outward(3, damp), fallbackColor: '#2c322c', mark: true },
  ivy: { draw: outward(5, ivy), fallbackColor: '#4e6238', mark: true },
};

const manifestPath = join(root, 'sprites.json');
const manifest = JSON.parse(readFileSync(manifestPath, 'utf8'));
for (const [name, { draw, fallbackColor, mark }] of Object.entries(SCENERY)) {
  const fills = { body: slot('body', fallbackColor), accent: slot('accent', '#d8c890'), detail: slot('detail', '#6a655c'), outline: OUTLINE };
  const file = `categories/${name}.svg`;
  // One drawing, or several shapes the client picks one of.
  const frames = [draw(fills)].flat();
  const symbols = frames.map((inner, i) => `<symbol id="${name}.static.${i}" viewBox="-16 -16 32 32">${mark ? inner : wrap(inner)}</symbol>\n`);
  writeFileSync(join(root, file), `<svg xmlns="http://www.w3.org/2000/svg" viewBox="-16 -16 32 32">\n${symbols.join('')}</svg>\n`);
  manifest.categories[name] = {
    kind: 'static', file, fallbackColor, slots: GENERIC, states: { static: { frames: frames.map((_, i) => `${name}.static.${i}`), frameMs: 0 } },
  };
}
writeFileSync(manifestPath, `${JSON.stringify(manifest, null, 2)}\n`);
console.log(`wrote ${Object.keys(SCENERY).length} categories`);
