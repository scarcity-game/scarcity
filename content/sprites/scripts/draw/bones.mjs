// The `bones` poses of a category: a skeleton lying where a creature with bones rotted away (docs/creatures.md,
// "Corpses"). Seen from above and turned by the client, so any angle reads. Every category with bones draws
// its poses from one body plan here (`biped`, `quadruped`, `serpent`, `bird`, with wings or a tail as options),
// so all skeletons share one look: bone-coloured sticks with knobbed ends under an outline, and a skull.
// A bones frame paints only with `bone` (the manifest's `remains.bones.colours`) and `outline`.
import { S, f, turn, leaf } from './kit.mjs';

/** The bone colour slot: the manifest's `remains` sets it for every category alike. */
export const BONE = 'var(--sprite-bone, #d8ceb4)';

const DARK = S.outline;
/** A knob's width: a round-capped dot at each end of a long bone. */
const KNOB = 3.2;

/**
 * A pile of sticks (long bones, ribs, spines), drawn as one outline path and one bone path per width, so a
 * whole skeleton costs a few elements. A bone's knobbed ends are dots: a round-capped stroke of a tiny segment.
 */
class Pile {
  constructor() {
    this.byWidth = new Map();
    this.knobs = new Set();
  }

  /** A polyline `w` wide. */
  stick(points, w = 1.8) {
    const d = points.map(([x, y], i) => `${i ? 'L' : 'M'}${f(x)} ${f(y)}`).join('');
    this.byWidth.set(w, (this.byWidth.get(w) ?? '') + d);
    return this;
  }

  /** A long bone from a to b, `w` wide, with a knob at each end (one knob where two bones meet). */
  bone(a, b, w = 2) {
    this.stick([a, b], w);
    for (const [x, y] of [a, b]) {
      const key = `${f(x)} ${f(y)}`;
      if (this.knobs.has(key)) continue;
      this.knobs.add(key);
      this.byWidth.set(KNOB, `${this.byWidth.get(KNOB) ?? ''}M${key}H${f(x + 0.1)}`);
    }
    return this;
  }

  /** A chain of long bones through `joints` (a limb: hip, knee, foot). */
  limb(joints, w = 2) {
    for (let i = 1; i < joints.length; i += 1) this.bone(joints[i - 1], joints[i], w);
    return this;
  }

  /**
   * Ribs along the spine `points` from index `from` to `to`: `n` pairs (or singles when `sides` is [1] or [-1]),
   * `length` long at the middle and shorter at the ends, slanting back toward the tail end.
   */
  ribs(points, { from = 0, to = points.length - 1, n = 4, length = 5, sides = [1, -1], w = 1.6 } = {}) {
    for (let k = 0; k < n; k += 1) {
      const t = from + ((to - from) * (k + 0.5)) / n;
      const i = Math.min(points.length - 2, Math.floor(t));
      const [ax, ay] = points[i];
      const [bx, by] = points[i + 1];
      const frac = t - i;
      const [x, y] = [ax + (bx - ax) * frac, ay + (by - ay) * frac];
      const len = Math.hypot(bx - ax, by - ay) || 1;
      const [ux, uy] = [(bx - ax) / len, (by - ay) / len];
      const l = length * (0.7 + 0.3 * Math.sin(Math.PI * ((k + 0.5) / n)));
      for (const s of sides) {
        const [nx, ny] = [-uy * s, ux * s];
        this.stick([[x, y], [x + nx * l + ux * 1.5, y + ny * l + uy * 1.5]], w);
      }
    }
    return this;
  }

  /** The outline passes, widest first, then the bone passes on top. */
  svg() {
    const widths = [...this.byWidth.keys()].sort((a, b) => b - a);
    const path = (w, stroke, extra) => `<path d="${this.byWidth.get(w)}" fill="none" stroke-width="${f(w + extra)}"${stroke}/>`;
    return widths.map((w) => path(w, '', 3)).join('') + widths.map((w) => path(w, ` stroke="${BONE}"`, 0)).join('');
  }
}

export const pile = () => new Pile();

