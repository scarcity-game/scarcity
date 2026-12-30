import { describe, expect, it } from 'vitest';
import type { Resource } from '../../resources/cache.ts';
import { destinationOf, goalOf, thingAt } from './approach.ts';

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

const stairs = entity('stairs', 3, { prototype: 'stairs-down', damageable: false, radius: 0.4 });

describe('thingAt', () => {
  it('is the nearest creature there, however small', () => {
    const view = viewOf(entity('goblin', 5), entity('mouse', 5.4, { radius: 0.04 }));
    expect(thingAt(me, { x: 5.3, y: 0 }, view)?.id).toBe('mouse');
    expect(thingAt(me, { x: 5.1, y: 0.1 }, view)?.id).toBe('goblin');
  });

  it('is the creature on a stash, and the stash on stairs', () => {
    const stash = entity('stash', 3, { prototype: 'stash', damageable: false, radius: 0.1 });
    const at = { x: 3.1, y: 0 };
    expect(thingAt(me, at, viewOf(stairs, stash, entity('goblin', 3)))?.id).toBe('goblin');
    expect(thingAt(me, at, viewOf(stairs, stash))?.id).toBe('stash');
    expect(thingAt(me, at, viewOf(stairs))?.id).toBe('stairs');
  });

  it('is nothing on empty floor, on myself, or on what is only part of the place', () => {
    const view = viewOf(entity('goblin', 5), entity('corpse', 3, { damageable: false }));
    for (const x of [4, 0, 3]) expect(thingAt(me, { x, y: 0 }, view)).toBeUndefined();
  });
});

describe('goalOf', () => {
  it('is up to a creature, and onto the middle of anything else', () => {
    expect(goalOf(entity('goblin', 5))).toEqual({ creature: 'goblin' });
    expect(goalOf(stairs)).toEqual({ point: { x: 3, y: 0 } });
    expect(goalOf(entity('goblin', 5, { remembered: true }))).toEqual({ point: { x: 5, y: 0 } });
  });
});

describe('destinationOf', () => {
  const goal = { creature: 'goblin' };

  it('is the point, or the creature with the distance chosen', () => {
    expect(destinationOf({ point: { x: 1, y: 2 } }, 'strike', undefined)).toEqual({
      to: { x: 1, y: 2 },
    });
    expect(destinationOf(goal, 'strike', undefined)).toEqual({ to: 'goblin', distance: 'strike' });
    expect(destinationOf(goal, 3, undefined)).toEqual({ to: 'goblin', distance: 3 });
  });

  it('is a throw of what is chosen, and in reach with nothing to throw', () => {
    expect(destinationOf(goal, 'throw', 'pebble')).toEqual({
      ...{ to: 'goblin', distance: 'throw', item: 'pebble' },
    });
    expect(destinationOf(goal, 'throw', undefined)).toEqual({ to: 'goblin', distance: 'strike' });
  });
});
