import { describe, expect, it } from 'vitest';
import type { Resource } from '../../resources/cache.ts';
import { stairsInReach, strikeReach, targetsInReach } from './inReach.ts';

function entity(id: string, x: number, keys: Record<string, unknown> = {}): Resource {
  return {
    ...{ id, resourceKind: 'entity', version: 1, children: [] },
    ...{ position: { x, y: 0 }, radius: 0.25, damageable: true },
    ...keys,
  };
}
function viewOf(...entities: Resource[]) {
  return new Map(entities.map((each) => [each.id, each]));
}
const sword = { wielding: { weapon: { reach: 0.9 }, mass: 1200 }, naturalWeapon: { reach: 0.3 } };

describe('strikeReach', () => {
  it('is the wielded weapon, else the natural one, else a fist', () => {
    expect(strikeReach(entity('entity:a', 0, sword))).toBe(0.9);
    expect(strikeReach(entity('entity:a', 0, { naturalWeapon: { reach: 0.4 } }))).toBe(0.4);
    expect(strikeReach(entity('entity:a', 0))).toBe(0.3);
  });
});

describe('targetsInReach', () => {
  it('measures edge to edge, nearest first, and leaves out the striker', () => {
    const striker = entity('entity:me', 0, sword);
    const edge = entity('entity:edge', 1.4); // 0.9 between the edges
    const far = entity('entity:far', 1.41);
    const near = entity('entity:near', 0.6);
    const found = targetsInReach(striker, viewOf(striker, far, edge, near));
    expect(found.map((each) => each.entity.id)).toEqual(['entity:near', 'entity:edge']);
  });

  it('leaves out what cannot be struck: a corpse, a wall, an item', () => {
    const striker = entity('entity:me', 0, sword);
    const corpse = entity('entity:corpse', 0.5, { damageable: false });
    const wall = entity('entity:wall', 0.5, { radius: undefined });
    const item = entity('item:pebble', 0.5, { resourceKind: 'item' });
    expect(targetsInReach(striker, viewOf(striker, corpse, wall, item))).toEqual([]);
  });
});

describe('stairsInReach', () => {
  const traveller = entity('entity:me', 0);
  it('finds stairs down within a metre, made or not', () => {
    const down = entity('entity:down', 1, { prototype: 'stairs-down' });
    expect(stairsInReach(traveller, viewOf(traveller, down))).toBe(down);
    const far = entity('entity:down', 1.01, { prototype: 'stairs-down' });
    expect(stairsInReach(traveller, viewOf(far))).toBeUndefined();
  });

  it('leaves out stairs up that lead nowhere', () => {
    const top = entity('entity:up', 0.5, { prototype: 'stairs-up' });
    expect(stairsInReach(traveller, viewOf(top))).toBeUndefined();
    const linked = entity('entity:up', 0.5, { prototype: 'stairs-up', to: 'entity:pair' });
    expect(stairsInReach(traveller, viewOf(linked))).toBe(linked);
  });
});
