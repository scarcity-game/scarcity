import { describe, expect, it } from 'vitest';
import type { Resource } from './cache.ts';
import { resourceName } from './resourceName.ts';

function resource(id: string, fields: Partial<Resource>): Resource {
  return { id, resourceKind: 'item', version: 1, children: [], ...fields };
}
const dagger = resource('dagger', { name: 'dagger' });
const pebbles = resource('pebbles', { name: 'pebble', count: 12 });
const known = new Map([dagger, pebbles].map((each) => [each.id, each]));

function holderOf(prototype: string, ...children: string[]): Resource {
  return resource('holder', { resourceKind: 'entity', prototype, name: prototype, children });
}

describe('what a stash is called', () => {
  it('is its only item, with how many of it there are', () => {
    expect(resourceName(holderOf('stash', dagger.id), known)).toBe('dagger');
    expect(resourceName(holderOf('stash', pebbles.id), known)).toBe('pebble (12)');
  });

  it('is a stash with more in it, and while its item is not known', () => {
    expect(resourceName(holderOf('stash', dagger.id, pebbles.id), known)).toBe('stash');
    expect(resourceName(holderOf('stash', 'unknown'), known)).toBe('stash');
  });

  it('is only for a stash: a creature with one thing keeps its name', () => {
    expect(resourceName(holderOf('goblin', dagger.id), known)).toBe('goblin');
  });
});
