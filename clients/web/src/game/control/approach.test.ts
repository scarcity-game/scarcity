import { describe, expect, it } from 'vitest';
import type { Resource } from '../../resources/cache.ts';
import { aimedAt, goalAt, upTo } from './approach.ts';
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

describe('upTo', () => {
  it('cuts the way short of the creature, where it can be struck', () => {
    const goblin = entity('goblin', 5);
    const [at, ...more] = upTo(me, goblin, { legs: [{ x: 5, y: 0 }], gap: 0.9 }, viewOf(goblin));
    expect(more).toEqual([]);
    const there = { ...me, position: at };
    expect(gapBetween(there, goblin)).toBeCloseTo(0.9);
    expect(targetsInReach(there, viewOf(goblin)).map((each) => each.entity.id)).toEqual(['goblin']);
  });

  it('leaves the gap between the edges, whatever the sizes', () => {
    const giant = entity('giant', 0, { position: { x: 0, y: 6 }, radius: 1 });
    const [at] = upTo(entity('me', 0), giant, { legs: [{ x: 0, y: 6 }], gap: 0.27 }, viewOf(giant));
    expect(at!.x).toBeCloseTo(0);
    expect(at!.y).toBeCloseTo(6 - 1 - 0.25 - 0.27);
  });

  it('drops the legs it needs not take, round a corner', () => {
    const goblin = entity('goblin', 5);
    const legs = [
      { x: 0, y: 4 },
      { x: 5, y: 4 },
      { x: 5, y: 0.5 },
      { x: 5, y: 0 },
    ];
    const cut = upTo(me, goblin, { legs, gap: 0.9 }, viewOf(goblin));
    expect(cut).toHaveLength(3);
    expect(cut[2]!.x).toBe(5);
    expect(cut[2]!.y).toBeCloseTo(1.4);
  });

  it('goes round a wall it could reach over', () => {
    const goblin = entity('goblin', 1.4);
    const wall = entity('wall', 0.7, {
      ...{ entityKind: 'fixed', overlap: false, damageable: false },
      polygon: [
        { x: 0.65, y: -2 },
        { x: 0.75, y: -2 },
        { x: 0.75, y: 2 },
        { x: 0.65, y: 2 },
      ],
    });
    const legs = [
      { x: 0.7, y: 2.5 },
      { x: 1.4, y: 0 },
    ];
    const cut = upTo(me, goblin, { legs, gap: 0.9 }, viewOf(goblin, wall));
    expect(cut).toHaveLength(2);
    expect(Math.hypot(cut[1]!.x - 1.4, cut[1]!.y)).toBeCloseTo(1.4);
  });
});

describe('goalAt', () => {
  it('is the creature there, the middle of the stairs there, or the point', () => {
    const stairs = entity('stairs', 3, {
      prototype: 'stairs-down',
      damageable: false,
      radius: 0.4,
    });
    const view = viewOf(entity('goblin', 5), stairs);
    expect(goalAt(me, { x: 5.1, y: 0 }, view)).toEqual({ creature: 'goblin' });
    expect(goalAt(me, { x: 3.3, y: 0.1 }, view)).toEqual({ point: { x: 3, y: 0 } });
    expect(goalAt(me, { x: 4, y: 1 }, view)).toEqual({ point: { x: 4, y: 1 } });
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
