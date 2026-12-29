import { describe, expect, it } from 'vitest';
import type { Resource } from '../../resources/cache.ts';
import { mobsInSight } from './mobInSight.ts';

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
  return mobsInSight(me, new Map([me, ...others].map((each) => [each.id, each])), 10).map(
    ({ id }) => id,
  );
}

describe('mobsInSight', () => {
  it('is the mobs in sight, nearest first', () => {
    expect(seen(entity('far', 5), entity('near', -4))).toEqual(['near', 'far']);
  });

  it('is none behind a wall, or beyond the vision', () => {
    expect(seen(wall, entity('hidden', 4))).toEqual([]);
    expect(seen(entity('far', 11))).toEqual([]);
  });

  it('is as far as eagle eyes see, until they end', () => {
    const timedEffects = [{ name: 'eagle-eyes', changes: { vision: 1.5 }, span: { until: 10.5 } }];
    const eagle = { ...me, timedEffects };
    const view = new Map([eagle, entity('far', 14)].map((each) => [each.id, each]));
    expect(mobsInSight(eagle, view, 10).map(({ id }) => id)).toEqual(['far']);
    expect(mobsInSight(eagle, view, 10.5)).toEqual([]);
  });

  it('counts no player, no npc and nothing only remembered', () => {
    const others = [
      entity('player', 1, { entityKind: 'player' }),
      entity('npc', 2, { entityKind: 'npc' }),
      entity('remembered', 3, { remembered: true }),
    ];
    expect(seen(...others)).toEqual([]);
  });
});
