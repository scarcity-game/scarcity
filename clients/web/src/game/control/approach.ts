// Where a click leads: what it aims at, and what the server is asked for it.
import type { Destination } from '../../api/way.ts';
import type { Option } from '../../api/options.ts';
import { entityPoint } from '../../components/shapes.ts';
import { isRemembered, type Resource } from '../../resources/cache.ts';
import { numberField, type Point } from '../../resources/fields.ts';
import { apart } from './steps.ts';
import type { StopAt } from './stopAt.ts';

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

/** Something alive in sight, whose circle a click may be on. */
function isCreature(entity: Resource): boolean {
  return entity.damageable === true && typeof entity.radius === 'number' && !isRemembered(entity);
}

function isStairs(entity: Resource): boolean {
  return entity.prototype === 'stairs-down' || entity.prototype === 'stairs-up';
}

/** The creature a click at `point` aims at. */
export function aimedAt(mover: Resource, point: Point, view: View): Resource | undefined {
  return nearestAt(point, view, (entity) => entity.id !== mover.id && isCreature(entity));
}

/** Where a click at `point` leads: up to the creature there, onto the middle of the stairs there, else to the point. */
export function goalAt(mover: Resource, point: Point, view: View): Goal {
  const creature = aimedAt(mover, point, view);
  if (creature) return { creature: creature.id };
  const stairs = nearestAt(point, view, isStairs);
  return { point: (stairs && entityPoint(stairs)) ?? point };
}

/** `goal` as the server takes it. A `throw` is of what the Throw control offers first; with nothing to throw, in reach. */
export function destinationOf(goal: Goal, stopAt: StopAt, options: readonly Option[]): Destination {
  if ('point' in goal) return { to: goal.point };
  if (stopAt !== 'throw') return { to: goal.creature, distance: stopAt };
  const item = options.find(({ type }) => type === 'throw')?.params.item;
  if (typeof item !== 'string') return { to: goal.creature, distance: 'strike' };
  return { to: goal.creature, distance: 'throw', item };
}