/**
 * A skull at (x, y) facing `deg` (0 = right), `size` 1 for a 4-unit cranium. `kind`: `round` (a person's,
 * seen from the front, so it reads as a skull at any angle), `long` (a beast's, in profile, its snout `snout`
 * long), `beak` (a bird's). `horns`: two horns back from the crown; `tusks`: a boar's, up from the jaw of a `long` one.
 */
export function skull(x, y, { kind = 'round', deg = 0, size = 1, snout = 5, horns = false, tusks = false } = {}) {
  const parts = SKULLS[kind]({ snout, horns, tusks });
  return `<g transform="translate(${f(x)} ${f(y)}) rotate(${f(deg)}) scale(${f(size)})">${parts}</g>`;
}

const hornPair = `<path d="${leaf(-1.5, -3, 5, 1.4, -150)}${leaf(1.5, -3, 5, 1.4, -30)}"/>`;
/** Shapes sharing one fill: bone-coloured parts, or the dark holes (no stroke). */
const boneG = (inner) => `<g fill="${BONE}">${inner}</g>`;
const holes = (inner) => `<g fill="${DARK}" stroke="none">${inner}</g>`;

const SKULLS = {
  // From the front: a dome, a narrower jaw under it, two big sockets and a nose.
  round: ({ horns }) => boneG(`${horns ? hornPair : ''}<path d="M-2.6 1H2.6V3.6Q2.6 4.6 1.6 4.6H-1.6Q-2.6 4.6 -2.6 3.6Z"/><circle r="4"/>`)
    + holes('<circle cx="-1.6" cy="0.4" r="1.3"/><circle cx="1.6" cy="0.4" r="1.3"/><path d="M0 2L-0.6 3.2H0.6Z"/>'),
  // In profile, facing right: a cranium, a snout tapering forward with a row of teeth, a socket.
  long: ({ snout, horns, tusks }) => {
    const pts = [[0, -2.8], [snout + 2.5, -1], [snout + 3, 0.6], [snout + 2, 1.6], [0.5, 2.4], [-1.5, 3]];
    return boneG(`${horns ? `<path d="${leaf(-1, -2, 5, 1.4, -160)}"/>` : ''}`
      + `<polygon points="${pts.map(([px, py]) => `${f(px)},${f(py)}`).join(' ')}"/><ellipse cx="-0.5" rx="3.5" ry="3"/>`)
      + holes('<circle cx="1.4" cy="-0.6" r="1.2"/>')
      + (tusks ? boneG(`<path d="${leaf(snout, 2, 5, 1.3, -65)}"/>`) : '')
      + `<path d="M${f(snout * 0.4 + 1.5)} 1.3H${f(snout + 1.8)}" fill="none" stroke-width="1.5"/>`;
  },
  // A small round cranium and a long pointed beak.
  beak: ({ snout }) => boneG(`<polygon points="1.5,-1.6 ${f(snout + 3)},0.2 1.5,1.8"/><circle r="3"/>`)
    + holes('<circle cx="0.6" cy="-0.4" r="1.1"/>'),
};

/** Points of a polyline turned by `deg` about the origin and moved by (dx, dy). */
const place = (points, deg, dx = 0, dy = 0) => turn(points, deg).map(([x, y]) => [x + dx, y + dy]);

/**
 * A person's skeleton (humanoid, smallfolk, giant, demon) in three poses: on its back with limbs spread,
 * on its side curled, and fallen apart (skull off, bones strewn). `scale` sizes it; `horns` on the skull;
 * `tail` adds a tail of that length; `wings` adds wing bones at the shoulders.
 */
