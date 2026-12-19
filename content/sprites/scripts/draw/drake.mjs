// Draws categories/drake.svg: `npm run draw -- drake`.
// A wingless drake facing right: a heavy barrel body on four thick bent legs, a thick tail dragging behind, a
// row of spines down the back (accent), a short neck and a blunt horned head with a heavy jaw. No wings, and a
// body held off the ground by stout legs, which set it apart from `dragon` (wings, a long neck) and `lizard`
// (small, low, splayed). Anchors: `head`, `back`, `mouth`, `impact`.
import { sheet, S, f, tube, leaf, limbs, deadEye, lying } from './kit.mjs';
import { quadruped } from './bones.mjs';

const P = (pts) => pts.map(([x, y]) => `${f(x)} ${f(y)}`);

/**
 * dx, dy: the whole body's shift; legs: [back foot x, front foot x] lifts (0 down, up to 3); tail: its tip's
 * height (sways); jaw: how far the lower jaw drops; rear: the head and chest raised; crouch: the body lowered;
 * dead: a crossed-out eye.
 */
function drake({ dx = 0, dy = 0, lift = [0, 0], tail = 0, jaw = 0, rear = 0, crouch = 0, dead = false }) {
  const bx = dx - 2;
  const by = dy + 1 + crouch;
  const g = 12;
  const hx = bx + 9.5 - rear * 0.3;
  const hy = by - 5.2 - rear * 1.05 + crouch * 1.2;
  const far = [[[bx + 4, by + 2], [bx + 8, by + 6], [bx + 7, g - lift[1]]], [[bx - 4, by + 2], [bx - 7, by + 6], [bx - 6.5, g - lift[0]]]];
  const near = [[[bx + 3, by + 3], [bx + 7, by + 7], [bx + 6, g - lift[0]]], [[bx - 5, by + 3], [bx - 4, by + 7], [bx - 3, g - lift[1]]]];
  const spines = [-5.5, -2.5, 0.5, 3.5].map((x, i) => {
    const h = 5 - Math.abs(i - 1.5) * 0.6;
    return `M${P([[bx + x - 1.9, by - 4.4 - rear * 0.2], [bx + x + 0.4, by - 4.6 - h - rear * 0.2], [bx + x + 1.9, by - 4.4 - rear * 0.2]]).join('L')}Z`;
  }).join('');
  const svg = [
    limbs(far, S.detail, 3.4),
    `<path d="${tube([[bx - 5.5, by + 0.5], [bx - 9, by + 4 - tail * 0.5], [bx - 12.5, by + 3 - tail]], [6.4, 4, 1])}" fill="${S.body}"/>`,
    `<ellipse cx="${f(bx)}" cy="${f(by)}" rx="8.2" ry="5.6" fill="${S.body}"/>`,
    `<path d="${spines}" fill="${S.accent}"/>`,
    `<ellipse cx="${f(bx)}" cy="${f(by + 3)}" rx="6" ry="2.4" fill="${S.detail}" stroke="none"/>`,
    limbs(near, S.body, 3.6),
    `<path d="${tube([[bx + 5, by - 1], [bx + 8, by - 3 - rear], [hx - 2, hy + 1.5]], [6.5, 5, 4.4])}" fill="${S.body}"/>`,
    jaw ? `<path d="M${P([[hx - 1, hy + 1.5], [hx + 6.5, hy + 1.5 + jaw * 0.4], [hx + 6, hy + 2.8 + jaw], [hx - 0.5, hy + 3.2]]).join('L')}Z" fill="${S.detail}"/>` : '',
    `<path d="M${P([[hx - 3.5, hy - 3], [hx + 1.5, hy - 3.6], [hx + 7.5, hy - 1.2], [hx + 7.5, hy + 1.4], [hx + 1.5, hy + 2.6], [hx - 3.5, hy + 2.4]]).join('L')}Z" fill="${S.body}"/>`,
    `<path d="${leaf(hx - 2, hy - 2.8, 8, 2.2, -145)}" fill="${S.accent}"/>`,
    `<circle cx="${f(hx + 6.2)}" cy="${f(hy - 0.4)}" r="0.9" fill="${S.outline}" stroke="none"/>`,
    dead ? deadEye(hx + 0.8, hy - 1, 2.2) : `<circle cx="${f(hx + 1)}" cy="${f(hy - 1.2)}" r="1.1" fill="${S.accent}" stroke="none"/>`,
  ].join('');
  return {
    svg,
    anchors: { impact: [hx - 1, hy - 6], head: [hx - 1, hy - 3.5], back: [bx, by - 6], mouth: [hx + 7.5, hy + 1 + jaw * 0.5] },
  };
}

sheet('drake', {
  idle: [drake({}), drake({ dy: 0.5, tail: 1.5, rear: 0.5 })],
  moving: [
    drake({ lift: [2.5, 0], tail: 1 }),
    drake({ dx: 0, tail: 0 }),
    drake({ dx: 0, lift: [0, 2.5], tail: -1 }),
    drake({ dx: 0, tail: 0 }),
  ],
  acting: [drake({ rear: 3, dx: -0.4, tail: 1.5 }), drake({ jaw: 3.5, crouch: 0.8, dx: 0.2, tail: -1.5 })],
  // Struck: thrown back, the head flung up; then flat to the ground.
  'acted-upon': [drake({ rear: 3.5, dx: -0.3, dy: -0.4, tail: 2 }), drake({ crouch: 2.5, dx: -0.5, tail: 0.5, jaw: 1 })],
  // Dead: on its side with the legs stiff and the tail curled; belly up with the legs in the air; sprawled flat.
  dead: [
    drake({ dead: true, crouch: 2, tail: 3, jaw: 1.5 }).svg,
    lying(drake({ dead: true, lift: [3, 3], tail: -2 }).svg, 180),
    lying(drake({ dead: true, crouch: 2.5, rear: 1, tail: -3, jaw: 2 }).svg, 40),
  ],
  bones: quadruped({ snout: 5, tail: 9, legs: 7, horns: true }),
}, { fit: true, sample: { body: '#7e6a3e', accent: '#d6a032', detail: '#524528', outline: '#1c160a' } });
