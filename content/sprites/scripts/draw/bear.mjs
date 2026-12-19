// Draws categories/bear.svg: `npm run draw -- bear`.
// A bear facing right: a huge round body with a high hump over the shoulders, four thick short legs with big
// paws, a broad round head carried low with a short pale muzzle (detail), two round ears and a stub of a tail.
// The hump and the round short-nosed head set it apart from `canine` (a long body, a pointed ear and muzzle,
// a raised tail). Anchors: `head`, `back`, `impact`.
import { sheet, S, f, deadEye, lying } from './kit.mjs';
import { quadruped } from './bones.mjs';

const P = (pts) => pts.map(([x, y]) => `${f(x)} ${f(y)}`);

/**
 * body: [x, y] of the middle; head: [x, y]; legs: [x, foot y] four times, back to front (the top rides the
 * body), a leg may give the foot's x as a third value (stuck out or raised); bite: the jaw open; hump: how far
 * the shoulders rise; dead: a crossed-out eye.
 */
function bear({ body: [bx, by], head: [hx, hy], legs, bite = false, hump = 0, dead = false }) {
  const legD = (list) => list.map(([x, y, fx = x]) => `M${f(x)} ${f(by + 2)}L${f(fx)} ${f(y)}`).join('');
  const far = legs.filter((_, i) => i % 2 === 0);
  const near = legs.filter((_, i) => i % 2 === 1);
  const top = by - 6.5 - hump;
  const shape = `M${P([[bx - 10, by + 1.5]])}Q${P([[bx - 11, by - 4], [bx - 5, by - 6.5]])}Q${P([[bx - 1, by - 7], [bx + 2, top]])}`
    + `Q${P([[bx + 6, top - 1], [bx + 9, by - 4]])}Q${P([[bx + 11, by - 1], [bx + 10, by + 3]])}Q${P([[bx + 7, by + 7], [bx, by + 7]])}`
    + `Q${P([[bx - 8, by + 7], [bx - 10, by + 1.5]])}Z`;
  const svg = [
    `<path d="${legD(far)}" fill="none" stroke-width="6.5"/>`,
    `<path d="${legD(far)}" fill="none" stroke="${S.detail}" stroke-width="4.5"/>`,
    `<circle cx="${f(bx - 9.2)}" cy="${f(by - 0.5)}" r="2.2" fill="${S.body}"/>`,
    `<path d="${legD(near)}" fill="none" stroke-width="6.5"/>`,
    `<path d="${legD(near)}" fill="none" stroke="${S.body}" stroke-width="4.5"/>`,
    `<path d="${shape}" fill="${S.body}"/>`,
    `<circle cx="${f(hx - 2.2)}" cy="${f(hy - 4)}" r="2" fill="${S.body}"/>`,
    `<circle cx="${f(hx + 1.8)}" cy="${f(hy - 4.4)}" r="2" fill="${S.body}"/>`,
    `<ellipse cx="${f(hx)}" cy="${f(hy)}" rx="5.2" ry="4.6" fill="${S.body}"/>`,
    bite ? `<polygon points="${f(hx + 2)},${f(hy + 2.2)} ${f(hx + 8.5)},${f(hy + 2.2)} ${f(hx + 7)},${f(hy + 6.4)}" fill="${S.outline}"/>` : '',
    `<ellipse cx="${f(hx + 4.6)}" cy="${f(hy + 1.6)}" rx="3.4" ry="2.6" fill="${S.detail}"/>`,
    `<circle cx="${f(hx + 7.2)}" cy="${f(hy + 0.6)}" r="1.5" fill="${S.outline}" stroke="none"/>`,
    dead ? deadEye(hx + 1.6, hy - 1.2, 2.4) : `<circle cx="${f(hx + 1.8)}" cy="${f(hy - 1.2)}" r="1.1" fill="${S.accent}" stroke="none"/>`,
    bite ? `<polygon points="${f(hx + 4.4)},${f(hy + 3.9)} ${f(hx + 6)},${f(hy + 3.9)} ${f(hx + 5.4)},${f(hy + 5.4)}" fill="${S.accent}" stroke="none"/>` : '',
  ].join('');
  return { svg, anchors: { head: [hx, hy - 5], back: [bx - 1, top + 1], impact: [hx + 1, hy - 8] } };
}

const legsAt = (y, xs = [-6, -2, 4, 8]) => xs.map((x) => [x, y]);
const stride = { body: [-2, 1], head: [7, 0.5], legs: [[-8, 10.5], [-5, 9], [5, 9], [9, 10.5]] };
const gather = { body: [-2, 0.3], head: [7, -0.2], legs: [[-5, 10], [-1, 10], [5, 10], [8, 10]] };
sheet('bear', {
  idle: [
    bear({ body: [-2, 1], head: [7, 1], legs: legsAt(10.5) }),
    bear({ body: [-2, 0.2], head: [7, 2], legs: legsAt(10.5), hump: 0.8 }),
  ],
  // A lumbering walk: the legs reach out, gather in, reach out, then the other pair gathers.
  moving: [
    bear(stride),
    bear(gather),
    bear(stride),
    bear({ ...gather, legs: [[-8, 10], [-4, 8], [1, 9], [6, 10]] }),
  ],
  // Rears up with the front paws raised and the head high, then comes down with the bite.
  acting: [
    bear({ body: [-3, 1.5], head: [6.5, -3.5], legs: [[-7, 10.5], [-3, 10.5], [3, 3.5, 7], [7, 5, 11]], hump: 1.5 }),
    bear({ body: [-1.5, 2], head: [7.5, 3], legs: [[-7, 10.5], [-3, 10.5], [4, 10.5, 7], [8, 10.5, 11]], bite: true }),
  ],
  // Struck: knocked back onto its haunches with the head thrown up, then slumped low.
  'acted-upon': [
    bear({ body: [-3, 1], head: [6, -3], legs: [[-8, 10.5], [-4, 10.5], [2, 7, -1], [6, 8, 3]], hump: 1.2 }),
    bear({ body: [-2, 3.5], head: [7, 5], legs: [[-8, 10.5], [-4, 10.5], [3, 10.5], [8, 10.5]] }),
  ],
  // Dead, on its side with the legs stiff; curled with the head tucked in; belly up with the legs in the air.
  dead: [
    bear({ dead: true, body: [-2, 0], head: [7, 1], legs: [[-7, 9, -10], [-3, 10, -6], [4, 10, 7], [8, 9, 11]] }).svg,
    lying(bear({ dead: true, body: [-2, 1], head: [5, 4], legs: [[-7, 7, -3], [-3, 7, 0], [3, 7, -1], [6, 7, 2]] }).svg, 30),
    lying(bear({ dead: true, body: [-2, 0], head: [7, -2], legs: [[-6, 6, -10], [-2, 4, -7], [4, 4, 8], [8, 6, 11]] }).svg, 180),
  ],
  bones: quadruped({ snout: 4, tail: 2, legs: 7, scale: 1.05 }),
}, { fit: true, sample: { body: '#7a5638', accent: '#e8d8a8', detail: '#b08a5c', outline: '#1c120a' } });
