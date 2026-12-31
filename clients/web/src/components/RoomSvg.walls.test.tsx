import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { RoomSvg } from './RoomSvg.tsx';

function entity(id: string, state: Record<string, unknown>): Resource {
  return { id, resourceKind: 'entity', version: 1, children: [], ...state };
}

function square(x: number, y: number) {
  return [
    { x, y },
    { x: x + 1, y },
    { x: x + 1, y: y + 1 },
    { x, y: y + 1 },
  ];
}

function wall(id: string, x: number, state: Record<string, unknown> = {}): Resource {
  return entity(id, {
    entityKind: 'fixed',
    name: id,
    material: 'granite',
    polygon: square(x, 0),
    position: { x: x + 0.5, y: 0.5 },
    ...state,
  });
}

const west = wall('entity:west', 0);
const east = wall('entity:east', 9);
const mouse = entity('entity:m', {
  entityKind: 'mob',
  name: 'mouse',
  position: { x: 8.9, y: 0.5 },
});

/** The numbers of `matrix(s 0 0 s e f)` on the tops' group. */
function topsMatrix(container: HTMLElement): number[] {
  const transform = container.querySelector('.wall-tops')!.getAttribute('transform')!;
  return transform.slice('matrix('.length, -1).split(' ').map(Number);
}

function viewBoxOf(container: HTMLElement): number[] {
  return container.querySelector('svg')!.getAttribute('viewBox')!.split(' ').map(Number);
}

/** How far the top is drawn from the plan at the right edge of the view. */
function leanAtEdge(container: HTMLElement): number {
  const [x = 0, , width = 0] = viewBoxOf(container);
  const [scale = 0, , , , right = 0] = topsMatrix(container);
  return scale * (x + width) + right - (x + width);
}

function facePaths(container: HTMLElement): string {
  return [...container.querySelectorAll('.wall-face')]
    .map((path) => path.getAttribute('d'))
    .join('|');
}

afterEach(() => vi.unstubAllGlobals());

