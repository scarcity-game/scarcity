import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { RoomSvg } from './RoomSvg.tsx';

function entity(id: string, state: Record<string, unknown>): Resource {
  return {
    id,
    resourceKind: 'entity',
    version: 1,
    children: [],
    ...state,
  };
}

describe('RoomSvg', () => {
  it('draws entities at (x, -y), a fixed one like a mobile one', () => {
    const { container } = render(
      <RoomSvg
        entities={[
          entity('entity:m', {
            entityKind: 'mob',
            name: 'hermit',
            position: { x: 5, y: 7 },
          }),
          entity('entity:f', {
            entityKind: 'fixed',
            name: 'pillar',
            position: { x: 5, y: 4 },
          }),
        ]}
      />,
    );
    const circle = container.querySelector('[data-entity-id="entity:m"] circle');
    expect(circle).toHaveAttribute('cx', '5');
    expect(circle).toHaveAttribute('cy', '-7'); // y is flipped
    const fixed = container.querySelector('[data-entity-id="entity:f"] circle');
    expect(fixed).toHaveAttribute('cx', '5');
    expect(fixed).toHaveAttribute('cy', '-4');
    expect(container.querySelector('text')).toBeNull(); // no labels (#79)
  });

  it('scales by viewBox in world units to the shapes, and draws no border', () => {
    const wall = entity('entity:w', {
      entityKind: 'fixed',
      prototype: 'stone-wall',
      polygon: [
        { x: 0, y: 0 },
        { x: 10, y: 0 },
        { x: 10, y: 8 },
        { x: 0, y: 8 },
      ],
      position: { x: 5, y: 4 },
    });
    const { container } = render(<RoomSvg entities={[wall]} />);
    // Half a metre round the shapes, and the 1.4 m a wall's top may lean, in proportion on each axis.
    const box = container.querySelector('svg')?.getAttribute('viewBox')?.split(' ').map(Number);
    expect(box?.map((value) => Number(value.toFixed(2)))).toEqual([-1.9, -9.62, 13.8, 11.24]);
    expect(container.querySelector('.room-border')).toBeNull();
  });
});
