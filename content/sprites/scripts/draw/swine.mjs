// Draws categories/swine.svg: `npm run draw -- swine`.
// A boar facing right: one heavy wedge of a body, high at the shoulders under a ragged bristle ridge (detail) and
// falling away to a low rump; no neck, a big head carried low with a long snout ending in a flat disc (detail),
// tusks curving up past it (accent), small ears, short legs on dark hooves and a thin tail.
// The saw-toothed back, the tusks and the flat snout set it apart from `canine`, `bear` and `rodent` (smooth
// backs, pointed or round muzzles) and `ungulate` (a slim body high on long legs).
// Anchors: `head` (between the ears), `back` (a saddle or pack), `impact`.
import { sheet, S, f, leaf, limbs, turn, deadEye, lying } from './kit.mjs';
import { quadruped } from './bones.mjs';

/** A path `d` of commands, each a letter and its points, moved by `place`. */
const path = (commands, place) =>
  `${commands.map(([c, ...points]) => `${c}${points.map((p) => place(p).map(f).join(' ')).join(' ')}`).join('')}Z`;

/**
 * body: [x, y] of the middle; head: [x, y] (the cheek's centre); tilt: degrees the head is turned (down positive);
 * legs: [x, foot y] four times, back to front (the top rides the body; a third value is the hoof's x, a leg stuck
 * out at an angle); tail: [dx, dy] of the tip from the rump; ridge: how far the bristles stand; dead: a crossed-out eye.
 */
function boar({ body: [bx, by], head: [hx, hy], tilt = 0, legs, tail = [-2.8, 2.4], ridge = 1, flinch = false, dead = false }) {
  const onBody = ([x, y]) => [bx + x, by + y];
  const onHead = (p) => turn([p], tilt)[0].map((v, i) => v + [hx, hy][i]);
  const at = (p) => onHead(p).map(f).join(' ');
  const legD = legs.map(([x, y, fx = x]) => [[x, by + 3], [fx, y]]);
  const hooves = legs.map(([x, y, fx = x]) => {
    const len = Math.hypot(fx - x, y - by - 3) || 1;
    return [[fx - ((fx - x) / len) * 1.2, y - ((y - by - 3) / len) * 1.2], [fx, y]];
  });
  const rump = onBody([-8, -0.5]);
  const tip = [rump[0] + tail[0], rump[1] + tail[1]];
  const tailD = `M${rump.map(f).join(' ')}L${tip.map(f).join(' ')}`;
  // The bristles: teeth from the rump to the brow, the tallest over the shoulders.
  const teeth = [[-7.4, -2], [-6.8, -7], [-4.6, -6], [-3.6, -10.4], [-0.8, -8], [1, -12.4], [3, -8.6], [6.4, -11], [6, -6]];
  const bristles = teeth.map(([x, y], i) => onBody([x, i % 2 ? -5 + (y + 5) * ridge : y]));
  const body = path([
    ['M', [-8.5, 0]], ['Q', [-8.5, -5], [-4, -6]], ['Q', [1, -10], [5, -8.5]], ['Q', [9, -6], [8, 1]],
    ['Q', [7, 6.5], [2, 6.5]], ['L', [-5, 5.5]], ['Q', [-8.5, 4.5], [-8.5, 0]],
  ], onBody);
  const head = path([
    ['M', [-4, -4]], ['Q', [1, -5.5], [3, -2.5]], ['L', [8, -0.5]], ['L', [8, 4]], ['Q', [3, 6], [0, 5.5]], ['Q', [-5, 3], [-4, -4]],
  ], onHead);
  const disc = onHead([8.2, 1.7]);
  const eye = onHead([0.4, -1.4]);
  const ear = onHead([-2.6, -3.6]);
  return {
    svg: [
      `<path d="${tailD}" fill="none" stroke-width="3.5"/><path d="${tailD}" fill="none" stroke="${S.body}" stroke-width="1.5"/>`,
      `<circle cx="${f(tip[0])}" cy="${f(tip[1])}" r="1.2" fill="${S.detail}"/>`,
      limbs(legD, S.body, 2.8),
      limbs(hooves, S.detail, 2.8),
      // The teeth are the body's colour, so the saw edge holds on dark ground; the dark mane lies inside them.
      `<polygon points="${bristles.map((p) => p.map(f).join(',')).join(' ')}" fill="${S.body}"/>`,
      `<path d="${body}" fill="${S.body}"/>`,
      `<polygon points="${[...bristles, ...[[4, -5], [-2, -4]].map(onBody)].map((p) => p.map(f).join(',')).join(' ')}" fill="${S.detail}" stroke="none"/>`,
      `<path d="${head}" fill="${S.body}"/>`,
      `<path d="${leaf(ear[0], ear[1], 5, 2.2, tilt - 115)}" fill="${S.body}"/>`,
      `<ellipse cx="${f(disc[0])}" cy="${f(disc[1])}" rx="1.8" ry="3.1" transform="rotate(${f(tilt)} ${disc.map(f).join(' ')})" fill="${S.detail}"/>`,
      `<path d="M${at([1.6, 3.2])}Q${at([7.4, 4.8])} ${at([6.8, -5])}Q${at([4.6, 0.4])} ${at([1.4, 0.8])}Z" fill="${S.accent}"/>`,
      dead ? deadEye(eye[0], eye[1], 2.4) : `<circle cx="${f(eye[0])}" cy="${f(eye[1])}" r="1.1" fill="${S.accent}" stroke="none"/>`,
    ].join(''),
    anchors: {
      head: onHead([-1.5, -5]),
      back: onBody([-2.5, -7.5]),
      impact: flinch ? [hx - 1, hy - 8] : [hx + 1, hy - 7],
    },
  };
}

