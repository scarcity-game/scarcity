// Draws categories/drake.svg: `npm run draw -- drake`.
// A wingless drake facing right, between a crocodile and a monitor: a long low trunk with the belly near the
// ground, short thick legs bent outward with claws, a long thick tail that sweeps and curls up at its tip, and a
// long toothed wedge head carried low and forward. Two horns swept back along the skull and a crest of spines
// from the neck to the tail (accent) make it heavier and spikier than `lizard` (small, thin, splayed); it has
// no wings or long neck as `dragon` has, and no legs to stand high on. Anchors: `head`, `back`, `mouth`, `impact`.
import { sheet, S, f, tube, turn, limbs, deadEye, lying } from './kit.mjs';
import { quadruped } from './bones.mjs';

/** Closed polygons as one path's `d`. */
const d = (...polygons) => polygons.map((pts) => `M${pts.map(([x, y]) => `${f(x)} ${f(y)}`).join('L')}Z`).join('');
const path = (shape, fill, extra = '') => `<path d="${shape}" fill="${fill}"${extra}/>`;

/** A claw pointing on from the toe `[x, y]`. */
const claw = ([x, y]) => [[x, y - 1], [x + 2, y + 0.9], [x - 0.2, y + 0.9]];

/**
 * Legs as [hip, knee, ankle, toe], from the standing pose: the hind knee sticks out forward, the front elbow back.
 * `far` legs are the other side's.
 */
const stand = {
  hind: [[-4, 4.2], [-2.6, 6], [-5.2, 7.9], [-3.4, 8.2]],
  front: [[3.6, 4.2], [2.4, 6.2], [5, 7.9], [6.8, 8.2]],
  farHind: [[-2, 4], [0, 5.6], [-2, 7.3], [-0.2, 7.6]],
  farFront: [[5.6, 3.6], [6, 5.4], [8.6, 7], [10.4, 7.3]],
};
const step = ([hip, knee, ankle, toe], lift) => [hip,
  [knee[0] + lift * 0.3, knee[1] - lift * 0.5],
  [ankle[0] + lift * 0.6, ankle[1] - lift],
  [toe[0] + lift * 0.6, toe[1] - lift]];

/**
 * The trunk and tail as one outline, so no line runs across them: the back from the root of the tail forward to
 * the chest, then the belly back again.
 */
const BACK = [[-6, -2], [-3, -4.4], [0.8, -4.6], [4.6, -3], [7.2, 0.6]];
const BELLY = [[6, 3.4], [2.4, 4.8], [-2.4, 5], [-5.8, 3.8]];

/** The tail beyond the trunk, its top edge and its underside: sweeping back and up (`sway` moves the tip). */
const sweep = (sway) => ({
  top: [[-15, 2 - sway], [-13.2, 4.2 - sway * 0.4], [-10.8, 3.8 + sway * 0.2], [-8.4, 1.4]],
  bottom: [[-8.6, 6 + sway * 0.1], [-11.6, 7.6 + sway * 0.2], [-14.2, 6.6 - sway * 0.4]],
});

/** A dead drake's tail, curled in under the belly: a shape of its own. */
const CURL = [[-4, 0.6], [-9.5, 1.8], [-11.5, 6.6], [-7, 9.4], [-1, 8.8]];

/**
 * dx: the whole body's shift; lift: [hind, front] feet raised in a step; sway: the tail tip's height; jaw: how
 * far the mouth gapes, in degrees; rear: how far the head and shoulders rise; nod: the head alone raised (or,
 * negative, lowered); crouch: the belly lowered to the ground; legs: other leg points than standing; curl: the
 * tail curled in; dead: a crossed-out eye.
 */
