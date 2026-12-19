// Draws categories/ant.svg: `npm run draw -- ant`.
// An ant facing right: a round head with two elbowed antennae and jaws, a small thorax joined by a thin waist to
// a big shiny abdomen (accent), and six long bent legs. Three body parts and long legs set it apart from `insect`
// (wings, hovering), `beetle` (a domed shell) and `arachnid` (a round body, eight legs). Anchors: `head`, `back`, `impact`.
import { sheet, S, f, limbs, deadEye, lying } from './kit.mjs';

/**
 * dx, dy: shift; lift: [front, rear] leg lifts; reach: the head and thorax rear up; jaws: open (0..1); curl: the
 * abdomen swings up and forward (a sting); dead: a crossed-out eye.
 */
function ant({ dx = 0, dy = 0, lift = [0, 0], reach = 0, jaws = 0, curl = 0, dead = false }) {
  const tx = dx;
  const ty = dy + 1 - reach * 0.4;
  const hx = tx + 6.5 + reach * 0.4;
  const hy = ty - 0.5 - reach;
  const ax = tx - 7.5 + curl * 0.6;
  const ay = ty + 1.5 - curl * 2.2;
  const g = 12.5;
  const leg = (x, kx, ky, fx, up) => [[x, ty + 1], [kx, ky], [fx, g - up]];
  const far = [leg(tx + 1.5, tx + 6, ty - 4, tx + 9, lift[1]), leg(tx, tx + 3, ty - 5, tx + 4.5, lift[0]), leg(tx - 1.5, tx - 5, ty - 4.5, tx - 8, lift[1])];
  const near = [leg(tx + 2, tx + 8.5, ty - 3, tx + 12, lift[0]), leg(tx, tx - 0.5, ty - 5.5, tx - 1.5, lift[1]), leg(tx - 1.5, tx - 7.5, ty - 3.5, tx - 11, lift[0])];
  const svg = [
    limbs(far, S.detail, 1.5),
    limbs(near, S.detail, 1.8),
    `<ellipse cx="${f(ax)}" cy="${f(ay)}" rx="6" ry="4.6" fill="${S.body}"/>`,
    `<ellipse cx="${f(ax - 1)}" cy="${f(ay - 1.4)}" rx="2.6" ry="1.2" fill="${S.accent}" stroke="none"/>`,
    `<ellipse cx="${f(tx - 0.5)}" cy="${f(ty)}" rx="3.6" ry="2.8" fill="${S.body}"/>`,
    `<circle cx="${f(hx)}" cy="${f(hy)}" r="3.5" fill="${S.body}"/>`,
    limbs([[[hx + 1, hy - 2.8], [hx + 4, hy - 7], [hx + 8, hy - 6.5]]], S.detail, 1.5),
    `<path d="M${f(hx + 2.5)} ${f(hy + 1)}L${f(hx + 6.8)} ${f(hy - 0.2 - jaws * 2)}L${f(hx + 5)} ${f(hy + 1.8)}L${f(hx + 6.8)} ${f(hy + 3.2 + jaws * 2)}L${f(hx + 2.5)} ${f(hy + 2.6)}Z" fill="${S.detail}"/>`,
    dead ? deadEye(hx + 0.6, hy - 0.8, 2) : `<circle cx="${f(hx + 1)}" cy="${f(hy - 0.8)}" r="0.9" fill="${S.accent}" stroke="none"/>`,
  ].join('');
  return { svg, anchors: { head: [hx, hy - 4], back: [tx - 1, ty - 4], impact: [hx + 1, hy - 8] } };
}

sheet('ant', {
  idle: [ant({}), ant({ dy: 0.6, reach: 0.8 })],
  moving: [ant({ lift: [3, 0] }), ant({ dx: 0.4 }), ant({ lift: [0, 3] }), ant({ dx: 0.4 })],
  acting: [ant({ reach: 2.5, jaws: 1, dx: -0.8, curl: 1 }), ant({ reach: -1, curl: 3, dx: 0.6, jaws: 0.5 })],
  'acted-upon': [ant({ reach: 3, dx: -1, lift: [3, 3] }), ant({ dy: 2, reach: -1.5, dx: -0.5 })],
  dead: [
    lying(ant({ dead: true, lift: [-5, -5], jaws: 0.8 }).svg, 180),
    lying(ant({ dead: true, lift: [-4, -2], curl: 1, jaws: 0.4 }).svg, 150),
  ],
}, { fit: true, sample: { body: '#a8442a', accent: '#e0764a', detail: '#4e1e12', outline: '#1d0b06' } });
