import { fireEvent, render, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { ChildList } from './ChildList.tsx';

function entity(id: string, name: string, keys: Record<string, unknown>, children: string[] = []) {
  return { id, resourceKind: 'entity', version: 1, children, name, ...keys } as Resource;
}

function at(x: number) {
  return { position: { x, y: 0 } };
}

const alice = entity('entity:alice', 'alice', { entityKind: 'player', ...at(0) });
const dagger = { ...entity('item:dagger', 'dagger', {}), resourceKind: 'item' };
const things = [
  entity('entity:w1', 'granite wall', { entityKind: 'fixed', prototype: 'wall', ...at(1) }),
  entity('entity:corpse', 'rat corpse', { entityKind: 'fixed', prototype: 'corpse', ...at(2) }),
  entity('entity:down', 'stairs down', {
    entityKind: 'fixed',
    prototype: 'stairs-down',
    ...at(3),
  }),
  entity('entity:stash', 'stash', { entityKind: 'fixed', prototype: 'stash', ...at(9) }, [
    dagger.id,
  ]),
  entity('entity:wolf', 'wolf', { entityKind: 'mob', prototype: 'wolf', ...at(4) }),
  entity('entity:bat', 'cave bat', { entityKind: 'mob', prototype: 'cave-bat', ...at(8) }),
  entity('entity:w2', 'granite wall', { entityKind: 'fixed', prototype: 'wall', ...at(5) }),
  entity('entity:lamp', 'wall lamp', { entityKind: 'fixed', prototype: 'wall-lamp', ...at(6) }),
  alice,
];
const area: Resource = {
  id: 'area:1',
  resourceKind: 'area',
  version: 1,
  children: things.map(({ id }) => id),
  name: 'Dungeon 2',
};
const resources = new Map([area, dagger, ...things].map((each) => [each.id, each]));

function show(own?: Resource) {
  const onSelect = vi.fn();
  render(<ChildList parent={area} {...{ resources, own, onSelect }} />);
  return onSelect;
}

function names(): (string | null)[] {
  const list = screen.getByRole('list', { name: 'In Dungeon 2' });
  return within(list)
    .getAllByRole('button')
    .map((button) => button.textContent);
}

function sortBy(order: string) {
  fireEvent.change(screen.getByRole('combobox', { name: 'Sort by' }), { target: { value: order } });
}

beforeEach(() => window.localStorage.clear());

describe('what is in an area', () => {
  it('has who is there first, then stashes and stairs, and the fixtures folded away', () => {
    show(alice);
    expect(names()).toEqual(['alice', 'cave bat', 'wolf', 'stash', 'stairs down', 'rat corpse']);
    expect(screen.getByText('2 walls, 1 fixture').closest('details')).not.toHaveAttribute('open');
    expect(screen.getByText('dagger')).toBeInTheDocument();
  });

  it('sorts by name or by distance from the user, and keeps the choice', () => {
    show(alice);
    sortBy('nearest');
    expect(names()).toEqual(['alice', 'rat corpse', 'stairs down', 'wolf', 'cave bat', 'stash']);
    expect(screen.getByText('dagger · 9 m')).toBeInTheDocument();
    sortBy('name');
    expect(names()).toEqual(['alice', 'cave bat', 'rat corpse', 'stairs down', 'stash', 'wolf']);
    expect(window.localStorage.getItem('scarcity.childOrder.v1')).toBe('"name"');
  });

  it('offers a spectator no distance, and goes by kind when one was chosen', () => {
    window.localStorage.setItem('scarcity.childOrder.v1', '"nearest"');
    show();
    expect(within(screen.getByRole('combobox')).getAllByRole('option')).toHaveLength(2);
    expect(names().slice(0, 4)).toEqual(['alice', 'cave bat', 'wolf', 'stash']);
  });

  it('leaves out what is only remembered when asked to, and keeps the choice', () => {
    const wolf = resources.get('entity:wolf')!;
    const wall = resources.get('entity:w1')!;
    const remembering = new Map<string, Resource>(resources)
      .set(wolf.id, { ...wolf, remembered: true })
      .set(wall.id, { ...wall, remembered: true });
    render(<ChildList parent={area} resources={remembering} own={alice} onSelect={vi.fn()} />);
    expect(names()).toContain('wolf');
    fireEvent.click(screen.getByRole('checkbox', { name: 'In sight only' }));
    expect(names()).toEqual(['alice', 'cave bat', 'stash', 'stairs down', 'rat corpse']);
    expect(screen.getByText('1 wall, 1 fixture')).toBeInTheDocument();
    expect(window.localStorage.getItem('scarcity.childrenInSight.v1')).toBe('true');
  });

  it('offers a spectator, who sees all, no such choice', () => {
    window.localStorage.setItem('scarcity.childrenInSight.v1', 'true');
    show();
    expect(screen.queryByRole('checkbox')).toBeNull();
    expect(names()).toContain('wolf');
  });

  it('selects a row', () => {
    const onSelect = show(alice);
    fireEvent.click(screen.getByRole('button', { name: 'wolf' }));
    expect(onSelect).toHaveBeenCalledWith('entity:wolf');
  });
});
