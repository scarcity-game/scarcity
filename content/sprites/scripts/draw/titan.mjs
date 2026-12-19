// Draws categories/titan.svg: `npm run draw -- titan`.
// A giant person facing right, filling the box: a small head with a heavy brow and a big beard, huge square
// shoulders, thick arms hanging to the knees and stout legs. The people-shaped giants (hill, frost) are drawn
// as this; it differs from `humanoid` (a round head on a slim body) by the tiny head over wide shoulders and
// the beard, and from `giant` (a hunched, long-armed brute) by standing upright. Same slots and anchors as
// humanoid.mjs: `head`, `hand.main` and `hand.off` (with the forearm's angle), `hip.main`, `back`, `impact`,
// and the leg and foot anchors for leggings and boots.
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
  skin: '#c9a384', hair: '#8a5a32', eyes: '#231b14', primary: '#6f6a55',
  secondary: '#a8895a', limbs: '#5c5a48', outline: '#231b14',
};
const P = paints(SAMPLE);

/** A leg from the hip (top at y = top) to a foot on the ground pointing right. */
const leg = ([hip, foot], top) => `<polygon points="${f(hip - 2.6)},${f(top)} ${f(hip + 2.6)},${f(top)} `
  + `${f(foot + 2.6)},12 ${f(foot + 5)},14 ${f(foot - 2.6)},14" fill="${P.limbs}"/>`;

const hand = ([x, y]) => `<circle cx="${f(x)}" cy="${f(y)}" r="2.6" fill="${P.skin}"/>`;

/**
 * Hair on a head of radius 4.5 at (x, y): the crown and the back of the head, the face (front, lower) left
 * bare. It stays inside the head, so it changes the colours, not the silhouette.
 */
function hair(x, y) {
  const r = 3.8;
  const rim = [175, 200, 225, 250, 275, 300].map((deg) => {
    const a = (deg * Math.PI) / 180;
    return [x + r * Math.cos(a), y + r * Math.sin(a)];
  });
  const points = [...rim, [x + 0.6, y - 2.6], [x - 2.4, y - 0.8]];
  return `<polygon points="${points.map(([px, py]) => `${f(px)},${f(py)}`).join(' ')}" fill="${P.hair}"/>`;
}

/** A big beard hanging from the face over the chest: the lower front of the head, down to a point. */
const beard = (x, y) => `<polygon points="${f(x - 1.6)},${f(y + 1.2)} ${f(x + 3.4)},${f(y + 0.4)} ${f(x + 3.8)},${f(y + 3.2)} ${f(x + 1.2)},${f(y + 8)} ${f(x - 2.6)},${f(y + 3.6)}" fill="${P.hair}"/>`;

/**
 * t: the torso's shift right (a lean); b: how far the torso drops (a bob); squat: how much shorter it gets
 * from the top. legs: [hip, foot] x of the back and front leg. off, main: the hands. Head and shoulders ride
 * the torso, so the head anchor and anything hung on it follow the pose.
 */
function person({ t = 0, b = 0, squat = 0, legs = [[-3.5, -3.5], [3.5, 3.5]], off = [-8.5, 5], main = [10, 5], dead = false }) {
  const top = -6 + b + squat;
  const [hx, hy] = [1.5 + t, -8.5 + b + squat];
  const shoulder = -3 + b + squat;
  // An arm is a bar from shoulder to hand; its angle goes on the hand anchor for held gear.
  const offArm = bar([-5.5 + t, shoulder], off, P.limbs, 5);
  const mainArm = bar([7 + t, shoulder], main, P.limbs, 5);
  const svg = [
    offArm.svg, hand(off),
    leg(legs[0], 5 + b), leg(legs[1], 5 + b),
    `<polygon points="${f(-7 + t)},${f(top + 1.5)} ${f(-3 + t)},${f(top)} ${f(5 + t)},${f(top)} ${f(9 + t)},${f(top + 1.5)} ${f(8 + t)},${f(6 + b)} ${f(-7 + t)},${f(6 + b)}" fill="${P.primary}"/>`,
    `<rect x="${f(-7 + t)}" y="${f(2 + b + squat * 0.5)}" width="15" height="2.4" fill="${P.secondary}" stroke="none"/>`,
    `<circle cx="${f(hx)}" cy="${f(hy)}" r="3.8" fill="${P.skin}"/>`,
    hair(hx, hy),
    beard(hx, hy),
    dead ? deadEye(hx + 1.8, hy - 0.8) : `<circle cx="${f(hx + 2.2)}" cy="${f(hy - 1)}" r="1" fill="${P.eyes}" stroke="none"/>`,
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

const walk = { b: -1, off: [-8.5, 4], main: [9.5, 4], legs: [[-2, -2], [2.5, 2.5]] };
sheet('titan', {
  idle: [person({}), person({ b: 0.8, off: [-7, 5.6], main: [9, 5.6] })],
  moving: [
    person({ off: [-8, 3], main: [4, 5.5], legs: [[-4.5, -7], [4, 7]] }),
    person(walk),
    person({ off: [-4, 6], main: [10, 3], legs: [[-1, 2], [1.5, -1.5]] }),
    person(walk),
  ],
  // Wind up overhead, then strike forward.
  acting: [
    person({ t: -1.5, off: [-8.5, 3], main: [-4.5, -13], legs: [[-5, -7], [3, 4]] }),
    person({ t: 1.5, off: [-4.5, 5], main: [13, -3], legs: [[-4, -7], [5, 9]] }),
  ],
  // Struck: thrown back with the arms flung up, then cowering low.
  'acted-upon': [
    person({ t: -2, off: [-11, -4], main: [6, -8], legs: [[-5.5, -7.5], [2, 3]] }),
    person({ t: -3, b: 1, squat: 1, off: [-12, 6], main: [3, 4], legs: [[-6, -8], [1, 3]] }),
  ],
  // Dead, seen from above: sprawled on its back, curled on its side, face down with the arms over the head.
  dead: [
    lying(person({ dead: true, off: [-11, -3], main: [12, -5], legs: [[-3.5, -9], [3.5, 8]] }).svg, 90),
    lying(person({ dead: true, b: 1, squat: 1, off: [3, 6], main: [9, 7], legs: [[-3, 3], [3, 8]] }).svg, 90),
    lying(person({ dead: true, off: [-4, -12], main: [7, -12], legs: [[-3, -5], [3, 5]] }).svg, -90),
  ],
  bones: biped(),
}, { slots: SLOTS, sample: SAMPLE, fit: true });