describe('walls in perspective', () => {
  it('leans 1.4 m at the edge of the view, at any zoom', () => {
    const { container } = render(<RoomSvg entities={[west, east]} />);
    expect(leanAtEdge(container)).toBeCloseTo(1.4);
    const fitted = viewBoxOf(container)[2]!;
    fireEvent.click(screen.getByRole('button', { name: 'Zoom in' }));
    expect(viewBoxOf(container)[2]).toBeLessThan(fitted);
    expect(leanAtEdge(container)).toBeCloseTo(1.4);
  });

  it('shows the faces that look at the middle, and turns them with a pan', () => {
    const { container } = render(<RoomSvg entities={[west, east]} />);
    const before = facePaths(container);
    // Fitted, the middle is between the two: each shows the side towards the other.
    expect(before).toContain('M1,-1L1,0');
    expect(before).toContain('M9,0L9,-1');
    const svg = screen.getByRole('img', { name: 'Room' });
    for (let i = 0; i < 10; i++) fireEvent.keyDown(svg, { key: 'ArrowRight' });
    // The middle is now east of both: the east wall shows its far side instead.
    expect(facePaths(container)).toContain('M10,-1L10,0');
    expect(facePaths(container)).not.toContain('M9,0L9,-1');
  });

  it('leans by what the element shows, as soon as it is told its size', () => {
    let resized: ((size: { width: number; height: number }) => void) | undefined;
    vi.stubGlobal(
      'ResizeObserver',
      class {
        constructor(told: (entries: { contentRect: object }[]) => void) {
          resized = (contentRect) => told([{ contentRect }]);
        }
        observe() {}
        disconnect() {}
      },
    );
    const { container } = render(<RoomSvg entities={[west, east]} />);
    const [, , width = 0, height = 0] = viewBoxOf(container);
    // As high as the box, and twice as wide: the view's edge is a whole box width from the middle.
    // As a browser tells it: the numbers are getters, not the object's own.
    act(() =>
      resized!(
        new (class {
          get width() {
            return 2 * width * 100;
          }
          get height() {
            return height * 100;
          }
        })(),
      ),
    );
    expect(topsMatrix(container)[0]).toBeCloseTo(1 + 1.4 / width);
  });

  it('takes no pointer: the footprint selects the wall, and the floor beside it stays the floor', () => {
    const onSelect = vi.fn();
    const floor = entity('cell:f', { resourceKind: 'cell', kind: 'floor', polygon: square(1, 0) });
    const { container } = render(
      <RoomSvg entities={[west, east]} cells={new Map([[floor.id, floor]])} onSelect={onSelect} />,
    );
    for (const painted of container.querySelectorAll('.wall-faces, .wall-tops'))
      expect(painted).toHaveAttribute('pointer-events', 'none');
    const footprint = screen.getByRole('button', { name: 'entity:west' }).querySelector('polygon');
    expect(footprint).toHaveAttribute('points', '0,0 1,0 1,-1 0,-1'); // the plan, not the top
    fireEvent.click(footprint!);
    expect(onSelect).toHaveBeenLastCalledWith('entity:west');
    fireEvent.click(container.querySelector('[data-cell-id="cell:f"] polygon')!);
    expect(onSelect).toHaveBeenLastCalledWith(null);
  });

  it('paints a creature over the walls, where a click selects it', () => {
    const onSelect = vi.fn();
    const { container } = render(<RoomSvg entities={[mouse, west, east]} onSelect={onSelect} />);
    const mark = screen.getByRole('button', { name: 'mouse' });
    const tops = container.querySelector('.wall-tops')!;
    expect(tops.compareDocumentPosition(mark)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);
    fireEvent.click(mark.querySelector('circle')!);
    expect(onSelect).toHaveBeenCalledExactlyOnceWith('entity:m');
  });

  it('draws what is only remembered grey, faces too, under what is in sight', () => {
    const old = wall('entity:old', 4, { remembered: true });
    const { container } = render(<RoomSvg entities={[west, old]} />);
    const tops = [...container.querySelectorAll('.wall-tops path')];
    expect(tops.map((path) => path.getAttribute('class'))).toEqual([
      'wall-top',
      'wall-grey',
      'wall-top',
    ]);
    expect(tops[0]).toHaveAttribute('d', 'M4,0 5,0 5,-1 4,-1z');
    const fills = [...container.querySelectorAll<SVGPathElement>('.wall-face')].map(
      (path) => path.style.fill,
    );
    expect(fills.filter((fill) => fill.includes('var(--paper)'))).not.toHaveLength(0);
    expect(fills[0]).toContain('var(--paper)');
    expect(fills.at(-1)).not.toContain('var(--paper)');
  });

  it('rings the selected wall round its top, and the focused one too', () => {
    const { container } = render(<RoomSvg entities={[west, east]} selectedId="entity:west" />);
    const ring = container.querySelector('.wall-tops .selected-ring');
    expect(ring).toHaveAttribute('points', '0,0 1,0 1,-1 0,-1');
    const mark = screen.getByRole('button', { name: 'entity:east' });
    // jsdom matches no `:focus-visible`: as after a Tab in a browser.
    vi.spyOn(mark, 'matches').mockReturnValue(true);
    act(() => mark.focus());
    expect(container.querySelector('.wall-tops .wall-focus-ring')).toHaveAttribute(
      'points',
      '9,0 10,0 10,-1 9,-1',
    );
    act(() => mark.blur());
    expect(container.querySelector('.wall-focus-ring')).toBeNull();
  });

  it('puts what hangs on a wall half way up it, and a stain on one on its top', () => {
    const lamp = entity('entity:lamp', {
      entityKind: 'fixed',
      name: 'lamp',
      mounted: true,
      position: { x: 9, y: 0.5 },
    });
    const blood = entity('entity:blood', {
      entityKind: 'fixed',
      name: 'blood',
      on: 'entity:west',
      position: { x: 1, y: 0.5 },
    });
    const { container } = render(<RoomSvg entities={[west, east, lamp, blood, mouse]} />);
    const [scale = 0, , , , right = 0, down = 0] = topsMatrix(container);
    function movedBy(name: string) {
      const mark = screen.getByRole('button', { name });
      return mark.parentElement!.getAttribute('transform');
    }
    for (const [name, x, height] of [
      ['lamp', 9, 0.5],
      ['blood', 1, 1],
    ] as const) {
      const [, dx, dy] = /translate\((\S+) (\S+)\)/.exec(movedBy(name)!)!;
      expect(Number(dx)).toBeCloseTo(height * (scale * x + right - x));
      expect(Number(dy)).toBeCloseTo(height * (scale * -0.5 + down + 0.5));
    }
    expect(movedBy('mouse')).toBeNull();
  });

  it('paints what hangs on a wall over the faces and under the tops, and selects it', () => {
    const onSelect = vi.fn();
    const lamp = entity('entity:lamp', {
      entityKind: 'fixed',
      name: 'lamp',
      mounted: true,
      position: { x: 9, y: 0.5 },
    });
    const { container } = render(<RoomSvg entities={[lamp, west, east]} onSelect={onSelect} />);
    const mark = screen.getByRole('button', { name: 'lamp' });
    const layers = ['.wall-faces', '.wall-footprints', '.wall-tops'].map((layer) =>
      container.querySelector(layer)!,
    );
    expect(layers.map((layer) => layer.compareDocumentPosition(mark))).toEqual([
      Node.DOCUMENT_POSITION_FOLLOWING,
      Node.DOCUMENT_POSITION_FOLLOWING,
      Node.DOCUMENT_POSITION_PRECEDING,
    ]);
    expect(mark.closest('[aria-hidden], [pointer-events="none"]')).toBeNull();
    fireEvent.click(mark.querySelector('circle')!);
    expect(onSelect).toHaveBeenCalledExactlyOnceWith('entity:lamp');
  });
});
