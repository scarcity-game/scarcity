import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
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

const wall = entity('entity:wall', {
  entityKind: 'fixed',
  prototype: 'stone-wall',
  name: 'stone wall',
  material: 'granite',
  polygon: [
    { x: 0, y: 0 },
    { x: 20, y: 0 },
    { x: 20, y: 1 },
    { x: 0, y: 1 },
  ],
  position: { x: 10, y: 0.5 },
});
const mouse = entity('entity:m', { name: 'mouse', position: { x: 5, y: 4 }, radius: 0.04 });

describe('RoomSvg polygon entities', () => {
  it('draws a polygon entity as a polygon, filled by material, beneath the circles', () => {
    const { container } = render(
      <RoomSvg entities={[mouse, wall]} materialPatterns={{ granite: 'ashlar' }} />,
    );
    const polygon = container.querySelector('[data-entity-id="entity:wall"] polygon');
    expect(polygon).toHaveAttribute('points', '0,0 20,0 20,-1 0,-1');
    const top = container.querySelector('.wall-top');
    expect(top).toHaveAttribute('d', 'M0,0 20,0 20,-1 0,-1z');
    expect(top?.getAttribute('fill')).toMatch(/^url\(#.+-ashlar\)$/);
    const marks = [...container.querySelectorAll('[data-entity-id]')].map((element) =>
      element.getAttribute('data-entity-id'),
    );
    expect(marks).toEqual(['entity:wall', 'entity:m']);
    expect(container.querySelector('[data-entity-id="entity:wall"] circle')).toBeNull();
  });

  it("tiles the game's pattern in world units, once per pattern, over its fallback colour", () => {
    const other = { ...wall, id: 'entity:w2', material: 'oak' };
    const { container } = render(
      <RoomSvg entities={[wall, other]} materialPatterns={{ granite: 'setts', oak: 'setts' }} />,
    );
    const patterns = container.querySelectorAll('defs pattern');
    expect(patterns).toHaveLength(1);
    expect(patterns[0]).toHaveAttribute('patternUnits', 'userSpaceOnUse');
    expect(patterns[0]).toHaveAttribute('width', '1.6');
    expect(patterns[0]?.querySelector('rect')).toHaveAttribute('fill', '#6f7176');
    expect(patterns[0]?.querySelector('use')).toHaveAttribute('href', '#pattern.setts');
    const tops = container.querySelectorAll('.wall-top');
    expect(tops).toHaveLength(1); // one shape for one look
    expect(tops[0]).toHaveAttribute('fill', `url(#${patterns[0]?.id})`);
  });

  it('draws a wall of an unknown material flat grey, with no pattern', () => {
    const odd = { ...wall, material: 'unobtainium' };
    const { container } = render(<RoomSvg entities={[odd]} />);
    expect(container.querySelector('defs pattern')).toBeNull();
    expect(container.querySelector('.wall-top')).toHaveAttribute('fill', '#8a8a8a');
  });

  it('fits the view to the shapes, without a width or height', () => {
    const { container } = render(<RoomSvg entities={[mouse, wall]} />);
    const [x, y, width, height] = (container.querySelector('svg')?.getAttribute('viewBox') ?? '')
      .split(' ')
      .map(Number);
    expect([x, width]).toEqual([-1.9, 23.8]);
    expect(y).toBeCloseTo(-4.82);
    expect(height).toBeCloseTo(5.61, 1);
    expect(container.querySelector('.room-border')).toBeNull();
  });

  it('selects on click, shows the selection ring and highlights', () => {
    const onSelect = vi.fn();
    const { container, rerender } = render(<RoomSvg entities={[wall]} onSelect={onSelect} />);
    fireEvent.click(screen.getByRole('button', { name: 'stone wall' }));
    expect(onSelect).toHaveBeenCalledWith('entity:wall');
    rerender(<RoomSvg entities={[wall]} selectedId="entity:wall" />);
    expect(container.querySelector('polygon.selected-ring')).not.toBeNull();
    rerender(<RoomSvg entities={[wall]} highlightId="entity:wall" />);
    expect(container.querySelector('polygon.highlight-ring')).not.toBeNull();
  });
});
