// Draws categories/shambler.svg: `npm run draw -- shambler`.
// A shambling corpse facing right: stooped, with the head hanging forward and low on the shoulders, both arms
// stretched out ahead, a torn tunic with a ragged hem and a lolling gape for a mouth. Stooped with the arms
// out is the read; it differs from `humanoid` (upright, arms at the sides) and `skeleton` (bones). The undead
// of flesh (zombie, ghoul) are drawn as this. Same slots and anchors as humanoid.mjs.
import { sheet, paints, f, bar, shin, deadEye, lying } from './kit.mjs';
import { biped } from './bones.mjs';

const SLOTS = {
  skin: { paints: 'the face and hands' },
  hair: { paints: 'the hair on the top and back of the head' },
  eyes: { paints: 'the eye' },
  primary: { paints: 'the tunic', large: true },
  secondary: { paints: 'the belt, and the trim of worn gear (a hood, a lantern)' },
  limbs: { paints: 'the sleeves and legs', large: true },
  outline: { paints: 'the dark edge' },
};
/** Fallback colours, and the sample the sheet view draws it in: the player's. */
const SAMPLE = {
  skin: '#8fa07a', hair: '#3a3026', eyes: '#c8d07a', primary: '#6a6048',
  secondary: '#8a7a56', limbs: '#6f7c5e', outline: '#1d1f14',
};
const P = paints(SAMPLE);

/** A leg from the hip (top at y = top) to a foot on the ground pointing right. */
const leg = ([hip, foot], top) => `<polygon points="${f(hip - 2.2)},${f(top)} ${f(hip + 2.2)},${f(top)} `
  + `${f(foot + 2.2)},12 ${f(foot + 4.5)},14 ${f(foot - 2.2)},14" fill="${P.limbs}"/>`;

const hand = ([x, y]) => `<circle cx="${f(x)}" cy="${f(y)}" r="2" fill="${P.skin}"/>`;

/**
 * Hair on a head of radius 4.5 at (x, y): the crown and the back of the head, the face (front, lower) left
 * bare. It stays inside the head, so it changes the colours, not the silhouette.
 */
function hair(x, y) {
  const r = 4.5;
  const rim = [175, 200, 225, 250, 275, 300].map((deg) => {
    const a = (deg * Math.PI) / 180;
    return [x + r * Math.cos(a), y + r * Math.sin(a)];
  });
  const points = [...rim, [x + 0.6, y - 2.6], [x - 2.4, y - 0.8]];
  return `<polygon points="${points.map(([px, py]) => `${f(px)},${f(py)}`).join(' ')}" fill="${P.hair}"/>`;
}

/**
 * t: the torso's shift right (a lean); b: how far the torso drops (a bob); squat: how much shorter it gets
 * from the top. legs: [hip, foot] x of the back and front leg. off, main: the hands. Head and shoulders ride
 * the torso, so the head anchor and anything hung on it follow the pose.
 */
