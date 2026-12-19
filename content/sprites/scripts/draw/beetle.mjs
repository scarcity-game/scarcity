// Draws categories/beetle.svg: `npm run draw -- beetle`.
// A big beetle facing right, crawling: a tall domed shell (body) split down the middle by a seam (accent), a small
// head (detail) pushed forward under it with a horn and two jaws, six jointed legs (detail) and short
// antennae. The shell is the read: it sets it apart from `insect` (wings up, striped, hovering) and `arachnid`
// (eight legs, no shell). Anchors: `head`, `back`, `impact`.
import { sheet, S, f, limbs, leaf, deadEye, lying } from './kit.mjs';

/**
 * dx, dy: shift; lift: [near front, near rear] leg lifts; head: how far the head dips (down) or rears; jaws: open
 * (0..1); tip: the front of the shell rises (a beetle thrown on its back legs); dead: a crossed-out eye.
 */
function beetle({ dx = 0, dy = 0, lift = [0, 0], head = 0, jaws = 0, tip = 0, dead = false }) {
  const bx = dx - 2.5;
  const by = dy + 2.5 - tip * 0.3;
  const g = 12;
  const hx = bx + 10 + tip * 0.3;
  const hy = by + 1.5 + head;
  const leg = (x, kx, fx, up) => [[x, by + 2], [kx, by + 6], [fx, g - up]];
  const far = [leg(bx + 4, bx + 8, bx + 9, lift[1]), leg(bx - 2, bx, bx + 1, lift[0]), leg(bx - 7, bx - 9, bx - 8, lift[1])];
  const near = [leg(bx + 5, bx + 9, bx + 10, lift[0]), leg(bx - 1, bx + 2, bx + 3, lift[1]), leg(bx - 6, bx - 8, bx - 7, lift[0])];
  const svg = [
    limbs(far, S.detail, 1.8),
    limbs(near, S.detail, 2),
    `<path d="M${f(bx - 10.5)} ${f(by + 3)}Q${f(bx - 11)} ${f(by - 8 - tip)} ${f(bx)} ${f(by - 8.2 - tip)}Q${f(bx + 11)} ${f(by - 8 - tip)} ${f(bx + 10.5)} ${f(by + 3)}Z" fill="${S.body}"/>`,
    `<path d="M${f(bx)} ${f(by - 8.2 - tip)}Q${f(bx + 1.5)} ${f(by - 2)} ${f(bx)} ${f(by + 3)}" fill="none" stroke="${S.accent}"/>`,
    `<ellipse cx="${f(hx)}" cy="${f(hy)}" rx="3.8" ry="3.3" fill="${S.detail}"/>`,
    `<path d="${leaf(hx + 1, hy - 2.5, 7, 1.6, -45 - tip * 4)}" fill="${S.detail}"/>`,
    `<path d="M${f(hx + 2.6)} ${f(hy + 1.5)}L${f(hx + 6.8)} ${f(hy + 0.4 - jaws * 2.2)}L${f(hx + 5.2)} ${f(hy + 2.2)}L${f(hx + 6.8)} ${f(hy + 3.4 + jaws * 2.2)}L${f(hx + 2.6)} ${f(hy + 2.6)}Z" fill="${S.detail}"/>`,
    dead ? deadEye(hx + 0.5, hy - 0.5, 2) : `<circle cx="${f(hx + 0.8)}" cy="${f(hy - 0.8)}" r="1" fill="${S.accent}" stroke="none"/>`,
  ].join('');
  return { svg, anchors: { head: [hx, hy - 4], back: [bx, by - 9 - tip], impact: [hx, hy - 8] } };
}

sheet('beetle', {
  idle: [beetle({}), beetle({ dy: 0.5, head: 0.8 })],
  moving: [
    beetle({ lift: [3, 0], head: -0.5 }),
    beetle({ dx: 0.4, head: 0.3 }),
    beetle({ lift: [0, 3], head: -0.5 }),
    beetle({ dx: 0.4, head: 0.3 }),
  ],
  acting: [beetle({ head: -2, tip: 2, dx: -0.6 }), beetle({ head: 2.5, jaws: 1, dx: 0.8 })],
  'acted-upon': [beetle({ tip: 4, dx: -1, lift: [4, 4] }), beetle({ dy: 1.5, head: 2.5, dx: -0.5 })],
  dead: [
    lying(beetle({ dead: true, lift: [-1, -1], jaws: 0.8 }).svg, 180),
    lying(beetle({ dead: true, lift: [-5, -5], tip: 1, jaws: 0.5 }).svg, 160),
  ],
}, { fit: true, sample: { body: '#5d6a3a', accent: '#c8b250', detail: '#2c3320', outline: '#12150b' } });
