// Walls in one-point perspective from above (docs/decisions.md): a wall's top is its footprint scaled about the
// middle of the view, and a face joins each outer edge that looks at the middle to its raised copy. SVG user units.
import { pixelsPerUnit, type Box, type Point } from './viewport.ts';

/** How far a wall's top leans at the edge of the view, in metres. */
export const LEAN_M = 1.4;

/** The share of a wall's height at which what hangs on it sits. */
export const HUNG_HEIGHT = 0.5;

/** What the lean is worked out from: the view's middle and how much a top is magnified about it. */
export interface LeanView {
  c: Point;
  s: number;
}

export interface Size {
  width: number;
  height: number;
}

/**
 * The lean of the view showing `box` in an element of `size` pixels (absent: the box is all there is to see). The
 * edge of the view is half its longer side from the middle, so the margins beside the box count.
 */
export function leanViewOf(box: Box, size: Size | null): LeanView {
  let seen = Math.max(box.w, box.h);
  if (size && size.width > 0 && size.height > 0) {
    // Read one by one: a browser's `DOMRectReadOnly` has its numbers on its prototype, which a spread leaves behind.
    const { width, height } = size;
    seen = Math.max(width, height) / pixelsPerUnit({ left: 0, top: 0, width, height }, box);
  }
  return { c: { x: box.x + box.w / 2, y: box.y + box.h / 2 }, s: 1 + (2 * LEAN_M) / seen };
}

/** Where the point of a wall's top over `point` is drawn. */
export function raised(point: Point, { c, s }: LeanView): Point {
  return { x: c.x + (point.x - c.x) * s, y: c.y + (point.y - c.y) * s };
}

/**
 * The box grown so that the tops of walls inside it, less `pad` from its sides, are inside it too when it is what
 * the view shows.
 */
export function withRoomForTops(box: Box, pad: number): Box {
  const [halfW, halfH] = [box.w / 2 - pad, box.h / 2 - pad];
  const reach = Math.max(halfW, halfH);
  if (reach <= 0) return box;
  const [x, y] = [(LEAN_M * halfW) / reach, (LEAN_M * halfH) / reach];
  return { x: box.x - x, y: box.y - y, w: box.w + 2 * x, h: box.h + 2 * y };
}

/** An edge of a wall's footprint; its outward normal is (nx, ny), to the right of `from` → `to` on screen. */
export interface WallEdge {
  from: Point;
  to: Point;
  nx: number;
  ny: number;
}

function edgesOf(points: readonly Point[]): WallEdge[] {
  let area = 0;
  for (const [i, point] of points.entries()) {
    const before = points.at(i - 1)!;
    area += before.x * point.y - point.x * before.y;
  }
  return points.flatMap((end, i) => {
    const start = points.at(i - 1)!;
    const length = Math.hypot(end.x - start.x, end.y - start.y);
    if (length === 0) return [];
    // Either way round the polygon goes, the outside is then to the same side.
    const [from, to] = area < 0 ? [end, start] : [start, end];
    return [{ from, to, nx: (to.y - from.y) / length, ny: (from.x - to.x) / length }];
  });
}

function keyOf({ from, to }: WallEdge): string {
  const [first, second] = [`${from.x},${from.y}`, `${to.x},${to.y}`];
  return first < second ? `${first} ${second}` : `${second} ${first}`;
}

/**
 * For each shape, its edges that no other shape shares, found by their end points: the cells of a generated area
 * share exact vertices. An edge shared only in part counts as outer; the neighbour's top covers its face.
 */
export function outerEdges(shapes: readonly (readonly Point[])[]): WallEdge[][] {
  const all = shapes.map((shape) => edgesOf(shape));
  const uses = new Map<string, number>();
  for (const edges of all)
    for (const edge of edges) uses.set(keyOf(edge), (uses.get(keyOf(edge)) ?? 0) + 1);
  return all.map((edges) => edges.filter((edge) => uses.get(keyOf(edge)) === 1));
}

/** The faces of those edges that look at the view's middle, as one path: all wound the same way, so none cancel. */
export function facePath(edges: readonly WallEdge[], view: LeanView): string {
  let path = '';
  for (const { from, to, nx, ny } of edges) {
    if ((view.c.x - from.x) * nx + (view.c.y - from.y) * ny <= 0) continue;
    const [up, along] = [raised(from, view), raised(to, view)];
    path += `M${from.x},${from.y}L${to.x},${to.y}L${along.x.toFixed(3)},${along.y.toFixed(3)}L${up.x.toFixed(3)},${up.y.toFixed(3)}z`;
  }
  return path;
}
