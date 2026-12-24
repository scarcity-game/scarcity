import { describe, expect, it } from 'vitest';
import type { Resource } from '../../resources/cache.ts';
import { groundItems } from './itemRules.ts';

function resource(
  id: string,
  keys: Record<string, unknown> = {},
  children: string[] = [],
): Resource {
  return { id, resourceKind: id.split(':')[0] ?? '', version: 1, children, ...keys };
}

function stash(id: string, item: string, keys: Record<string, unknown> = {}): Resource {
  return resource(id, { prototype: 'stash', position: { x: 0.5, y: 0 }, ...keys }, [item]);
}

describe('groundItems', () => {
  it('offers nothing from a stash that is only remembered', () => {
    const view = new Map(
      [
        stash('entity:seen', 'item:cloak'),
        stash('entity:old', 'item:amulet', { remembered: true }),
        resource('item:cloak'),
        resource('item:amulet'),
      ].map((each) => [each.id, each]),
    );
    const found = groundItems(resource('entity:me', { position: { x: 0, y: 0 } }), view);
    expect(found.map((item) => item.id)).toEqual(['item:cloak']);
  });
});