function drake({ dx = 0, lift = [0, 0], sway = 0, jaw = 8, rear = 0, nod = 0, crouch = 0, legs, curl = false, dead = false }) {
  // Rearing lifts a point the more, the further forward it is.
  const up = ([x, y]) => [x + dx, y + crouch - rear * Math.min(1, Math.max(0, (x + 6) / 12))];
  const at = (pts) => pts.map(up);
  const planted = legs ?? {
    hind: step(stand.hind, lift[0]),
    front: step(stand.front, lift[1]),
    farHind: step(stand.farHind, lift[1]),
    farFront: step(stand.farFront, lift[0]),
  };
  // Hips ride with the body; feet stay on the ground, and the front ones leave it when it rears.
  const leg = ([hip, ...rest], raised) => [up(hip), ...rest.map(([x, y]) => [x + dx + raised * 0.25, y - raised * 0.55])];
  const hind = leg(planted.hind, 0);
  const front = leg(planted.front, rear);
  const farHind = leg(planted.farHind, 0);
  const farFront = leg(planted.farFront, rear);

  const [hx, hy] = up([6.6, 1.4 - nod]);
  // The head's own points, turned about the jaw's hinge: rearing tips it up a little.
  const hinge = [hx, hy + 1];
  const head = (pts, deg) => turn(pts.map(([x, y]) => [hx + x, hy + y]), deg - rear * 2 - nod * 4, hinge);
  const gape = -jaw * 0.4;
  const skull = head([[-2, -2], [0.6, -3.4], [2.8, -3], [3.8, -1.6], [6.4, -1.4], [7.4, -1.9], [8.3, -0.5], [8, 1], [0, 1.6], [-2.2, 1]], gape);
  const lower = head([[-2, 0.8], [1, 1.4], [7.6, 0.9], [6.8, 2.5], [2, 3.8], [-1.8, 3.4]], jaw * 0.6);
  const teeth = head([[2, 1.3], [2.8, 2.9], [3.7, 1.2], [4.6, 2.8], [5.5, 1.1], [6.4, 2.6], [7.4, 0.9]], gape);
  const under = head([[2.4, 1.5], [3.3, 0], [4.2, 1.4], [5.2, -0.1], [6.2, 1.3]], jaw * 0.6);
  const throat = head([[0, 1], [7.6, 0.4]], gape).concat(head([[6.8, 1.6], [0, 1.8]], jaw * 0.6));
  const [eye] = head([[1.4, -1.2]], gape);
  const horn = (base, bend, tip, back, root) => {
    const [a, b, c, e, g] = head([base, bend, tip, back, root], gape * 0.5).map(([x, y]) => `${f(x)} ${f(y)}`);
    return `M${a}Q${b} ${c}Q${e} ${g}Z`;
  };

  // Spines along the top, swept back, the tallest over the hips: [x, y of the root, height].
  const tail = curl ? { top: [], bottom: [] } : sweep(sway);
  const crest = [[-11, 3.6, 2.8], [-6.8, -1, 3.8], [-2.6, -4, 4]]
    .map(([x, y, h]) => at([[x - 2, y + 1.4], [x - 1.9, y - h], [x + 2.2, y + 0.4]]));

  const svg = [
    limbs([farHind, farFront], S.detail, 2.6),
    curl ? path(tube(at(CURL), [6, 4.2, 2.8, 2, 0]), S.body) : '',
    path(d(at([...tail.top, ...BACK, ...BELLY, ...tail.bottom])), S.body),
    path(d(...crest), S.accent),
    limbs([hind, front], S.body, 2.4),
    jaw ? path(d(throat), S.outline) : '',
    path(d(lower), S.detail),
    path(d(skull), S.body),
    // Claws and teeth, in one path to keep the frame small.
    path(d(claw(hind[3]), claw(front[3]), teeth, ...(jaw > 20 ? [under] : [])), S.accent, ' stroke="none"'),
    path(horn([0, -1.6], [-3.2, -3.4], [-7.2, -3.6], [-3.2, -1], [-1.2, 0.4])
      + horn([1.6, -3], [-1.4, -7.4], [-6.6, -8.4], [-2.6, -4.6], [-1.6, -1.6]), S.accent),
    dead ? deadEye(eye[0], eye[1], 2.4) : `<circle cx="${f(eye[0])}" cy="${f(eye[1])}" r="1" fill="${S.accent}" stroke="none"/>`,
  ].join('');
  const [mouth] = head([[8, 1.2]], jaw * 0.2);
  return {
    svg,
    anchors: { impact: [hx + 1, hy - 5.5], head: [eye[0] - 0.4, eye[1] - 2], back: up([-1.5, -4]), mouth },
  };
}

/** Legs stuck out stiff, for the dead on their side and back. */
const stiff = {
  hind: [[-5.5, 3], [-4.5, 6.5], [-7.5, 9.5], [-9, 11]],
  front: [[4, 3], [5, 6.5], [8, 9], [9.5, 10.5]],
  farHind: [[-3, 3], [-1.5, 6], [-2.5, 9.5], [-1, 10.8]],
  farFront: [[6, 2.5], [8.5, 5], [11.5, 6], [13, 7]],
};

sheet('drake', {
  idle: [drake({}), drake({ nod: 0.8, sway: 1.8 })],
  moving: [
    drake({ lift: [2.2, 0], sway: 1.5 }),
    drake({ nod: 0.4 }),
    drake({ lift: [0, 2.2], sway: -1.2 }),
    drake({ nod: 0.4 }),
  ],
  // Rears on its hind legs to bite, then comes down with the jaws wide.
  acting: [drake({ rear: 6, dx: -0.3, sway: -0.5, jaw: 10 }), drake({ jaw: 40, dx: 0.2, sway: 2, crouch: 0.6 })],
  // Struck: thrown back with the head flung up; then pressed flat, the head on the ground.
  'acted-upon': [drake({ rear: 2.5, nod: 3, dx: -0.3, sway: 3, jaw: 14 }), drake({ crouch: 2, nod: -0.6, dx: -0.3, sway: -0.6 })],
  // Dead: on its side with the legs stiff; on its back, legs in the air; curled round on itself.
  dead: [
    drake({ dead: true, legs: stiff, jaw: 8, sway: 2 }).svg,
    lying(drake({ dead: true, legs: stiff, jaw: 24, sway: -2.5, nod: -1.5 }).svg, 180),
    lying(drake({ dead: true, curl: true, crouch: 1.5, nod: -4 }).svg, 40),
  ],
  bones: quadruped({ snout: 8, tail: 13, splay: true, horns: true }),
}, { fit: true, sample: { body: '#7e6a3e', accent: '#d6a032', detail: '#524528', outline: '#1c160a' } });
