import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { RoomSvg } from './RoomSvg.tsx';

function entity(id: string, keys: Record<string, unknown> = {}): Resource {
  return {
    ...{ id, resourceKind: 'entity', version: 1, children: [], entityKind: 'mob', name: id },
    ...{ position: { x: 3, y: 2 }, radius: 0.5, damageable: true, hp: 3, maxHp: 4 },
    ...keys,
  };
}

function bars(entities: Resource[], ownId?: string) {
  const { container } = render(<RoomSvg entities={entities} ownId={ownId} />);
  return [...container.querySelectorAll('[data-health-of]')];
}
function idsOf(shown: Element[]) {
  return shown.map((bar) => bar.getAttribute('data-health-of'));
}
function fillOf(bar: Element) {
  return Number(bar.querySelector('.health-fill')!.getAttribute('width'));
}

describe('health bars on the map', () => {
  it('fill by the share of its hp a creature has left', () => {
    const [bar] = bars([entity('goblin')]);
    expect(Number(bar!.querySelector('.health-track')!.getAttribute('width'))).toBe(1);
    expect(fillOf(bar!)).toBe(0.75);
  });

  it('are on every creature but my own', () => {
    const all = [entity('me', { entityKind: 'player' }), entity('goblin'), entity('rat')];
    expect(idsOf(bars(all, 'me'))).toEqual(['goblin', 'rat']);
  });

  it('are not on a creature that is only remembered: its hp is old', () => {
    expect(bars([entity('goblin', { remembered: true })])).toEqual([]);
  });

  it('are not on things, nor on what does not say its most hp', () => {
    const things = [
      entity('pillar', { entityKind: 'fixed' }),
      entity('ghost', { maxHp: undefined }),
      entity('orbiter', { damageable: false }),
    ];
    expect(bars(things)).toEqual([]);
  });

  it('stay inside their track, whatever the numbers', () => {
    const [dead, over] = bars([entity('dead', { hp: -1 }), entity('over', { hp: 9 })]);
    expect([fillOf(dead!), fillOf(over!)]).toEqual([0, 1]);
  });
});
