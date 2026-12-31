import { act, fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { PREFS } from '../prefs/catalogue.ts';
import { writePreference } from '../prefs/store.ts';
import { RoomSvg } from './RoomSvg.tsx';

function resource(id: string, resourceKind: string, state: Record<string, unknown>): Resource {
  return {
    id,
    resourceKind,
    version: 1,
    children: [],
    ...state,
  };
}

function square(x: number, y: number) {
  return [
    { x, y },
    { x: x + 1, y },
    { x: x + 1, y: y + 1 },
    { x, y: y + 1 },
  ];
}

const wallCell = resource('cell:w', 'cell', { kind: 'wall', polygon: square(0, 0) });
const floorCell = resource('cell:f', 'cell', { kind: 'floor', polygon: square(1, 0) });
const rockCell = resource('cell:r', 'cell', { kind: 'rock', polygon: square(5, 5) });
const cells = new Map([wallCell, floorCell, rockCell].map((cell) => [cell.id, cell]));

const wall = resource('entity:wall', 'entity', {
  entityKind: 'fixed',
  prototype: 'wall',
  name: 'granite wall',
  material: 'granite',
  cell: 'cell:w',
  position: { x: 0.5, y: 0.5 },
});

describe('RoomSvg walls from cells', () => {
  it("draws a wall with its cell's polygon and its material's pattern", () => {
    const { container } = render(
      <RoomSvg entities={[wall]} cells={cells} materialPatterns={{ granite: 'ashlar' }} />,
    );
    const polygon = container.querySelector('[data-entity-id="entity:wall"] polygon');
    expect(polygon).toHaveAttribute('points', '0,0 1,0 1,-1 0,-1');
    const top = container.querySelector('.wall-top');
    expect(top).toHaveAttribute('d', 'M0,0 1,0 1,-1 0,-1z');
    expect(top?.getAttribute('fill')).toMatch(/^url\(#.+-ashlar\)$/);
  });

  it('draws nothing for a wall whose cell is not loaded, not a disc', () => {
    const { container } = render(<RoomSvg entities={[wall]} cells={new Map()} />);
    expect(container.querySelector('[data-entity-id="entity:wall"]')).toBeNull();
  });

  it('fits the view to the walls and the floor, not to the rock cells', () => {
    const { container } = render(<RoomSvg entities={[wall]} cells={cells} />);
    const [x, , width] = (container.querySelector('svg')?.getAttribute('viewBox') ?? '')
      .split(' ')
      .map(Number);
    // Half a metre round the walls, and room for the 1.4 m their tops may lean.
    expect([x, width]).toEqual([-1.9, 5.8]);
  });
});

describe('RoomSvg floor', () => {
  const remembered = resource('cell:m', 'cell', {
    kind: 'floor',
    polygon: square(2, 0),
    remembered: true,
  });
  const floor = new Map([...cells, [remembered.id, remembered]]);

  it("has the area's texture, and another where it is only remembered", () => {
    const { container } = render(<RoomSvg entities={[wall]} cells={floor} floor="moss" />);
    const fills = [...container.querySelectorAll('.floor-fill')];
    expect(fills.map((fill) => fill.getAttribute('d'))).toEqual([
      'M2,0 3,0 3,-1 2,-1z',
      'M1,0 2,0 2,-1 1,-1z',
    ]);
    const tiles = fills.map((fill) =>
      container.querySelector(fill.getAttribute('fill')!.slice('url('.length, -1)),
    );
    for (const tile of tiles)
      expect(tile?.querySelector('use')).toHaveAttribute('href', '#pattern.floor-moss');
    expect(tiles[0]).not.toBe(tiles[1]);
  });

  it('fills a cell that has a floor of its own with that one, in one shape for each floor', () => {
    const paved = [
      resource('cell:p', 'cell', { kind: 'floor', polygon: square(3, 0), floor: 'flagstone' }),
      resource('cell:q', 'cell', { kind: 'floor', polygon: square(4, 0), floor: 'flagstone' }),
    ];
    const both = new Map([floorCell, ...paved].map((cell) => [cell.id, cell]));
    const { container } = render(<RoomSvg entities={[]} cells={both} floor="moss" />);
    const drawn = [...container.querySelectorAll('.floor-fill')]
      .filter((fill) => fill.getAttribute('d') !== '')
      .map((fill) => {
        const tile = container.querySelector(fill.getAttribute('fill')!.slice('url('.length, -1));
        return [fill.getAttribute('d'), tile?.querySelector('use')?.getAttribute('href')];
      });
    expect(drawn).toEqual([
      ['M1,0 2,0 2,-1 1,-1z', '#pattern.floor-moss'],
      ['M3,0 4,0 4,-1 3,-1zM4,0 5,0 5,-1 4,-1z', '#pattern.floor-flagstone'],
    ]);
  });

  it('tells which cell is hovered, and that it is left', () => {
    const onHover = vi.fn();
    const { container } = render(<RoomSvg entities={[wall]} cells={floor} onHover={onHover} />);
    const mark = container.querySelector('[data-cell-id="cell:m"]')!;
    fireEvent.pointerOver(mark.querySelector('polygon')!);
    expect(onHover).toHaveBeenLastCalledWith('cell:m', mark);
    fireEvent.pointerOut(mark, { relatedTarget: container.querySelector('svg') });
    expect(onHover).toHaveBeenLastCalledWith(null, null);
  });

  it('leaves a click to the map while its cells are not outlined', () => {
    const onSelect = vi.fn();
    const { container } = render(<RoomSvg entities={[wall]} cells={floor} onSelect={onSelect} />);
    fireEvent.click(container.querySelector('[data-cell-id="cell:f"]')!);
    expect(onSelect).toHaveBeenCalledExactlyOnceWith(null);
  });
});

describe('RoomSvg floor cells (the "Show floor cells" preference)', () => {
  function outlined(container: HTMLElement) {
    return [...container.querySelectorAll('.floor-cell.outlined')].map((group) =>
      group.getAttribute('data-cell-id'),
    );
  }

  it('outlines none by default, and only the floor cells when the preference is on', () => {
    const { container } = render(<RoomSvg entities={[wall]} cells={cells} />);
    expect(outlined(container)).toEqual([]);
    act(() => writePreference(PREFS.showFloorCells, true));
    expect(outlined(container)).toEqual(['cell:f']);
    act(() => writePreference(PREFS.showFloorCells, false));
    expect(outlined(container)).toEqual([]);
  });

  it('has no switch of its own on the map', () => {
    render(<RoomSvg entities={[wall]} cells={cells} />);
    expect(screen.queryByRole('button', { name: /floor cells/i })).toBeNull();
  });

  it('picks a cell on click and marks the selected one', () => {
    writePreference(PREFS.showFloorCells, true);
    const onSelect = vi.fn();
    const { container, rerender } = render(
      <RoomSvg entities={[wall]} cells={cells} onSelect={onSelect} />,
    );
    fireEvent.click(container.querySelector('[data-cell-id="cell:f"]')!);
    expect(onSelect).toHaveBeenCalledExactlyOnceWith('cell:f');
    rerender(<RoomSvg entities={[wall]} cells={cells} selectedId="cell:f" />);
    expect(container.querySelector('[data-cell-id="cell:f"] .selected-ring')).not.toBeNull();
  });
});
