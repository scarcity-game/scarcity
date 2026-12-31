import { describe, expect, it } from 'vitest';
import type { Option } from '../../api/options.ts';
import type { Resource } from '../../resources/cache.ts';
import { orderOn, type Means } from './rightClick.ts';

function resource(id: string, keys: Record<string, unknown> = {}): Resource {
  return {
    ...{ id, resourceKind: 'entity', version: 1, children: [], name: id },
    ...{ position: { x: 3, y: 4 }, radius: 0.3 },
    ...keys,
  };
}
const goblin = resource('goblin', { entityKind: 'mob', damageable: true });
const dagger = resource('dagger', { resourceKind: 'item' });
const pebble = resource('pebble', { resourceKind: 'item' });
const stairs = resource('stairs', { prototype: 'stairs-down' });
function stashOf(...children: string[]) {
  return resource('stash', { prototype: 'stash', children });
}
function option(type: string, params: Record<string, string>, refusal?: Option['refusal']): Option {
  return { type, params, refusal };
}
function means(options: Option[], keys: Partial<Means> = {}): Means {
  const view = new Map([goblin, dagger, pebble].map((each) => [each.id, each]));
  return { view, options, missile: undefined, click: 'strike', ...keys };
}
const strike = option('strike', { target: 'goblin' });
const throwing = option('throw', { target: 'goblin', item: 'pebble' });
const upToIt = { words: 'go up to it', goal: { creature: 'goblin' } };

describe('a right click on a creature', () => {
  it('strikes it in reach, and else goes up to it', () => {
    expect(orderOn(goblin, means([strike]))).toEqual({
      words: 'strike',
      spec: { type: 'strike', params: { target: 'goblin' } },
    });
    const far = option('strike', { target: 'goblin' }, 'too-far');
    expect(orderOn(goblin, means([far]))).toEqual(upToIt);
  });

  it('throws when that is chosen, and strikes with nothing to throw', () => {
    const thrower = { click: 'throw', missile: pebble } as const;
    expect(orderOn(goblin, means([strike, throwing], thrower))).toMatchObject({
      words: 'throw pebble',
      spec: { type: 'throw' },
    });
    const blocked = option('throw', throwing.params as Record<string, string>, 'in-the-way');
    expect(orderOn(goblin, means([strike, blocked], thrower))).toEqual(upToIt);
    expect(orderOn(goblin, means([strike], { click: 'throw' }))).toMatchObject({ words: 'strike' });
  });

  it('only goes up to it when a distance is chosen', () => {
    expect(orderOn(goblin, means([strike], { click: 3 }))).toEqual(upToIt);
  });
});

describe('a right click on a stash', () => {
  const there = { words: 'go there', goal: { point: { x: 3, y: 4 } } };

  it('picks up the only thing in reach, and else goes there', () => {
    const near = means([option('pick-up', { item: 'dagger' })]);
    expect(orderOn(stashOf('dagger'), near)).toEqual({
      words: 'pick up dagger',
      spec: { type: 'pick-up', params: { item: 'dagger' } },
    });
    expect(orderOn(stashOf('dagger'), means([]))).toEqual(there);
  });

  it('goes to one that is too far to pick up from, however much lies there', () => {
    const far = means(['dagger', 'pebble'].map((item) => option('pick-up', { item }, 'too-far')));
    expect(orderOn(stashOf('dagger'), far)).toEqual(there);
    expect(orderOn(stashOf('dagger', 'pebble'), far)).toEqual(there);
  });

  it('lets choose among several', () => {
    const near = means(['dagger', 'pebble'].map((item) => option('pick-up', { item })));
    const stash = stashOf('dagger', 'pebble');
    expect(orderOn(stash, near)).toEqual({ words: 'choose what to pick up', stash });
  });
});

describe('a right click on stairs', () => {
  it('takes them in reach, and else goes there', () => {
    const near = means([option('traverse', { stairs: 'stairs' })]);
    expect(orderOn(stairs, near)).toMatchObject({ words: 'take the stairs' });
    expect(orderOn(stairs, means([]))).toMatchObject({ words: 'go there' });
  });
});
