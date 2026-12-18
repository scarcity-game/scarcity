// Draws categories/skeleton.svg: `npm run draw -- skeleton`.
// A humanoid of bones facing right: a round skull with two glowing sockets (accent), a spine with three
// wide ribs and gaps between them, a pelvis bar, chunky bone limbs and a rusty blade in the main hand.
// The gaps through the ribcage and the skull on a bare neck are what set it apart from `humanoid` (a
// solid body) and `spectre` (hooded, legless). Anchors as in humanoid.mjs: `head` is the skull's crown.
import { sheet, S, f, bar, held, shin, lying } from './kit.mjs';

const BONE = 3;
const joint = ([x, y], r = 1.9) => `<circle cx="${f(x)}" cy="${f(y)}" r="${r}" fill="${S.body}"/>`;

/**
 * t: the torso's shift right; b: its drop; squat: shorter from the top. legs: [hip, foot] x of the back and
 * front leg. off, main: hands. blade: the weapon's angle (deg, clockwise from right; -65 points up and forward).
 * dead: the eyes' glow gone out.
 */
function bones({ t = 0, b = 0, squat = 0, legs = [[-4, -4], [4, 4]], off = [-9, 4], main = [10, 4], blade = -60, tilt = 0, up = 0, dead = false }) {
  const top = -5 + b + squat;
  const [hx, hy] = [1 + t + tilt, -9 + b + squat];
  const shoulder = -2.5 + b + squat;
  const ankles = legs.map(([hip, foot]) => [foot, 13, shin([(hip + foot) / 2, 9.5], [foot, 13])]);
  const leg = ([hip, foot]) => {
    const knee = [(hip + foot) / 2, 9.5];
    const thigh = bar([hip + t * 0.3, 6 + b], knee, S.body, BONE);
    const shin = bar(knee, [foot, 13], S.body, BONE);
    return thigh.svg + shin.svg + `<rect x="${f(foot - 1.5)}" y="12" width="6" height="2.5" fill="${S.body}"/>`;
  };
  const offArm = bar([-4.5 + t, shoulder], off, S.body, 2.8);
  const mainArm = bar([5.5 + t, shoulder], main, S.body, 2.8);
  const sword = held(main, blade, 7, { fill: S.detail, width: 2.4, knob: 0 });
  const ribs = [top + 0.5, top + 3.8].map((y, i) =>
    `<rect x="${f(-4.5 + t)}" y="${f(y)}" width="10" height="2.4" fill="${S.body}"/>`).join('');
  const svg = [
    offArm.svg, joint(off, 2),
    leg(legs[0]), leg(legs[1]),
    `<rect x="${f(-1.3 + t)}" y="${f(top)}" width="2.6" height="${f(7 - top + b)}" fill="${S.body}"/>`,
    ribs,
    `<rect x="${f(-4 + t * 0.6)}" y="${f(5 + b)}" width="9" height="2.6" fill="${S.body}"/>`,
    `<circle cx="${f(hx)}" cy="${f(hy)}" r="5" fill="${S.body}"/>`,
    `<rect x="${f(hx - 2.2)}" y="${f(hy + 3.6)}" width="6" height="2.6" fill="${S.body}" stroke="none"/>`,
    `<circle cx="${f(hx + 2.7)}" cy="${f(hy - 0.8)}" r="1.5" fill="${dead ? S.outline : S.accent}" stroke="none"/>`,
    `<circle cx="${f(hx - 1.6)}" cy="${f(hy - 0.8)}" r="1.4" fill="${dead ? S.outline : S.accent}" stroke="none"/>`,
    sword.svg, mainArm.svg, joint(main, 2),
  ].join('');
  // Leg anchors as in humanoid.mjs: `leg.*` at the ankle, turned along the shin, and `foot.*`, upright. `main` is the front leg.
  const [legOff, legMain] = ankles;
  return {
    svg,
    anchors: {
      'leg.main': legMain, 'leg.off': legOff,
      'foot.main': [legMain[0], 12.4], 'foot.off': [legOff[0], 12.4],
      head: [hx, hy - 3.5],
      'hand.main': [...main, blade],
      'hand.off': [...off, offArm.deg],
      'hip.main': [6 + t, 5 + b],
      back: [-4 + t, shoulder + 1],
      impact: [hx + 3, hy - 5.5 - up],
    },
  };
}

const walk = { b: -1, off: [-9, 3], main: [9, 3], legs: [[-3.5, -3.5], [3.5, 3.5]] };
sheet('skeleton', {
  idle: [bones({}), bones({ b: 0.8, off: [-9, 5.6], main: [9, 5.6], blade: -50 })],
  moving: [
    bones({ off: [-9, 3], main: [5, 6], legs: [[-4.5, -7], [4, 7]] }),
    bones(walk),
    bones({ off: [-6, 6], main: [10, 3], legs: [[-3.5, -1], [3.5, 1.5]] }),
    bones(walk),
  ],
  acting: [
    bones({ t: -1.5, off: [-8.5, 3], main: [-7, -1], blade: -155, legs: [[-5, -7], [3, 4]] }),
    bones({ t: 0.5, off: [-4.5, 5], main: [6.5, -2], blade: -25, legs: [[-4, -7], [5, 8]] }),
  ],
  'acted-upon': [
    bones({ t: -2, tilt: -1, up: 1.5, off: [-10, -3], main: [8, -5], blade: -60, legs: [[-5.5, -7.5], [2, 3]] }),
    bones({ t: -3, b: 1, squat: 1, tilt: -1, up: 1.5, off: [-12, 6], main: [3, 5], blade: -30, legs: [[-6, -8], [1, 3]] }),
  ],
  // Destroyed, the glow gone from its eyes: fallen flat on its back with the blade dropped, then slumped in a heap.
  dead: [
    lying(bones({ dead: true, off: [-11, -2], main: [11, -3], blade: 40, legs: [[-4, -8], [4, 8]] }).svg, 90),
    lying(bones({ dead: true, b: 2, squat: 2, tilt: 1, off: [2, 8], main: [8, 7], blade: 170, legs: [[-4, 3], [3, 7]] }).svg, 70),
  ],
}, { sample: { body: '#d8d0bc', accent: '#5fd0c0', detail: '#8a8270', outline: '#1d1a14' } });
