import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { RoomSvg } from './RoomSvg.tsx';

function mob(name: string, action: string, keys: Record<string, unknown> = {}): Resource {
  return {
    ...{ id: name, resourceKind: 'entity', version: 1, children: [], entityKind: 'mob', name },
    ...{ position: { x: 3, y: 2 }, radius: 0.5, damageable: true },
    actionInProgress: { type: action, params: {}, start: 0, end: 1e12 },
    ...keys,
  };
}

describe('who sleeps, on the map', () => {
  it('is marked and named so, but not one that is awake or only remembered', () => {
    const { container } = render(
      <RoomSvg
        entities={[
          mob('goblin', 'sleep'),
          mob('rat', 'wait'),
          mob('jackal', 'sleep', { remembered: true }),
        ]}
      />,
    );
    const marked = [...container.querySelectorAll('[data-asleep]')];
    expect(marked.map((mark) => mark.getAttribute('data-asleep'))).toEqual(['goblin']);
    expect(screen.getByRole('button', { name: 'goblin, asleep' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'rat' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'jackal' })).toBeInTheDocument();
  });
});