export function biped({ scale = 0.85, horns = false, tail = 0, wings = false } = {}) {
  const k = (pts) => pts.map(([x, y]) => [x * scale, y * scale]);
  const head = { kind: 'round', size: scale, horns };
  // On its back: spine down the middle, ribs both sides, arms out and down, legs apart.
  const spine = k([[0, -6], [0, -2], [0, 2], [0, 4.5]]);
  const supine = pile()
    .limb(k([[0, -5], [-8, -1], [-11, 3]])).limb(k([[0, -5], [8.5, -2.5], [12, -5]]))
    .limb(k([[-2.5, 5], [-4.5, 9.5], [-6, 13.5]])).limb(k([[2.5, 5], [4, 10], [4, 13.5]]))
    .stick(spine, 2).ribs(spine, { from: 0.1, to: 1.6, n: 3, length: 4.2 * scale })
    .stick(k([[-3, 4.5], [0, 6], [3, 4.5]]), 2.2);
  if (tail) supine.stick(k([[0, 6], [2, 6 + tail * 0.5], [5, 6 + tail * 0.8]]), 1.6);
  if (wings) {
    wing(supine, k([[-2, -5]])[0], -150, { span: 10 * scale });
    wing(supine, k([[2, -5]])[0], -30, { span: 10 * scale });
  }
  // Curled on its side: the spine bent, knees drawn up, arms forward.
  const curl = k([[-3, -6], [-5, -2], [-5, 2], [-3, 5]]);
  const side = pile()
    .limb(k([[-3, -4], [1, -1], [5, -3]])).limb(k([[-2, -4], [2, 1], [6, 0]]))
    .limb(k([[-3, 5], [4, 4], [1, 11]])).limb(k([[-2, 6], [3, 8], [-1, 13]]))
    .stick(curl, 2).ribs(curl, { from: 0.2, to: 2, n: 3, length: 4 * scale, sides: [-1] });
  if (wings) wing(side, k([[-4, -4]])[0], -120, { span: 9 * scale });
  // Fallen apart: the ribcage on its own, the skull rolled off, long bones crossed.
  const cage = k([[-6, -1], [-6, 3], [-6, 7]]);
  const strewn = pile()
    .bone(...k([[1, 4], [11, 9]])).bone(...k([[2, 10], [11, 2]])).bone(...k([[-12, -9], [-4, -12]]))
    .bone(...k([[-12, 9], [-4, 13]]), 1.8).bone(...k([[3, -6], [10, -11]]), 1.8)
    .stick(cage, 2).ribs(cage, { n: 3, length: 4 * scale });
  if (wings) wing(strewn, k([[4, -1]])[0], 40, { span: 8 * scale });
  return [
    supine.svg() + skull(0, -10 * scale, head),
    side.svg() + skull(-2 * scale, -9.5 * scale, { ...head, deg: -20 }),
    strewn.svg() + skull(-6 * scale, -3.5 * scale, { ...head, deg: 160 }),
  ];
}

/**
 * A four-legged beast's skeleton (canine, feline, rodent, ungulate, swine, lizard) in three poses: on its side with
 * the legs out stiff, on its side with the legs folded and the head back, and fallen apart. `snout`: the
 * skull's length; `tail`: the tail's; `legs`: the leg length; `splay`: legs sideways (a lizard, from above);
 * `horns`; `wings` adds wing bones; `scale`.
 */
