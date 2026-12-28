import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { stashLookOf } from './stashLook.ts';

function item(name: string, keys: Record<string, unknown> = {}): Resource {
  return {
    ...{ id: `item:${name}`, resourceKind: 'item', version: 1, children: [], name, mass: 100 },
    ...{ look: { overlay: name, colours: {} } },
    ...keys,
  };
}

const PEBBLE = item('pebble', { mass: 5000 });
const CRUDE = item('maul', { slots: ['hand.main'], quality: 'crude', mass: 9000 });
const COIF = item('coif', { slots: ['head'], mass: 700 });
const PLATE = item('plate', { slots: ['body'], mass: 20000 });
const HEALING = item('healing', { draught: { effect: 'heal' } });
const FINE = item('dagger', { slots: ['hand.main'], quality: 'fine' });
const MASTER = item('cloak', { slots: ['cloak'], quality: 'masterwork' });
const LIFE = item('life', { draught: { effect: 'gain-max-hp' } });
const PRIZE = item('quintessence');

function shownOf(items: Resource[], prototype = 'stash') {
  const children = items.map(({ id }) => id);
  const stash = { id: 'entity:s', resourceKind: 'entity', version: 1, children, prototype };
  return stashLookOf(stash as Resource, new Map(items.map((each) => [each.id, each])));
}

describe('what a stash is drawn as', () => {
  it('is its most interesting item, whatever their order', () => {
    const ranked = [LIFE, MASTER, FINE, HEALING, PLATE, COIF, CRUDE, PEBBLE];
    for (const [index, best] of ranked.entries()) {
      const rest = ranked.slice(index);
      const wanted = { item: best.look, more: rest.length > 1 };
      expect(shownOf(rest)).toEqual(wanted);
      expect(shownOf([...rest].reverse())).toEqual(wanted);
    }
  });

  it('is its prize before anything else', () => {
    const children = [LIFE.id, PRIZE.id];
    const keys = { id: 'entity:s', resourceKind: 'entity', version: 1, prototype: 'stash' };
    const stash = { ...keys, children, prize: PRIZE.id } as Resource;
    const items = new Map([LIFE, PRIZE].map((each) => [each.id, each]));
    expect(stashLookOf(stash, items)).toEqual({ item: PRIZE.look, more: true });
  });

  it('is nothing for another entity, for a stash whose items are unknown, or with no look', () => {
    expect(shownOf([LIFE], 'pillar')).toBeUndefined();
    expect(shownOf([])).toBeUndefined();
    expect(shownOf([item('old', { look: undefined })])).toBeUndefined();
  });

  it('tells of an item it knows nothing of as one more', () => {
    const stash = { id: 'entity:s', resourceKind: 'entity', version: 1, prototype: 'stash' };
    const children = [COIF.id, 'item:unknown'];
    const look = stashLookOf({ ...stash, children } as Resource, new Map([[COIF.id, COIF]]));
    expect(look).toEqual({ item: COIF.look, more: true });
  });
});
