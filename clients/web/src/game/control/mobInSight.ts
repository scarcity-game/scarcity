import { positionOf } from '../../components/shapes.ts';
import { perceives, wallsOf } from '../../log/sight.ts';
import { isRemembered, type Resource } from '../../resources/cache.ts';
import { apart } from './steps.ts';

/** A mob as it is now, not as it was last seen. */
function isMob(resource: Resource): boolean {
  return (
    resource.resourceKind === 'entity' && resource.entityKind === 'mob' && !isRemembered(resource)
  );
}

/** The nearest mob `viewer` sees or feels at game time `time`; players and npcs don't count. */
export function mobInSight(
  viewer: Resource,
  view: ReadonlyMap<string, Resource>,
  time: number | undefined,
): Resource | undefined {
  const from = positionOf(viewer);
  const mobs = [...view.values()].filter((resource) => isMob(resource));
  if (!from || mobs.length === 0) return undefined;
  const walls = wallsOf(view);
  let nearest: Resource | undefined;
  let least = Infinity;
  for (const mob of mobs) {
    const distance = apart(from, positionOf(mob) ?? { x: Infinity, y: Infinity });
    if (distance >= least || !perceives(viewer, mob, walls, time)) continue;
    nearest = mob;
    least = distance;
  }
  return nearest;
}
