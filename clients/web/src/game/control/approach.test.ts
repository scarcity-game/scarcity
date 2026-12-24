import { describe, expect, it } from 'vitest';
import type { Resource } from '../../resources/cache.ts';
import { aimedAt, approachPoint } from './approach.ts';
import { gapBetween, targetsInReach } from './inReach.ts';

function entity(id: string, x: number, keys: Record<string, unknown> = {}): Resource {
  return {
    ...{ id, resourceKind: 'entity', version: 1, children: [], entityKind: 'mob' },
    ...{ position: { x, y: 0 }, radius: 0.25, damageable: true, hp: 5 },
    ...keys,
  };
}
const me = entity('me', 0, { wielding: { weapon: { reach: 1 } } });

function viewOf(...entities: Resource[]) {
  return new Map([me, ...entities].map((each) => [each.id, each]));
}

describe('approachPoint', () => {
  it('stops short of the creature, where it can be struck', () => {
    const goblin = entity('goblin', 5);
    const at = approachPoint(me, goblin)!;
    const there = { ...me, position: at };
    expect(gapBetween(there, goblin)).toBeCloseTo(0.9);
    expect(targetsInReach(there, viewOf(goblin)).map((each) => each.entity.id)).toEqual(['goblin']);
  });

  it('goes by the reach of the fist when nothing is wielded, and by both sizes', () => {
    const giant = entity('giant', 0, { position: { x: 0, y: 6 }, radius: 1 });
    const at = approachPoint(entity('me', 0), giant)!;
    expect(at.x).toBeCloseTo(0);
    expect(at.y).toBeCloseTo(6 - 1 - 0.25 - 0.27);
  });

  it('goes nowhere when the creature is in reach already', () => {
    expect(approachPoint(me, entity('goblin', 1.5))).toBeNull();
    expect(approachPoint(me, entity('goblin', 0.1))).toBeNull();
  });
});

describe('aimedAt', () => {
  it('finds the nearest creature the point is on, however small', () => {
    const view = viewOf(entity('goblin', 5), entity('mouse', 5.4, { radius: 0.04 }));
    expect(aimedAt(me, { x: 5.3, y: 0 }, view)?.id).toBe('mouse');
    expect(aimedAt(me, { x: 5.1, y: 0.1 }, view)?.id).toBe('goblin');
  });

  it('finds none on empty floor, on myself, or on what cannot be struck', () => {
    const view = viewOf(entity('goblin', 5), entity('corpse', 3, { damageable: false }));
    for (const x of [4, 0, 3]) expect(aimedAt(me, { x, y: 0 }, view)).toBeUndefined();
  });
});
