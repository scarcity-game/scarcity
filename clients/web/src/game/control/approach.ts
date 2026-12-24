// Moving up to a creature: a move aimed at one stops within melee reach of it instead of running into it.
import { positionOf, type Point } from '../../components/shapes.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField } from '../../resources/fields.ts';
import { canBeStruck, gapBetween, strikeReach } from './inReach.ts';

/** How near a creature's centre a click aims at it, however small it is (metres). */
const AIM_RADIUS = 0.3;

/** The gap left, as a share of the reach: inside it, so rounding or a small shift doesn't put the creature out of reach. */
const STOP_SHARE = 0.9;

/** The creature a click at `point` aims at: the nearest whose circle (or `AIM_RADIUS`) holds the point. */
export function aimedAt(
  mover: Resource,
  point: Point,
  view: ReadonlyMap<string, Resource>,
): Resource | undefined {
  let aimed: Resource | undefined;
  let nearest = Infinity;
  for (const entity of view.values()) {
    const at = entity.id !== mover.id && canBeStruck(entity) ? positionOf(entity) : null;
    if (!at) continue;
    const distance = Math.hypot(at.x - point.x, at.y - point.y);
    if (distance >= nearest || distance > Math.max(numberField(entity, 'radius') ?? 0, AIM_RADIUS))
      continue;
    aimed = entity;
    nearest = distance;
  }
  return aimed;
}

/** Where `mover` would stand to strike `target`, on the line between them; null when it is in reach already. */
export function approachPoint(mover: Resource, target: Resource): Point | null {
  const from = positionOf(mover);
  const to = positionOf(target);
  const reach = strikeReach(mover);
  const gap = gapBetween(mover, target);
  if (!from || !to || gap <= reach) return null;
  const distance = Math.hypot(to.x - from.x, to.y - from.y);
  const share = (gap - STOP_SHARE * reach) / distance;
  return { x: from.x + (to.x - from.x) * share, y: from.y + (to.y - from.y) * share };
}
