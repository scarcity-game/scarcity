// What a character sees: the server's rule (`docs/actions.md`, "Line of sight"; `Sight` in `libs/world-model`) on what
// the client holds. The narrative says what comes into view; nothing is hidden or decided by it.
import { polygonOf, entityPoint } from '../components/shapes.ts';
import type { Resource } from '../resources/cache.ts';
import { numberField, type Point } from '../resources/fields.ts';
import { numberAt } from '../resources/timedEffects.ts';

/** The gap, edge to edge, within which a creature is felt whatever is between. */
const FELT = 0.1;
/** How far out the sides of a creature are looked at, as a share of its radius. */
const SIDE = 0.99;

export interface Wall {
  polygon: Point[];
  /** A circle round it, which most lines miss. */
  middle: Point;
  radius: number;
}

function wallOf(polygon: Point[]): Wall {
  const xs = polygon.map((corner) => corner.x);
  const ys = polygon.map((corner) => corner.y);
  const middle = {
    x: (Math.min(...xs) + Math.max(...xs)) / 2,
    y: (Math.min(...ys) + Math.max(...ys)) / 2,
  };
  const reaches = polygon.map((corner) => Math.hypot(corner.x - middle.x, corner.y - middle.y));
  return { polygon, middle, radius: Math.max(...reaches) };
}

/** The area's walls: the entities with a cell's (or their own) polygon. */
export function wallsOf(resources: ReadonlyMap<string, Resource>): Wall[] {
  return [...resources.values()]
    .filter((resource) => resource.resourceKind === 'entity')
    .map((entity) => polygonOf(entity, resources))
    .filter((polygon): polygon is Point[] => polygon !== null)
    .map((polygon) => wallOf(polygon));
}

/** Whether the segment from `from` to `to` passes through the convex, counter-clockwise `polygon`. */
function crossesPolygon(from: Point, to: Point, polygon: Point[]): boolean {
  let enter = 0;
  let leave = 1;
  for (const [index, corner] of polygon.entries()) {
    const next = polygon[(index + 1) % polygon.length] ?? corner;
    const normal = { x: next.y - corner.y, y: corner.x - next.x };
    const outside = (from.x - corner.x) * normal.x + (from.y - corner.y) * normal.y;
    const along = (to.x - from.x) * normal.x + (to.y - from.y) * normal.y;
    if (along === 0 && outside >= 0) return false;
    if (along < 0) enter = Math.max(enter, -outside / along);
    if (along > 0) leave = Math.min(leave, -outside / along);
  }
  return enter < leave;
}

/** Whether `wall`'s circle comes near the line from `from` to `to`. */
function near(wall: Wall, from: Point, to: Point): boolean {
  const way = { x: to.x - from.x, y: to.y - from.y };
  const off = { x: wall.middle.x - from.x, y: wall.middle.y - from.y };
  const length2 = way.x * way.x + way.y * way.y || 1;
  const along = Math.min(1, Math.max(0, (off.x * way.x + off.y * way.y) / length2));
  return Math.hypot(off.x - along * way.x, off.y - along * way.y) <= wall.radius;
}

function clear(from: Point, to: Point, walls: readonly Wall[]): boolean {
  return !walls.some((wall) => near(wall, from, to) && crossesPolygon(from, to, wall.polygon));
}

/** Its middle, then either side of it as seen from `from`, `away` metres off. */
function looksAt(from: Point, at: Point, radius: number, away: number): Point[] {
  const side = (SIDE * radius) / away;
  const across = { x: -(at.y - from.y) * side, y: (at.x - from.x) * side };
  return [
    at,
    { x: at.x + across.x, y: at.y + across.y },
    { x: at.x - across.x, y: at.y - across.y },
  ];
}

/** Whether `viewer` sees or feels `other` past the walls at game time `time`. */
export function perceives(
  viewer: Resource,
  other: Resource,
  walls: readonly Wall[],
  time: number | undefined,
): boolean {
  const from = entityPoint(viewer);
  const at = entityPoint(other);
  if (!from || !at) return false;
  const away = Math.hypot(at.x - from.x, at.y - from.y);
  const radius = numberField(other, 'radius') ?? 0;
  if (away - radius - (numberField(viewer, 'radius') ?? 0) <= FELT) return true;
  if (away > (numberAt(viewer, 'vision', time) ?? Infinity)) return false;
  return looksAt(from, at, radius, away).some((place) => clear(from, place, walls));
}
