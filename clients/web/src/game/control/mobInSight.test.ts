import { describe, expect, it } from 'vitest';
import type { Resource } from '../../resources/cache.ts';
import { mobInSight } from './mobInSight.ts';

function entity(id: string, x: number, keys: Record<string, unknown> = {}): Resource {
  return {
    ...{ id, resourceKind: 'entity', version: 1, children: [], entityKind: 'mob' },
    ...{ position: { x, y: 0 }, radius: 0.25 },
    ...keys,
  };
}
const me = entity('me', 0, { entityKind: 'player', vision: 10 });
const wall = entity('wall', 2, {
  entityKind: 'fixed',
  polygon: [
    { x: 1.9, y: -3 },
    { x: 2.1, y: -3 },
    { x: 2.1, y: 3 },
    { x: 1.9, y: 3 },
  ],
});

function seen(...others: Resource[]) {
  return mobInSight(me, new Map([me, ...others].map((each) => [each.id, each])))?.id;
}

describe('mobInSight', () => {
  it('is the nearest mob in sight', () => {
    expect(seen(entity('far', 5), entity('near', -4))).toBe('near');
  });

  it('is none behind a wall, or beyond the vision', () => {
    expect(seen(wall, entity('hidden', 4))).toBeUndefined();
    expect(seen(entity('far', 11))).toBeUndefined();
  });

  it('counts no player, no npc and nothing only remembered', () => {
    const others = [
      entity('player', 1, { entityKind: 'player' }),
      entity('npc', 2, { entityKind: 'npc' }),
      entity('remembered', 3, { remembered: true }),
    ];
    expect(seen(...others)).toBeUndefined();
  });
});