function person({ t = -2.5, b = 0, squat = 0, legs = [[-3.5, -3], [3.5, 4]], off = [10, 3], main = [12.5, -0.5], dead = false, droop = 0 }) {
  const top = -4 + b + squat;
  const stoop = 2.5;
  const [hx, hy] = [3.2 + t + droop, -6.5 + b + squat + droop * 0.8];
  const shoulder = -1.5 + b + squat;
  // An arm is a bar from shoulder to hand; its angle goes on the hand anchor for held gear.
  const offArm = bar([-2 + t + stoop, shoulder], off, P.limbs);
  const mainArm = bar([5 + t + stoop, shoulder], main, P.limbs);
  const svg = [
    leg(legs[0], 5 + b), leg(legs[1], 5 + b),
    `<polygon points="${f(-3 + t + stoop)},${f(top)} ${f(7 + t + stoop)},${f(top)} ${f(7 + t)},${f(4 + b)} ${f(5.4 + t)},${f(7.4 + b)} ${f(3.4 + t)},${f(5 + b)} ${f(1 + t)},${f(7.8 + b)} ${f(-1.4 + t)},${f(5.4 + b)} ${f(-3.4 + t)},${f(7.2 + b)} ${f(-6 + t)},${f(4 + b)}" fill="${P.primary}"/>`,
    `<rect x="${f(-5.2 + t + 0.4)}" y="${f(1 + b + squat * 0.5)}" width="11.6" height="1.8" fill="${P.secondary}" stroke="none"/>`,
    offArm.svg, hand(off),
    `<circle cx="${f(hx)}" cy="${f(hy)}" r="4.5" fill="${P.skin}"/>`,
    hair(hx, hy),
    dead ? deadEye(hx + 2.2, hy - 0.4) : `<circle cx="${f(hx + 2.4)}" cy="${f(hy - 0.8)}" r="1.5" fill="${P.eyes}" stroke="none"/>`
      + `<polygon points="${f(hx + 1)},${f(hy + 2)} ${f(hx + 4.2)},${f(hy + 1.8)} ${f(hx + 3.4)},${f(hy + 3.6)}" fill="${P.eyes}" stroke="none"/>`,
    mainArm.svg, hand(main),
  ].join('');
  // Each leg's anchors: `leg.*` at the ankle, turned along the shin (leggings, greaves), and `foot.*` at the
  // ankle, upright (boots). `main` is the front leg.
  const [legOff, legMain] = legs.map(([hip, foot]) => [foot, 12, shin([hip, 5 + b], [foot, 12])]);
  return {
    svg,
    anchors: {
      'leg.main': legMain, 'leg.off': legOff,
      'foot.main': [legMain[0], 12], 'foot.off': [legOff[0], 12],
      head: [hx, hy - 1.5],
      'hand.main': [...main, mainArm.deg],
      'hand.off': [...off, offArm.deg],
      'hip.main': [10 + t, 3 + b],
      back: [-5 + t, shoulder + 1],
      // The effect's icon lands up and forward of the head, clear of the face.
      impact: [hx + 3, hy - 4],
    },
  };
}

const walk = { b: -0.6, off: [10, 3.5], main: [12.5, 0.5], legs: [[-2, -2], [2.5, 3]] };
sheet('shambler', {
  idle: [person({}), person({ b: 0.8, droop: 0.8, off: [10, 4.5], main: [12.5, 1.5] })],
  // A shuffle: short steps, the arms swaying up and down ahead of it.
  moving: [
    person({ off: [9, 1], main: [12, -2.5], legs: [[-4, -6], [3, 5]] }),
    person(walk),
    person({ off: [10, 5], main: [13, 2], legs: [[-1, 1], [2, -1]] }),
    person({ ...walk, off: [9.5, 2.5], main: [12, -1] }),
  ],
  // Rears the arms back, then lunges, the arms clawing down and the whole body flung forward.
  acting: [
    person({ t: -4, off: [5, -10], main: [9, -12], legs: [[-4, -6], [3, 4]] }),
    person({ t: 0, droop: 1.5, off: [12, 6], main: [14, 4], legs: [[-4, -6], [4, 8]] }),
  ],
  // Struck: thrown back with the head lolling, then slumped forward with the arms hanging.
  'acted-upon': [
    person({ t: -5, droop: -1.5, off: [2, -5], main: [5, -8], legs: [[-5, -7], [2, 3]] }),
    person({ t: -3, b: 1, squat: 1, droop: 2, off: [7, 7], main: [10, 7], legs: [[-5, -7], [1, 3]] }),
  ],
  // Dead, seen from above: on its back with the arms reaching up, curled on its side, face down with the arms ahead.
  dead: [
    lying(person({ dead: true, off: [-8, -6], main: [9, -8], legs: [[-3.5, -9], [3.5, 8]] }).svg, 90),
    lying(person({ dead: true, b: 1, squat: 1, off: [3, 6], main: [9, 7], legs: [[-3, 3], [3, 8]] }).svg, 90),
    lying(person({ dead: true, off: [-4, -12], main: [7, -12], legs: [[-3, -5], [3, 5]] }).svg, -90),
  ],
  bones: biped(),
}, { slots: SLOTS, sample: SAMPLE, fit: true });
