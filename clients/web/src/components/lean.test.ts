import { describe, expect, it } from 'vitest';
import {
  facePath,
  leanViewOf,
  outerEdges,
  raised,
  withRoomForTops,
  type WallEdge,
} from './lean.ts';
import type { Box, Point } from './viewport.ts';

function square(x: number, y: number, size = 1): Point[] {
  return [
    { x, y },
    { x: x + size, y },
    { x: x + size, y: y + size },
    { x, y: y + size },
  ];
}

/** Each edge as its end points and outward normal, whichever way round it was given. */
function sorted(edges: WallEdge[]): string[] {
  return edges
    .map(({ from, to, nx, ny }) => {
      const ends = [`${from.x},${from.y}`, `${to.x},${to.y}`];
      ends.sort((first, second) => first.localeCompare(second));
      return `${ends.join(' ')} out ${nx + 0},${ny + 0}`;
    })
    .sort((first, second) => first.localeCompare(second));
}

describe('outer edges', () => {
  it('leaves out the edge two walls share, whichever way round each goes', () => {
    const [left, right] = outerEdges([square(0, 0), square(1, 0).reverse()]);
    expect(sorted(left!)).toEqual(['0,0 0,1 out -1,0', '0,0 1,0 out 0,-1', '0,1 1,1 out 0,1']);
    expect(sorted(right!)).toEqual(['1,0 2,0 out 0,-1', '1,1 2,1 out 0,1', '2,0 2,1 out 1,0']);
  });

  it('gives a wall of its own shape every edge, facing out of it even where it is notched', () => {
    const notched = [
      { x: 0, y: 0 },
      { x: 3, y: 0 },
      { x: 3, y: 2 },
      { x: 2, y: 2 },
      { x: 2, y: 1 },
      { x: 0, y: 1 },
      { x: 0, y: 1 },
    ];
    expect(sorted(outerEdges([notched])[0]!)).toEqual([
      '0,0 0,1 out -1,0',
      '0,0 3,0 out 0,-1',
      '0,1 2,1 out 0,1',
      '2,1 2,2 out -1,0',
      '2,2 3,2 out 0,1',
      '3,0 3,2 out 1,0',
    ]);
  });
});

describe('faces', () => {
  const edges = outerEdges([square(4, 0)])[0]!;

  it('are only those of the edges that look at the middle of the view', () => {
    // The wall is east of the middle: its west side shows, and no other.
    const path = facePath(edges, { c: { x: 0, y: 0.5 }, s: 2 });
    expect(path).toBe('M4,1L4,0L8.000,-0.500L8.000,1.500z');
  });

  it('turn to the other side once the view has panned past the wall', () => {
    const path = facePath(edges, { c: { x: 10, y: 0.5 }, s: 2 });
    expect(path).toBe('M5,0L5,1L0.000,1.500L0.000,-0.500z');
  });
});

describe('the lean', () => {
  const size = { width: 1000, height: 500 };

  it.each<Box>([
    { x: 0, y: 0, w: 80, h: 40 },
    { x: 30, y: 10, w: 10, h: 5 },
  ])('is 1.4 m at the edge of a view %o', (box) => {
    const view = leanViewOf(box, size);
    const edge = { x: box.x + box.w, y: box.y + box.h / 2 };
    expect(raised(edge, view).x - edge.x).toBeCloseTo(1.4);
    expect(raised(view.c, view)).toEqual(view.c);
  });

  it('counts the margin an element of another shape shows beside the box', () => {
    // A square box in a wide element: 20 m high, 40 m seen across.
    const view = leanViewOf({ x: 0, y: 0, w: 20, h: 20 }, size);
    const edge = { x: view.c.x + 20, y: view.c.y };
    expect(raised(edge, view).x - edge.x).toBeCloseTo(1.4);
  });

  it('leaves room in a fitted view for the tops of the outermost walls', () => {
    const [pad, walls] = [0.5, { x: 0, y: 0, w: 30, h: 10 }];
    const fitted = withRoomForTops(
      { x: walls.x - pad, y: walls.y - pad, w: walls.w + 2 * pad, h: walls.h + 2 * pad },
      pad,
    );
    for (const element of [null, { width: 1000, height: 1000 }, { width: 2000, height: 300 }]) {
      const view = leanViewOf(fitted, element);
      const corner = raised({ x: 30, y: 10 }, view);
      expect(corner.x).toBeLessThan(fitted.x + fitted.w);
      expect(corner.y).toBeLessThan(fitted.y + fitted.h);
    }
  });
});
