// What a click on the map is on, where a walk there leads, and what the server is asked for it.
import type { Destination } from '../../api/way.ts';
import { entityPoint } from '../../components/shapes.ts';
import { isRemembered, type Resource } from '../../resources/cache.ts';
import { numberField, type Point } from '../../resources/fields.ts';
import { apart } from './steps.ts';
import { isStash } from '../../sprites/stashLook.ts';
import type { CreatureClick } from './creatureClick.ts';

/** How near a creature's centre a click aims at it, however small it is (metres). */
const AIM_RADIUS = 0.3;

type View = ReadonlyMap<string, Resource>;

/** Where a walk leads to: a point, up to a creature, wherever it is by then, or to all there is to pick up. */
export type Goal = { point: Point } | { creature: string } | { loot: true };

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

/** Something alive in sight. */
export function isCreature(entity: Resource): boolean {
  return entity.damageable === true && typeof entity.radius === 'number' && !isRemembered(entity);
}

export function isStairs(entity: Resource): boolean {
  return entity.prototype === 'stairs-down' || entity.prototype === 'stairs-up';
}

/** What a click at `point` is on, for the `mover`: a creature before a stash, and that before stairs. */
export function thingAt(mover: Resource, point: Point, view: View): Resource | undefined {
  return (
    nearestAt(point, view, (entity) => entity.id !== mover.id && isCreature(entity)) ??
    nearestAt(point, view, isStash) ??
    nearestAt(point, view, isStairs)
  );
}

/** Up to `thing` if it is a creature, else onto its middle; null for one that is nowhere. */
export function goalOf(thing: Resource): Goal | null {
  if (isCreature(thing)) return { creature: thing.id };
  const point = entityPoint(thing);
  return point && { point };
}

/** `goal` as the server takes it. A `throw` is of `missile`; with nothing to throw, in reach of a strike. */
export function destinationOf(
  goal: Goal,
  click: CreatureClick,
  missile: string | undefined,
): Destination {
  if ('point' in goal) return { to: goal.point };
  if ('loot' in goal) return { to: 'loot' };
  if (click !== 'throw') return { to: goal.creature, distance: click };
  if (missile === undefined) return { to: goal.creature, distance: 'strike' };
  return { to: goal.creature, distance: 'throw', item: missile };
}
