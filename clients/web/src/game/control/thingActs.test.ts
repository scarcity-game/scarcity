import { describe, expect, it } from 'vitest';
import type { Option } from '../../api/options.ts';
import type { Resource } from '../../resources/cache.ts';
import { actsOn } from './thingActs.ts';

function entity(id: string, fields: Partial<Resource>): Resource {
  const at = { position: { x: 1, y: 1 }, radius: 0.2 };
  return { id, resourceKind: 'entity', version: 1, children: [], ...at, ...fields };
}
const goblin = entity('goblin', { entityKind: 'mob', damageable: true });
const stash = entity('stash', { entityKind: 'fixed', prototype: 'stash', children: ['cap'] });
const stairs = entity('stairs', { entityKind: 'fixed', prototype: 'stairs-down' });
const wall = entity('wall', { entityKind: 'fixed', prototype: 'wall' });
const cap: Resource = { id: 'cap', resourceKind: 'item', version: 1, children: [], name: 'cap' };
const missile: Resource = { ...cap, id: 'pebble', name: 'pebble' };

function wordsFor(thing: Resource, ...options: Option[]): string[] {
  return actsOn(thing, { options, missile }).map(({ words }) => words);
}

describe('what the window of a thing offers', () => {
  const strike = { type: 'strike', params: { target: 'goblin' } };
  const thrown = { type: 'throw', params: { item: 'pebble', target: 'goblin' } };

  it('offers what reaches a creature, and always to go up to it', () => {
    expect(wordsFor(goblin, strike, thrown)).toEqual(['Strike', 'Throw pebble', 'Approach']);
    const far = { ...strike, refusal: 'too-far' as const };
    expect(wordsFor(goblin, far, thrown)).toEqual(['Throw pebble', 'Approach']);
    expect(wordsFor(goblin)).toEqual(['Approach']);
  });

  it('only throws what is chosen to be thrown', () => {
    const other = { type: 'throw', params: { item: 'dagger', target: 'goblin' } };
    expect(wordsFor(goblin, other)).toEqual(['Approach']);
  });

  it('goes to a stash that is out of reach, and takes from one in reach', () => {
    const taking = { type: 'pick-up', params: { item: 'cap' } };
    expect(wordsFor(stash)).toEqual(['Go there']);
    expect(wordsFor(stash, { ...taking, refusal: 'too-far' })).toEqual(['Go there']);
    expect(wordsFor(stash, taking)).toEqual([]);
    expect(wordsFor(cap, taking)).toEqual(['Pick up']);
    expect(wordsFor(cap)).toEqual([]);
  });

  it('takes the stairs, or goes there', () => {
    expect(wordsFor(stairs, { type: 'traverse', params: { stairs: 'stairs' } })).toEqual([
      'Take stairs',
    ]);
    expect(wordsFor(stairs)).toEqual(['Go there']);
  });

  it('has nothing for what is part of the place', () => {
    expect(wordsFor(wall)).toEqual([]);
  });
});
