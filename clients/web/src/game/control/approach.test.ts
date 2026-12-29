import { describe, expect, it } from 'vitest';
import type { Resource } from '../../resources/cache.ts';
import { aimedAt, destinationOf, goalAt } from './approach.ts';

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

describe('destinationOf', () => {
  it('is the point, or the creature with the distance chosen', () => {
    expect(destinationOf(me, { point: { x: 1, y: 2 } }, 'strike', viewOf())).toEqual({
      to: { x: 1, y: 2 },
    });
    const goal = { creature: 'goblin' };
    expect(destinationOf(me, goal, 'strike', viewOf())).toEqual({
      to: 'goblin',
      distance: 'strike',
    });
    expect(destinationOf(me, goal, 3, viewOf())).toEqual({ to: 'goblin', distance: 3 });
  });

  it('is a throw of the first thing to throw, and in reach without one', () => {
    const goal = { creature: 'goblin' };
    const pebble: Resource = {
      ...{ id: 'pebble', resourceKind: 'item', version: 1, children: [], throwable: true },
    };
    const armed = { ...me, children: ['pebble'] };
    expect(destinationOf(armed, goal, 'throw', viewOf(armed, pebble))).toEqual({
      ...{ to: 'goblin', distance: 'throw', item: 'pebble' },
    });
    expect(destinationOf(me, goal, 'throw', viewOf())).toEqual({
      ...{ to: 'goblin', distance: 'strike' },
    });
  });
});