const legsAt = (xs, y = 11.5) => xs.map((x) => [x, y]);
const stand = legsAt([-9, -5.5, 0.5, 4]);
const base = { body: [-2.5, 0], head: [4.2, 1], legs: stand };
const stride = { ...base, legs: [[-10.5, 11], [-4, 9.5], [-0.5, 9.5], [6, 11]] };
const gather = { ...base, body: [-2.5, -1], head: [4.2, 0.4], legs: [[-7, 10], [-3, 11], [1, 11], [3, 10]] };
sheet('swine', {
  // At rest, and rooting: the snout down.
  idle: [
    boar(base),
    boar({ ...base, head: [4, 2.2], tilt: 14, tail: [-3, -1.6] }),
  ],
  // A trot.
  moving: [
    boar(stride),
    boar(gather),
    boar({ ...base, legs: [[-6, 9.5], [-9, 11], [5, 11], [2, 9.5]] }),
    boar({ ...gather, legs: [[-10, 10], [-6, 10], [3, 11], [6, 10]] }),
  ],
  // Head down and bristles up for the charge, then the rip upward with the tusks.
  acting: [
    boar({ ...base, body: [-3, 0], head: [3.3, 3], tilt: 26, ridge: 1.2, legs: legsAt([-10, -7, 1, 5]), tail: [-2, -3.6] }),
    boar({ ...base, body: [-2, 0], head: [4, -2], tilt: -28, ridge: 1.2, legs: [[-10, 11.5], [-7, 11.5], [2, 11], [6, 10]] }),
  ],
  // Struck: thrown back on its haunches with the snout up, then slumped on splayed legs.
  'acted-upon': [
    boar({ body: [-3, 1.5], head: [2.4, -1], tilt: -30, legs: [[-10, 11.5], [-6, 11.5], [2, 8], [5, 9.5]], tail: [-2, 1], flinch: true }),
    boar({ body: [-2.5, 3.5], head: [4.2, 4.5], tilt: 8, ridge: 0.5, legs: [[-9, 11.5, -12], [-5, 11.5, -6], [0, 11.5, 2], [4, 11.5, 8]], tail: [-2, 4], flinch: true }),
  ],
  // Dead, on its side with the legs stiff; rolled on its back with the legs in the air.
  dead: [
    boar({ dead: true, ...base, ridge: 0.7, legs: [[-7, 10, -11], [-4, 11, -6], [2, 11, 4], [5, 10, 10]], tail: [-4, 1] }).svg,
    lying(boar({ dead: true, body: [-2, 0], head: [4.2, -1], tilt: -20, ridge: 0.5, legs: [[-7, 10, -11], [-4, 11, -5], [1, 11, 1], [4, 10, 8]] }).svg, 180),
  ],
  bones: quadruped({ snout: 8, tail: 3, legs: 6, tusks: true }),
}, { sample: { body: '#7a5a4a', accent: '#e0d6ba', detail: '#3f2c1d', outline: '#1a120b' } });