export function quadruped({ snout = 5, tail = 6, legs = 8, splay = false, horns = false, tusks = false, wings = false, scale = 1 } = {}) {
  const k = (pts) => pts.map(([x, y]) => [x * scale, y * scale]);
  const head = { kind: 'long', snout, horns, tusks, size: scale };
  const spine = k([[-7, 0], [-2, -1], [3, -1], [6, -2]]);
  const tailPts = k([[-7, 0], [-7 - tail * 0.5, 1], [-7 - tail, 0.5]]);
  const out = pile().stick(spine, 2).stick(tailPts, 1.6);
  if (splay) {
    out.limb(k([[4, -1], [7, -6], [9, -9]])).limb(k([[4, -1], [7, 4], [9, 7]]))
      .limb(k([[-5, 0], [-7, -5], [-5, -9]])).limb(k([[-5, 0], [-7, 5], [-5, 8]]))
      .ribs(spine, { from: 0.8, to: 2.6, n: 4, length: 3.5 * scale });
  } else {
    out.limb(k([[4, 0], [6, legs * 0.6], [9, legs]])).limb(k([[3, 0], [3, legs * 0.6], [5, legs + 1]]))
      .limb(k([[-5, 1], [-6, legs * 0.6], [-4, legs]])).limb(k([[-6, 1], [-9, legs * 0.6], [-9, legs + 1]]))
      .ribs(spine, { from: 0.8, to: 2.6, n: 4, length: 4.5 * scale, sides: [1] });
  }
  if (wings) wing(out, k([[2, -1]])[0], -130, { span: 12 * scale });
  // Legs folded under, the neck thrown back: a beast that lay down to die.
  const bent = k([[-6, 1], [-2, 0], [2, 0], [5, -3]]);
  const folded = pile().stick(bent, 2).stick(k([[-6, 1], [-9, 4], [-7 - tail, 5]]), 1.6)
    .limb(k([[3, 0], [7, 3], [3, 6]])).limb(k([[2, 0], [5, 5], [1, 8]]))
    .limb(k([[-4, 1], [-1, 5], [-5, 8]])).limb(k([[-5, 1], [-3, 7], [-8, 9]]))
    .ribs(bent, { from: 0.6, to: 2.4, n: 4, length: 4 * scale, sides: [1] });
  if (wings) wing(folded, k([[1, 0]])[0], -100, { span: 11 * scale });
  // Fallen apart: a curved spine with its ribs, the skull off to one side, leg bones scattered.
  const loose = k([[-8, -3], [-3, -5], [2, -4]]);
  const strewn = pile().stick(loose, 2).ribs(loose, { n: 3, length: 4 * scale, sides: [1] })
    .bone(...k([[-11, 4], [-3, 7]])).bone(...k([[0, 4], [3, 12]])).bone(...k([[-8, 12], [-2, 9]]), 1.8)
    .stick(k([[2, -4], [5, -8], [9, -9]]), 1.6);
  if (wings) wing(strewn, k([[-9, 8]])[0], -20, { span: 10 * scale });
  const skullSize = Math.min(1.1, 18 / (snout + 10));
  return [
    out.svg() + skull(6 * scale + 2, -3 * scale, { ...head, deg: -10, size: scale * skullSize }),
    folded.svg() + skull(6 * scale + 1, -6 * scale, { ...head, deg: -60, size: scale * skullSize }),
    strewn.svg() + skull(6 * scale, 4 * scale, { ...head, deg: 30, size: scale * skullSize }),
  ];
}

/** A snake's skeleton: a long winding spine with ribs both sides and a skull, in three windings. */
export function serpent({ snout = 3 } = {}) {
  const windings = [
    [[-12, 8], [-8, 11], [-3, 9], [0, 4], [3, -1], [8, -2], [10, -5]],
    [[-6, -4], [-10, 0], [-7, 5], [0, 6], [6, 3], [6, -3], [1, -5], [-2, -2]],
    [[-12, -6], [-7, -9], [-2, -6], [1, 0], [5, 5], [10, 4], [12, 1]],
  ];
  return windings.map((pts, i) => {
    const out = pile().stick(pts, 1.8).ribs(pts, { from: 0.3, to: pts.length - 2, n: pts.length + 1, length: 2.6, w: 1.5 });
    const [hx, hy] = pts[pts.length - 1];
    const [px, py] = pts[pts.length - 2];
    const deg = (Math.atan2(hy - py, hx - px) * 180) / Math.PI;
    return out.svg() + skull(hx, hy, { kind: 'long', snout, deg, size: 0.7 + (i === 1 ? 0.05 : 0) });
  });
}

