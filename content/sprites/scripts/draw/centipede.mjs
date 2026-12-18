// Draws categories/centipede.svg: `npm run draw -- centipede`.
// A giant centipede facing right: a long body of seven overlapping segments (body, with an accent plate on each) in a
// low wave across the box, a pair of short legs under every segment (detail), a bigger head with curved
// venom fangs (accent) and two feelers. The long segmented wave sets it apart from `serpent` (no legs,
// scales, raised head). Anchors: `head`, `impact`.
import { sheet, S, f, limbs, deadEye, lying } from './kit.mjs';

const SEGMENTS = 7;

/**
 * wave: the phase of the body's wave (radians); amp: its height; rise: the head and front lifted; bite: the fangs
 * open (0..1); dx: shift; curl: the tail end curls up; dead: a crossed-out eye.
 */
function centipede({ wave = 0, amp = 1.6, rise = 0, bite = 0, dx = 0, curl = 0, dead = false }) {
  const points = Array.from({ length: SEGMENTS }, (_, i) => {
    const t = i / (SEGMENTS - 1);
    const x = dx - 11 + t * 17;
    const y = 4 + Math.sin(wave + t * 5.5) * amp - rise * t * t * 8 + curl * (1 - t) ** 2 * 7;
    return [x, y];
  });
  const [hx, hy] = points[SEGMENTS - 1];
  const legs = limbs(points.slice(0, SEGMENTS - 1).flatMap(([x, y], i) => {
    const lift = Math.sin(wave * 2 + i * 1.3) * 1.2;
    return [-1.2, 1.2].map((offset) => [[x + offset, y + 1], [x + offset + 1.4, Math.min(y + 7 - lift, 12.5)]]);
  }), S.detail, 1.5);
  const segs = points.slice(0, SEGMENTS - 1).map(([x, y]) => `<ellipse cx="${f(x)}" cy="${f(y)}" rx="3.6" ry="3.6" fill="${S.body}"/>`);
  // One accent plate on every segment, in one path.
  const plates = points.slice(0, SEGMENTS - 1).map(([x, y]) => `M${f(x - 1.4)} ${f(y - 1.6)}L${f(x + 0.8)} ${f(y - 2)}L${f(x + 0.6)} ${f(y - 0.6)}L${f(x - 1.4)} ${f(y - 0.6)}Z`).join('');
  const svg = [
    legs,
    ...segs.reverse(),
    `<path d="${plates}" fill="${S.accent}" stroke="none"/>`,
    `<ellipse cx="${f(hx)}" cy="${f(hy)}" rx="4.2" ry="3.8" fill="${S.body}"/>`,
    `<path d="M${f(hx + 2.4)} ${f(hy + 2)}Q${f(hx + 6.8)} ${f(hy + 3 + bite * 2)} ${f(hx + 6.4)} ${f(hy - 0.2 + bite * 3)}Q${f(hx + 5)} ${f(hy + 2)} ${f(hx + 2)} ${f(hy + 0.6)}Z" fill="${S.accent}"/>`,
    limbs([[[hx + 1, hy - 3], [hx + 3.5, hy - 7.5], [hx + 7, hy - 7]]], S.detail, 1.5),
    dead ? deadEye(hx + 0.8, hy - 0.8, 2.2) : `<circle cx="${f(hx + 1.4)}" cy="${f(hy - 0.8)}" r="1" fill="${S.outline}" stroke="none"/>`,
  ].join('');
  return { svg, anchors: { head: [hx, hy - 4], impact: [hx + 1, hy - 8] } };
}

sheet('centipede', {
  idle: [centipede({}), centipede({ wave: 0.8, rise: 0.15 })],
  moving: [centipede({ wave: 0 }), centipede({ wave: 1.6, dx: 0.4 }), centipede({ wave: 3.1 }), centipede({ wave: 4.7, dx: 0.4 })],
  acting: [centipede({ wave: 0.5, rise: 0.5, amp: 1.2, dx: -0.6 }), centipede({ wave: 2, rise: 0.1, bite: 1, dx: 0.8, amp: 1.2 })],
  'acted-upon': [centipede({ wave: 1, rise: 0.6, curl: 0.5, dx: -0.8 }), centipede({ wave: 0, amp: 0.4, curl: 0.2, dx: -0.4, rise: -0.1 })],
  dead: [
    lying(centipede({ dead: true, wave: 0, amp: 2.4, bite: 0.6 }).svg, 90),
    lying(centipede({ dead: true, wave: 3, amp: 1.2, curl: 0.9, bite: 0.8 }).svg, 100),
  ],
}, { fit: true, sample: { body: '#9a4a2a', accent: '#d8a040', detail: '#4a2412', outline: '#1c0d07' } });
