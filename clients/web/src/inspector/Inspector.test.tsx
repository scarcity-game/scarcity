import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { Inspector } from './Inspector.tsx';

const area: Resource = {
  id: 'area:1',
  resourceKind: 'area',
  version: 1,
  children: ['entity:2'],
  name: 'Dungeon 3',
  depth: 3,
  time: 0,
};
const stairs: Resource = {
  id: 'entity:2',
  resourceKind: 'entity',
  version: 1,
  children: [],
  entityKind: 'fixed',
  prototype: 'stairs-up',
  name: 'stairs up',
  to: null,
};

describe('Inspector of stairs', () => {
  it('says where they lead, with no id and no way up to the area', () => {
    render(
      <Inspector
        shown={stairs}
        resources={
          new Map([
            [area.id, area],
            [stairs.id, stairs],
          ])
        }
        onSelect={vi.fn()}
        isStale={() => false}
      />,
    );
    expect(screen.getByText('up (to another area)')).toBeInTheDocument();
    expect(screen.queryByText(/entity:/)).toBeNull();
    expect(screen.queryByRole('button', { name: /^Show/ })).toBeNull();
  });
});

describe('Inspector with something remembered', () => {
  const stashed: Resource = {
    id: 'entity:stash',
    resourceKind: 'entity',
    version: 1,
    children: ['item:cloak'],
    name: 'stash',
    remembered: true,
  };
  const cloak: Resource = {
    id: 'item:cloak',
    resourceKind: 'item',
    version: 1,
    children: [],
    name: 'cloak',
  };

  function inspect(selected: Resource, followedId: string | null = null) {
    const onSelect = vi.fn();
    const following = { followedId, follow: vi.fn(), stop: vi.fn() };
    render(
      <Inspector
        shown={selected}
        resources={new Map([area, stashed, cloak].map((each) => [each.id, each]))}
        onSelect={onSelect}
        isStale={() => false}
        following={following}
      />,
    );
    return onSelect;
  }

  it('says so and does not offer to follow it', () => {
    inspect(stashed);
    expect(screen.getByText('Last seen here; out of sight now')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Follow' })).toBeNull();
  });

  it('says so of an item it holds, which leads back to it', () => {
    const onSelect = inspect(cloak);
    expect(screen.getByText('Last seen here; out of sight now')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Show container: stash' }));
    expect(onSelect).toHaveBeenCalledWith(stashed.id);
  });

  it('still lets the viewer stop following what went out of sight', () => {
    inspect(stashed, stashed.id);
    expect(screen.getByRole('button', { name: 'Stop following' })).toBeInTheDocument();
  });
});