/** A bird's skeleton: a beaked skull, a short spine with a keel of ribs, folded wing bones and thin legs. */
export function bird({ beak = 5 } = {}) {
  const spine = [[-4, 0], [0, -1], [4, -1]];
  const lying = pile().stick(spine, 2).ribs(spine, { n: 3, length: 4, sides: [1] })
    .limb([[2, -2], [-3, -6], [-10, -5]], 1.8).limb([[2, -1], [-2, -9], [-9, -11]], 1.8)
    .limb([[-2, 0], [-1, 6], [3, 10]], 1.6).limb([[-3, 0], [-5, 6], [-3, 10]], 1.6)
    .stick([[-4, 0], [-9, 1], [-12, 3]], 1.6);
  const spread = [[-5, 2], [0, 1], [3, -1]];
  const open = pile().stick(spread, 2).ribs(spread, { n: 3, length: 4, sides: [1] })
    .limb([[1, 0], [-1, -6], [-4, -12]], 1.8).limb([[0, 1], [4, 5], [10, 7]], 1.8)
    .limb([[-4, 2], [-8, 7], [-6, 11]], 1.6);
  const loose = [[-8, -2], [-4, -4], [0, -3]];
  const strewn = pile().stick(loose, 2).ribs(loose, { n: 3, length: 3.5, sides: [1] })
    .bone([-10, 5], [-2, 8], 1.8).bone([2, 9], [8, 3], 1.8).bone([-6, 12], [0, 13], 1.6);
  return [
    lying.svg() + skull(7, -2.5, { kind: 'beak', snout: beak, deg: -10 }),
    open.svg() + skull(6, -3, { kind: 'beak', snout: beak, deg: -50 }),
    strewn.svg() + skull(5, -6, { kind: 'beak', snout: beak, deg: 20 }),
  ];
}

/**
 * Wing bones to add to a skeleton: from the shoulder `at`, an arm to the wrist, then `fingers` long thin
 * bones fanned from it, `span` long, opening toward `deg`.
 */
export function wing(p, at, deg, { span = 10, fingers = 3, spread = 50 } = {}) {
  const [sx, sy] = at;
  const [wx, wy] = place([[span * 0.45, 0]], deg, sx, sy)[0];
  p.bone([sx, sy], [wx, wy], 1.8);
  for (let i = 0; i < fingers; i += 1) {
    const a = deg - spread / 2 + (spread * i) / Math.max(1, fingers - 1);
    const [tx, ty] = place([[span * 0.6, 0]], a, wx, wy)[0];
    p.stick([[wx, wy], [tx, ty]], 1.5);
  }
  return p;
}

/**
 * A winged beast's skeleton (bat, dragon), seen from above: a skull, a spine with ribs, two wings of finger
 * bones and short hind legs, in three poses: wings spread, wings folded in a heap, fallen apart. `snout`:
 * the skull's length; `tail`; `horns`.
 */
export function winged({ snout = 3, tail = 0, horns = false } = {}) {
  const head = { kind: 'long', snout, horns, size: 0.8 };
  const spine = [[0, -5], [0, 0], [0, 4]];
  const spread = pile().stick(spine, 2).ribs(spine, { to: 1.2, n: 2, length: 3 })
    .limb([[-1, 4], [-3, 8], [-5, 11]], 1.8).limb([[1, 4], [3, 8], [5, 11]], 1.8);
  wing(spread, [-1, -4], -160, { span: 13 });
  wing(spread, [1, -4], -20, { span: 13 });
  if (tail) spread.stick([[0, 4], [1, 4 + tail * 0.5], [-1, 4 + tail]], 1.6);
  const bent = [[-2, -4], [0, 0], [-1, 5]];
  const folded = pile().stick(bent, 2).ribs(bent, { to: 1.2, n: 2, length: 3 })
    .limb([[-1, 5], [3, 8], [1, 11]], 1.8);
  wing(folded, [-1, -3], 160, { span: 11, spread: 30 });
  wing(folded, [0, -2], 40, { span: 11, spread: 30 });
  if (tail) folded.stick([[-1, 5], [-5, 7], [-5 - tail * 0.5, 4]], 1.6);
  const loose = [[-6, 2], [-2, 4], [2, 3]];
  const strewn = pile().stick(loose, 2).ribs(loose, { n: 2, length: 3, sides: [1] })
    .bone([5, 6], [10, 1], 1.8).bone([-9, -4], [-3, -9], 1.8);
  wing(strewn, [-4, 10], -10, { span: 10, spread: 40 });
  return [
    spread.svg() + skull(0, -8, { ...head, deg: -90 }),
    folded.svg() + skull(-4, -7, { ...head, deg: -120 }),
    strewn.svg() + skull(5, -6, { ...head, deg: 20 }),
  ];
}
