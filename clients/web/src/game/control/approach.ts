// Where a click leads: what it aims at, and how far up to a creature the way goes instead of into it.
import { entityPoint } from '../../components/shapes.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField, type Point } from '../../resources/fields.ts';
import { canBeStruck, isStairs, wallBetween } from './inReach.ts';
import { apart } from './steps.ts';

/** How near a creature's centre a click aims at it, however small it is (metres). */
const AIM_RADIUS = 0.3;

type View = ReadonlyMap<string, Resource>;

/** Where a click leads to: a point, or up to a creature, wherever it is by then. */
export type Goal = { point: Point } | { creature: string };

/** The nearest of the entities `wanted` whose circle (or `AIM_RADIUS`) holds the point. */
function nearestAt(
  point: Point,
  view: View,
  wanted: (entity: Resource) => boolean,
): Resource | undefined {
  let aimed: Resource | undefined;
  let nearest = Infinity;
  for (const entity of view.values()) {
    const at = wanted(entity) ? entityPoint(entity) : null;
    if (!at) continue;
    const distance = apart(at, point);
    if (distance >= nearest || distance > Math.max(numberField(entity, 'radius') ?? 0, AIM_RADIUS))
      continue;
    aimed = entity;
    nearest = distance;
  }
  return aimed;
}

/** The creature a click at `point` aims at. */
export function aimedAt(mover: Resource, point: Point, view: View): Resource | undefined {
  return nearestAt(point, view, (entity) => entity.id !== mover.id && canBeStruck(entity));
}

/** Where a click at `point` leads: up to the creature there, onto the middle of the stairs there, else to the point. */
export function goalAt(mover: Resource, point: Point, view: View): Goal {
  const creature = aimedAt(mover, point, view);
  if (creature) return { creature: creature.id };
  const stairs = nearestAt(point, view, isStairs);
  return { point: (stairs && entityPoint(stairs)) ?? point };
}

/** Where the segment from `start`, outside the circle round `centre`, first comes within `radius` of it; `end` is inside. */
function entering(start: Point, end: Point, centre: Point, radius: number): Point {
  const way = { x: end.x - start.x, y: end.y - start.y };
  const off = { x: start.x - centre.x, y: start.y - centre.y };
  const length2 = way.x * way.x + way.y * way.y;
  const half = off.x * way.x + off.y * way.y;
  const rest = off.x * off.x + off.y * off.y - radius * radius;
  const share = (-half - Math.sqrt(Math.max(0, half * half - length2 * rest))) / length2;
  return { x: start.x + way.x * share, y: start.y + way.y * share };
}

/** How far apart the middles of two are with `gap` metres between their edges. */
function middlesApart(one: Resource, other: Resource, gap: number): number {
  return (numberField(one, 'radius') ?? 0) + (numberField(other, 'radius') ?? 0) + gap;
}

/** `legs`, the mover's way to `target`'s middle, cut `gap` metres from it, edge to edge, with no wall between. */
export function upTo(
  mover: Resource,
  target: Resource,
  { legs, gap }: { legs: readonly Point[]; gap: number },
  view: View,
): Point[] {
  const path = [entityPoint(mover), ...legs].filter((point) => point !== null);
  const centre = entityPoint(target);
  if (!centre) return [...legs];
  const keep = middlesApart(mover, target, gap);
  // Back from the end, for as long as it is that near with no wall between.
  for (let i = path.length - 1; i > 0; i -= 1) {
    const [start, end] = [path[i - 1]!, path[i]!];
    if (apart(end, centre) > keep) return path.slice(1, i + 1);
    if (apart(start, centre) > keep)
      return [...path.slice(1, i), entering(start, end, centre, keep)];
    if (wallBetween({ ...mover, position: start }, target, view)) return path.slice(1, i + 1);
  }
  return [];
}
